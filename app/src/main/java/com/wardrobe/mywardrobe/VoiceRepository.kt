package com.wardrobe.mywardrobe

import kotlinx.coroutines.flow.SharedFlow

interface VoiceRepository {
    val events: SharedFlow<VoiceServiceEvent>
    fun isRecognitionAvailable(): Boolean
    fun startListening(preferOffline: Boolean = false, languageTag: String = "ru-RU")
    fun stopListening()
    fun speak(text: String)
    fun stopSpeaking()
    fun release()
}