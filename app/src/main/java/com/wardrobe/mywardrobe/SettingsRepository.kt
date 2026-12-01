package com.wardrobe.mywardrobe

import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val store: SettingsDataStore) {

    val defaultWeightLimit: Flow<Int> = store.defaultWeightLimit
    val themeMode: Flow<ThemeMode> = store.themeMode
    val isFirstLaunch: Flow<Boolean> = store.isFirstLaunch

    suspend fun updateWeightLimit(limitKg: Int) = store.updateWeightLimit(limitKg)
    suspend fun updateThemeMode(mode: ThemeMode) = store.updateThemeMode(mode)
    suspend fun setFirstLaunch(isFirst: Boolean) = store.setFirstLaunch(isFirst)
}