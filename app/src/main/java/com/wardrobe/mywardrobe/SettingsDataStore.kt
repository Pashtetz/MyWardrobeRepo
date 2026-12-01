package com.wardrobe.mywardrobe

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val WEIGHT_LIMIT = intPreferencesKey("default_weight_limit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FIRST_LAUNCH = booleanPreferencesKey("is_first_launch")
        val LLM_MODEL_URI = stringPreferencesKey("llm_model_uri")
    }

    private val prefs: Flow<Preferences> = context.settingsDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    val defaultWeightLimit: Flow<Int> = prefs.map { it[Keys.WEIGHT_LIMIT] ?: 10 }

    val themeMode: Flow<ThemeMode> = prefs.map { p ->
        runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    val isFirstLaunch: Flow<Boolean> = prefs.map { it[Keys.FIRST_LAUNCH] ?: true }

    val llmModelUri: Flow<String?> = prefs.map { it[Keys.LLM_MODEL_URI] }

    suspend fun updateWeightLimit(limitKg: Int) {
        context.settingsDataStore.edit { it[Keys.WEIGHT_LIMIT] = limitKg }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFirstLaunch(isFirst: Boolean) {
        context.settingsDataStore.edit { it[Keys.FIRST_LAUNCH] = isFirst }
    }

    suspend fun updateLlmModelUri(uri: String?) {
        context.settingsDataStore.edit {
            if (uri == null) it.remove(Keys.LLM_MODEL_URI) else it[Keys.LLM_MODEL_URI] = uri
        }
    }
}