package com.wardrobe.mywardrobe

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class DeviceCompatibility(
    val isSupported: Boolean,
    val unsupportedReason: String? = null,
    val warningMessage: String? = null,
    val totalRamGb: Double,
    val availRamGb: Double,
    val primaryAbi: String
)

class DeviceCompatibilityChecker(private val context: Context) {

    fun check(): DeviceCompatibility {
        val supported64Abis = Build.SUPPORTED_64_BIT_ABIS
        val is64BitSupported = supported64Abis.any { it == "arm64-v8a" || it == "x86_64" }
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val bytesInGb = 1024.0 * 1024.0 * 1024.0
        val totalRamGb = memInfo.totalMem / bytesInGb
        val availRamGb = memInfo.availMem / bytesInGb

        if (!is64BitSupported) {
            return DeviceCompatibility(
                isSupported = false,
                unsupportedReason = "Устройство 32-битное ($primaryAbi). Для llamacpp-kotlin требуется 64-битная архитектура (arm64-v8a или x86_64).",
                totalRamGb = totalRamGb,
                availRamGb = availRamGb,
                primaryAbi = primaryAbi
            )
        }

        if (totalRamGb < 2.5) {
            return DeviceCompatibility(
                isSupported = false,
                unsupportedReason = "Недостаточно RAM (${"%.1f".format(totalRamGb)} ГБ). Для запуска Qwen-2.5-1.5B Q4_K_M требуется от 3 ГБ ОЗУ.",
                totalRamGb = totalRamGb,
                availRamGb = availRamGb,
                primaryAbi = primaryAbi
            )
        }

        val warning = if (availRamGb < 1.6 || memInfo.lowMemory) {
            "Свободно мало ОЗУ (${"%.1f".format(availRamGb)} ГБ). Возможна медленная генерация или ошибка загрузки модели."
        } else {
            null
        }

        return DeviceCompatibility(
            isSupported = true,
            warningMessage = warning,
            totalRamGb = totalRamGb,
            availRamGb = availRamGb,
            primaryAbi = primaryAbi
        )
    }
}