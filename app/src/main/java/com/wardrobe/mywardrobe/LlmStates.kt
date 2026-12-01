package com.wardrobe.mywardrobe

sealed interface ModelLoadState {
    data object NotLoaded : ModelLoadState
    data object CheckingCompatibility : ModelLoadState
    data class Loading(val modelName: String) : ModelLoadState
    data class Loaded(val modelUri: String, val modelName: String, val contextId: Long) : ModelLoadState
    data class Incompatible(val reason: String) : ModelLoadState
    data class Error(val message: String) : ModelLoadState
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Loading(val partialText: String = "") : AiGenerationState
    data class Success(
        val text: String,
        val isFromCache: Boolean = false,
        val isFallback: Boolean = false
    ) : AiGenerationState
    data class Error(
        val message: String,
        val fallbackText: String? = null
    ) : AiGenerationState
}

sealed interface LlmGenerationEvent {
    data object Started : LlmGenerationEvent
    data class Token(val piece: String) : LlmGenerationEvent
    data object Completed : LlmGenerationEvent
    data class Failed(val message: String) : LlmGenerationEvent
}