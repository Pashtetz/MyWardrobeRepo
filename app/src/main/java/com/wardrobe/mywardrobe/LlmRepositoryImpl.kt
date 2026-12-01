package com.wardrobe.mywardrobe

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.nehuatl.llamacpp.LlamaHelper

class LlmRepositoryImpl(
    private val contentResolver: ContentResolver,
    private val compatibilityChecker: DeviceCompatibilityChecker
) : LlmRepository {

    private val _modelLoadState = MutableStateFlow<ModelLoadState>(ModelLoadState.NotLoaded)
    override val modelLoadState: StateFlow<ModelLoadState> = _modelLoadState.asStateFlow()

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _modelLoadState.value = ModelLoadState.Error(
            "${throwable::class.simpleName}: ${throwable.message ?: "Ошибка движка LLM"}"
        )
    }

    private val engineScope = CoroutineScope(Dispatchers.IO + SupervisorJob() + exceptionHandler)

    private val _llmEvents = MutableSharedFlow<LlamaHelper.LLMEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val llamaHelper: LlamaHelper by lazy {
        LlamaHelper(contentResolver, engineScope, _llmEvents)
    }

    override fun checkDeviceCompatibility(): DeviceCompatibility = compatibilityChecker.check()

    override suspend fun loadModel(modelUri: Uri, contextLength: Int) = withContext(Dispatchers.IO) {
        _modelLoadState.value = ModelLoadState.CheckingCompatibility
        val compatibility = compatibilityChecker.check()
        if (!compatibility.isSupported) {
            _modelLoadState.value = ModelLoadState.Incompatible(
                compatibility.unsupportedReason ?: "Устройство не поддерживает запуск GGUF-модели"
            )
            return@withContext
        }

        val canOpen = runCatching {
            contentResolver.openFileDescriptor(modelUri, "r")?.use { true } ?: false
        }.getOrDefault(false)

        if (!canOpen) {
            _modelLoadState.value = ModelLoadState.Error(
                "Нет доступа к файлу. Скопируйте .gguf в папку Downloads и выберите снова."
            )
            return@withContext
        }

        val displayName = modelUri.lastPathSegment?.substringAfterLast('/') ?: "model.gguf"
        _modelLoadState.value = ModelLoadState.Loading(displayName)

        try {
            val loadedContextId = CompletableDeferred<Long>()
            val errorMonitorJob = engineScope.launch {
                _llmEvents.collect { event ->
                    if (event is LlamaHelper.LLMEvent.Error && !loadedContextId.isCompleted) {
                        loadedContextId.completeExceptionally(IllegalStateException(event.message))
                    }
                }
            }

            llamaHelper.load(
                path = modelUri.toString(),
                contextLength = contextLength
            ) { contextId ->
                if (!loadedContextId.isCompleted) {
                    loadedContextId.complete(contextId)
                }
            }

            val id = withTimeoutOrNull(120_000L) { loadedContextId.await() }
            errorMonitorJob.cancel()

            if (id != null && id >= 0) {
                _modelLoadState.value = ModelLoadState.Loaded(
                    modelUri = modelUri.toString(),
                    modelName = displayName,
                    contextId = id
                )
            } else {
                _modelLoadState.value = ModelLoadState.Error(
                    "Не удалось загрузить модель (таймаут или некорректный contextId)"
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _modelLoadState.value = ModelLoadState.Error(
                "${t::class.simpleName}: ${t.message ?: "Ошибка загрузки GGUF-файла"}"
            )
        }
    }

    override fun generate(prompt: String): Flow<LlmGenerationEvent> = flow {
        if (_modelLoadState.value !is ModelLoadState.Loaded) {
            emit(LlmGenerationEvent.Failed("Модель не загружена"))
            return@flow
        }

        llamaHelper.predict(prompt)

        var finished = false
        _llmEvents.collect { event ->
            if (finished) return@collect
            when (event) {
                is LlamaHelper.LLMEvent.Started -> emit(LlmGenerationEvent.Started)
                is LlamaHelper.LLMEvent.Ongoing -> emit(LlmGenerationEvent.Token(event.word))
                is LlamaHelper.LLMEvent.Done -> {
                    finished = true
                    emit(LlmGenerationEvent.Completed)
                    throw StopCollectingException()
                }
                is LlamaHelper.LLMEvent.Error -> {
                    finished = true
                    emit(LlmGenerationEvent.Failed(event.message))
                    throw StopCollectingException()
                }
                else -> Unit
            }
        }
    }.let { source ->
        flow {
            try {
                source.collect { emit(it) }
            } catch (_: StopCollectingException) {
                // Нормальное завершение генерации
            } catch (ce: CancellationException) {
                stopGeneration()
                throw ce
            } catch (t: Throwable) {
                emit(LlmGenerationEvent.Failed(t.message ?: "Ошибка генерации"))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun stopGeneration() {
        runCatching { llamaHelper.stopPrediction() }
    }

    override fun release() {
        runCatching { llamaHelper.stopPrediction() }
        runCatching { llamaHelper.release() }
        engineScope.cancel()
    }

    private class StopCollectingException : CancellationException("Generation stream completed")
}