package com.md3chat.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val model: String = DEFAULT_MODEL,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_BASE_URL = ""
        const val DEFAULT_SYSTEM_PROMPT = "You are a helpful assistant."
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
)

class SettingsRepository(
    private val context: Context,
    private val cryptoManager: CryptoManager = CryptoManager(),
) {

    private val store: DataStore<Preferences> get() = context.settingsDataStore

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            baseUrl = prefs[KEY_BASE_URL] ?: AppSettings.DEFAULT_BASE_URL,
            apiKey = prefs[KEY_API_KEY]?.let { cryptoManager.decrypt(it) } ?: "",
            systemPrompt = prefs[KEY_SYSTEM_PROMPT] ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
            model = prefs[KEY_MODEL] ?: AppSettings.DEFAULT_MODEL,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
        )
    }

    suspend fun setBaseUrl(value: String) {
        store.edit { it[KEY_BASE_URL] = value.trim() }
    }

    suspend fun setApiKey(value: String) {
        val trimmed = value.trim()
        store.edit { prefs ->
            if (trimmed.isEmpty()) prefs.remove(KEY_API_KEY) else prefs[KEY_API_KEY] = cryptoManager.encrypt(trimmed)
        }
    }

    suspend fun setSystemPrompt(value: String) {
        store.edit { it[KEY_SYSTEM_PROMPT] = value }
    }

    suspend fun setModel(value: String) {
        store.edit { it[KEY_MODEL] = value.trim() }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        store.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_API_KEY = stringPreferencesKey("api_key_encrypted")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_MODEL = stringPreferencesKey("model")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
