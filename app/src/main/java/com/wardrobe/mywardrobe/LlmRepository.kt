package com.wardrobe.mywardrobe

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface LlmRepository {
    val modelLoadState: StateFlow<ModelLoadState>
    fun checkDeviceCompatibility(): DeviceCompatibility
    suspend fun loadModel(modelUri: Uri, contextLength: Int = 2048)
    fun generate(prompt: String): Flow<LlmGenerationEvent>
    fun stopGeneration()
    fun release()
}