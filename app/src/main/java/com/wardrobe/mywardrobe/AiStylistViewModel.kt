package com.wardrobe.mywardrobe

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AiStylistViewModel(
    private val contentResolver: ContentResolver,
    private val llmRepository: LlmRepository,
    private val generateOutfitUseCase: GenerateOutfitUseCase,
    private val aiOutfitDao: AiOutfitDao,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val modelLoadState: StateFlow<ModelLoadState> = llmRepository.modelLoadState

    private val _generationState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val generationState: StateFlow<AiGenerationState> = _generationState.asStateFlow()

    private val _compatibility = MutableStateFlow(llmRepository.checkDeviceCompatibility())
    val compatibility: StateFlow<DeviceCompatibility> = _compatibility.asStateFlow()

    val savedModelUri: StateFlow<String?> = settingsRepository.llmModelUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cachedOutfits: StateFlow<List<AiOutfitCacheEntity>> = aiOutfitDao.getAllFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var generationJob: Job? = null

    fun onModelFileSelected(uri: Uri) {
        viewModelScope.launch {
            _compatibility.value = llmRepository.checkDeviceCompatibility()
            llmRepository.loadModel(uri, contextLength = 1024)
            if (modelLoadState.value is ModelLoadState.Loaded) {
                settingsRepository.updateLlmModelUri(uri.toString())
            }
        }
    }

    fun reloadSavedModel() {
        val uriString = savedModelUri.value ?: return
        viewModelScope.launch {
            _compatibility.value = llmRepository.checkDeviceCompatibility()
            llmRepository.loadModel(Uri.parse(uriString), contextLength = 1024)
        }
    }

    fun generateOutfit(
        tripType: String,
        season: String,
        days: Int,
        temperature: String,
        useWardrobe: Boolean,
        forceRefresh: Boolean = false
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            generateOutfitUseCase(
                tripType = tripType,
                season = season,
                days = days,
                temperature = temperature,
                useWardrobe = useWardrobe,
                forceRefresh = forceRefresh
            ).collect { state ->
                _generationState.value = state
            }
        }
    }

    fun stopGeneration() {
        llmRepository.stopGeneration()
        generationJob?.cancel()
        val current = _generationState.value
        if (current is AiGenerationState.Loading) {
            _generationState.value = if (current.partialText.isNotBlank()) {
                AiGenerationState.Success(
                    text = current.partialText + "\n\n[Генерация остановлена пользователем]",
                    isFromCache = false
                )
            } else {
                AiGenerationState.Idle
            }
        }
    }

    fun selectCachedOutfit(entity: AiOutfitCacheEntity) {
        generationJob?.cancel()
        _generationState.value = AiGenerationState.Success(
            text = entity.responseText,
            isFromCache = true
        )
    }

    fun clearCache() {
        viewModelScope.launch { aiOutfitDao.clearAll() }
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        llmRepository.release()
    }
}