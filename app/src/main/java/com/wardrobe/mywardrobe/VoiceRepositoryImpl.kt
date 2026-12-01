package com.wardrobe.mywardrobe

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Locale

class VoiceRepositoryImpl(
    context: Context
) : VoiceRepository {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _events = MutableSharedFlow<VoiceServiceEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val events: SharedFlow<VoiceServiceEvent> = _events.asSharedFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null

    @Volatile
    private var isTtsReady = false

    @Volatile
    private var isReleased = false

    @Volatile
    private var lastUtteranceId: String? = null

    private var isSessionActive = false
    private var activeSessionId = 0L
    private var currentPreferOffline = false
    private var timeoutRunnable: Runnable? = null

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (isReleased) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val ruLocale = Locale.forLanguageTag("ru-RU")
                val result = textToSpeech?.setLanguage(ruLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    isTtsReady = false
                    _events.tryEmit(
                        VoiceServiceEvent.TtsStatusChanged(
                            isReady = false,
                            errorMessage = "Русский голос для озвучки не установлен на телефоне"
                        )
                    )
                } else {
                    isTtsReady = true
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _events.tryEmit(VoiceServiceEvent.SpeakingChanged(true))
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == lastUtteranceId) {
                                _events.tryEmit(VoiceServiceEvent.SpeakingChanged(false))
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _events.tryEmit(VoiceServiceEvent.SpeakingChanged(false))
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _events.tryEmit(VoiceServiceEvent.SpeakingChanged(false))
                        }
                    })
                    _events.tryEmit(VoiceServiceEvent.TtsStatusChanged(isReady = true))
                }
            } else {
                isTtsReady = false
                _events.tryEmit(
                    VoiceServiceEvent.TtsStatusChanged(
                        isReady = false,
                        errorMessage = "Голосовая озвучка недоступна на устройстве"
                    )
                )
            }
        }
    }

    override fun isRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(appContext)
    }

    override fun startListening(preferOffline: Boolean, languageTag: String) {
        if (isReleased) return
        runOnMain {
            if (isReleased) return@runOnMain
            if (!isRecognitionAvailable()) {
                _events.tryEmit(
                    VoiceServiceEvent.RecognitionError(
                        code = -1,
                        message = "На устройстве недоступно распознавание речи"
                    )
                )
                return@runOnMain
            }

            stopSpeaking()
            cancelTimeout()

            activeSessionId++
            val sessionId = activeSessionId
            isSessionActive = true
            currentPreferOffline = preferOffline

            val recognizer = ensureSpeechRecognizer() ?: return@runOnMain
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }

            runCatching {
                recognizer.startListening(intent)
                scheduleTimeout(
                    sessionId = sessionId,
                    delayMs = 6_000L,
                    timeoutMessage = timeoutHelpMessage()
                )
            }.onFailure {
                isSessionActive = false
                cancelTimeout()
                _events.tryEmit(
                    VoiceServiceEvent.RecognitionError(
                        code = SpeechRecognizer.ERROR_CLIENT,
                        message = "Не удалось включить микрофон"
                    )
                )
            }
        }
    }

    override fun stopListening() {
        if (isReleased) return
        runOnMain {
            if (!isSessionActive) return@runOnMain
            val sessionId = activeSessionId
            runCatching { speechRecognizer?.stopListening() }
            // Если после нажатия «Стоп» сервис завис (частое поведение при отсутствии офлайн-пакета)
            scheduleTimeout(
                sessionId = sessionId,
                delayMs = 3_000L,
                timeoutMessage = timeoutHelpMessage()
            )
        }
    }

    override fun speak(text: String) {
        if (isReleased || text.isBlank()) return
        val tts = textToSpeech
        if (!isTtsReady || tts == null) {
            _events.tryEmit(
                VoiceServiceEvent.TtsStatusChanged(
                    isReady = false,
                    errorMessage = "Голосовая озвучка пока не готова"
                )
            )
            return
        }

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(400, 3500)
        val chunks = splitTextForTts(text, maxLen)
        val stamp = System.currentTimeMillis()
        lastUtteranceId = "utt_${stamp}_${chunks.lastIndex}"

        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = "utt_${stamp}_$index"
            tts.speak(chunk, mode, null, uttId)
        }
    }

    override fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
        _events.tryEmit(VoiceServiceEvent.SpeakingChanged(false))
    }

    override fun release() {
        isReleased = true
        runOnMain {
            isSessionActive = false
            cancelTimeout()
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }

    private fun ensureSpeechRecognizer(): SpeechRecognizer? {
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(createRecognitionListener())
            }
        }
        return speechRecognizer
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (isReleased || !isSessionActive) return
            scheduleTimeout(activeSessionId, 15_000L, timeoutHelpMessage())
            _events.tryEmit(VoiceServiceEvent.ReadyForSpeech)
        }

        override fun onBeginningOfSpeech() {
            if (isReleased || !isSessionActive) return
            scheduleTimeout(activeSessionId, 12_000L, timeoutHelpMessage())
        }

        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (isReleased || !isSessionActive) return
            scheduleTimeout(activeSessionId, 5_000L, timeoutHelpMessage())
            _events.tryEmit(VoiceServiceEvent.EndOfSpeech)
        }

        override fun onError(error: Int) {
            if (isReleased || !isSessionActive) return
            isSessionActive = false
            cancelTimeout()
            val (message, isPerm) = mapSpeechError(error)
            _events.tryEmit(
                VoiceServiceEvent.RecognitionError(
                    code = error,
                    message = message,
                    isPermissionError = isPerm
                )
            )
        }

        override fun onResults(results: Bundle?) {
            if (isReleased || !isSessionActive) return
            isSessionActive = false
            cancelTimeout()
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            if (text.isBlank()) {
                _events.tryEmit(
                    VoiceServiceEvent.RecognitionError(
                        code = SpeechRecognizer.ERROR_NO_MATCH,
                        message = "Речь не распознана. Попробуйте повторить громче и чётче."
                    )
                )
            } else {
                _events.tryEmit(VoiceServiceEvent.FinalResult(text))
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (isReleased || !isSessionActive) return
            scheduleTimeout(activeSessionId, 12_000L, timeoutHelpMessage())
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotBlank()) {
                _events.tryEmit(VoiceServiceEvent.PartialResult(text))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun scheduleTimeout(sessionId: Long, delayMs: Long, timeoutMessage: String) {
        cancelTimeout()
        val runnable = Runnable {
            if (isReleased || !isSessionActive || sessionId != activeSessionId) return@Runnable
            isSessionActive = false
            // Уничтожаем зависший распознаватель, чтобы следующий запуск работал чисто
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
            _events.tryEmit(
                VoiceServiceEvent.RecognitionError(
                    code = SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    message = timeoutMessage
                )
            )
        }
        timeoutRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelTimeout() {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
    }

    private fun timeoutHelpMessage(): String = if (currentPreferOffline) {
        "Офлайн-распознавание не ответило. Проверьте, скачан ли русский языковой пакет на телефоне, или отключите режим «Без интернета»."
    } else {
        "Время ожидания речи истекло. Попробуйте ещё раз."
    }

    private fun mapSpeechError(errorCode: Int): Pair<String, Boolean> = when (errorCode) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Нет доступа к микрофону. Разрешите доступ в настройках приложения." to true
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "Микрофон сейчас занят. Попробуйте через пару секунд." to false
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "Русский язык распознавания не поддерживается на устройстве." to false
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Офлайн-пакет русского языка не скачан. Отключите режим «Без интернета» или скачайте пакет в настройках." to false
        SpeechRecognizer.ERROR_NO_MATCH ->
            "Речь не распознана. Попробуйте назвать вещи ещё раз." to false
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "Вы ничего не сказали." to false
        SpeechRecognizer.ERROR_AUDIO ->
            "Ошибка записи с микрофона." to false
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Нет интернета для распознавания речи." to false
        else ->
            "Не удалось распознать речь. Попробуйте ещё раз." to false
    }

    private fun splitTextForTts(text: String, maxLength: Int): List<String> {
        if (text.length <= maxLength) return listOf(text)
        val result = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.length > maxLength) {
            val slice = remaining.substring(0, maxLength)
            val splitIndex = slice.lastIndexOfAny(charArrayOf('.', '!', '?', ',', ' '))
                .takeIf { it > maxLength / 2 } ?: maxLength
            result.add(remaining.substring(0, splitIndex).trim())
            remaining = remaining.substring(splitIndex).trim()
        }
        if (remaining.isNotEmpty()) result.add(remaining)
        return result
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }
}