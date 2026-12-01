package com.wardrobe.mywardrobe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VoiceViewModel(
    private val voiceRepository: VoiceRepository,
    private val parseVoiceLuggageUseCase: ParseVoiceLuggageUseCase,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle())
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _ttsWarning = MutableStateFlow<String?>(null)
    val ttsWarning: StateFlow<String?> = _ttsWarning.asStateFlow()

    private val _preferOffline = MutableStateFlow(false)
    val preferOffline: StateFlow<Boolean> = _preferOffline.asStateFlow()

    val weightLimitKg: StateFlow<Int> = settingsRepository.defaultWeightLimit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    private var lastResult: VoiceWeightResult? = null

    init {
        viewModelScope.launch {
            voiceRepository.events.collect { event ->
                when (event) {
                    VoiceServiceEvent.ReadyForSpeech -> {
                        _uiState.value = VoiceUiState.Listening(
                            partialText = "",
                            lastResult = lastResult
                        )
                    }

                    is VoiceServiceEvent.PartialResult -> {
                        if (_uiState.value is VoiceUiState.Listening) {
                            _uiState.value = VoiceUiState.Listening(
                                partialText = event.text,
                                lastResult = lastResult
                            )
                        }
                    }

                    VoiceServiceEvent.EndOfSpeech -> {
                        val currentPartial = (_uiState.value as? VoiceUiState.Listening)?.partialText.orEmpty()
                        _uiState.value = VoiceUiState.Processing(
                            recognizedText = currentPartial,
                            lastResult = lastResult
                        )
                    }

                    is VoiceServiceEvent.FinalResult -> {
                        handleRecognizedPhrase(event.text)
                    }

                    is VoiceServiceEvent.RecognitionError -> {
                        _uiState.value = VoiceUiState.Error(
                            message = event.message,
                            canOpenSettings = event.isPermissionError,
                            lastResult = lastResult
                        )
                    }

                    is VoiceServiceEvent.TtsStatusChanged -> {
                        _isTtsReady.value = event.isReady
                        _ttsWarning.value = event.errorMessage
                    }

                    is VoiceServiceEvent.SpeakingChanged -> {
                        _isSpeaking.value = event.isSpeaking
                    }
                }
            }
        }
    }

    fun startVoiceInput() {
        if (!voiceRepository.isRecognitionAvailable()) {
            _uiState.value = VoiceUiState.Error(
                message = "Сервис распознавания речи не найден на устройстве",
                lastResult = lastResult
            )
            return
        }
        _uiState.value = VoiceUiState.Listening(partialText = "", lastResult = lastResult)
        voiceRepository.startListening(preferOffline = _preferOffline.value)
    }

    fun stopVoiceInput() {
        voiceRepository.stopListening()
    }

    fun onPermissionDenied(permanentlyDenied: Boolean) {
        _uiState.value = VoiceUiState.Error(
            message = "Для голосового ввода нужен доступ к микрофону.",
            canOpenSettings = permanentlyDenied,
            lastResult = lastResult
        )
    }

    fun setPreferOffline(enabled: Boolean) {
        _preferOffline.value = enabled
    }

    fun processManualPhrase(phrase: String) {
        if (phrase.isBlank()) return
        handleRecognizedPhrase(phrase.trim())
    }

    fun speakLastSummary() {
        val summary = lastResult?.spokenSummary ?: return
        voiceRepository.speak(summary)
    }

    fun stopSpeaking() {
        voiceRepository.stopSpeaking()
    }

    private fun handleRecognizedPhrase(text: String) {
        viewModelScope.launch {
            _uiState.value = VoiceUiState.Processing(
                recognizedText = text,
                lastResult = lastResult
            )
            val limit = settingsRepository.defaultWeightLimit.first()
            val result = parseVoiceLuggageUseCase(text, limit)
            lastResult = result
            _uiState.value = VoiceUiState.Idle(lastResult = result)

            // Автоматически озвучиваем итог (Вариант 8)
            voiceRepository.speak(result.spokenSummary)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRepository.release()
    }
}