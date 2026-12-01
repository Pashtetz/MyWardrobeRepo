package com.wardrobe.mywardrobe

data class MatchedVoiceItem(
    val item: UiItem,
    val quantity: Int
) {
    val totalWeightGrams: Int get() = item.weightGrams * quantity
}

data class VoiceWeightResult(
    val rawText: String,
    val matchedItems: List<MatchedVoiceItem>,
    val unmatchedTokens: List<String>,
    val totalWeightGrams: Int,
    val weightLimitKg: Int,
    val spokenSummary: String
)

sealed interface VoiceUiState {
    data class Idle(
        val lastResult: VoiceWeightResult? = null
    ) : VoiceUiState

    data class Listening(
        val partialText: String = "",
        val lastResult: VoiceWeightResult? = null
    ) : VoiceUiState

    data class Processing(
        val recognizedText: String,
        val lastResult: VoiceWeightResult? = null
    ) : VoiceUiState

    data class Error(
        val message: String,
        val canOpenSettings: Boolean = false,
        val lastResult: VoiceWeightResult? = null
    ) : VoiceUiState
}

sealed interface VoiceServiceEvent {
    data object ReadyForSpeech : VoiceServiceEvent
    data class PartialResult(val text: String) : VoiceServiceEvent
    data class FinalResult(val text: String) : VoiceServiceEvent
    data object EndOfSpeech : VoiceServiceEvent
    data class RecognitionError(
        val code: Int,
        val message: String,
        val isPermissionError: Boolean = false
    ) : VoiceServiceEvent
    data class TtsStatusChanged(
        val isReady: Boolean,
        val errorMessage: String? = null
    ) : VoiceServiceEvent
    data class SpeakingChanged(val isSpeaking: Boolean) : VoiceServiceEvent
}