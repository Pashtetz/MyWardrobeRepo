package com.wardrobe.mywardrobe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repo: SettingsRepository) : ViewModel() {

    val defaultWeightLimit: StateFlow<Int> = repo.defaultWeightLimit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    val themeMode: StateFlow<ThemeMode> = repo.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val isFirstLaunch: StateFlow<Boolean> = repo.isFirstLaunch
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun updateWeightLimit(limitKg: Int) {
        if (limitKg in 1..100) viewModelScope.launch { repo.updateWeightLimit(limitKg) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.updateThemeMode(mode) }
    }

    fun resetFirstLaunchFlag() {
        viewModelScope.launch { repo.setFirstLaunch(true) }
    }
}