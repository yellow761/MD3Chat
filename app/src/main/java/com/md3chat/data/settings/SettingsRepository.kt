package com.md3chat.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object Pricing {
    const val RUB = "RUB"
    const val USD = "USD"

    fun defaultCurrency(baseUrl: String): String {
        val url = baseUrl.lowercase()
        val isRussian = url.contains(".ru") || url.contains("proxyapi") || url.contains("polza")
        return if (isRussian) RUB else USD
    }

    fun defaultInputPrice(currency: String): Double = if (currency == RUB) 50.0 else 0.15

    fun defaultOutputPrice(currency: String): Double = if (currency == RUB) 200.0 else 0.60

    fun symbol(currency: String): String = if (currency == RUB) "\u20BD" else "$"
}

data class AppSettings(
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val model: String = DEFAULT_MODEL,
    val onboardingCompleted: Boolean = false,
    val currency: String = Pricing.USD,
    val priceInputPerMillion: Double = Pricing.defaultInputPrice(Pricing.USD),
    val priceOutputPerMillion: Double = Pricing.defaultOutputPrice(Pricing.USD),
    val maxTokens: Int = 0,
    val contextDepth: Int = 0,
) {
    fun costOf(promptTokens: Int, completionTokens: Int): Double =
        promptTokens / 1_000_000.0 * priceInputPerMillion +
            completionTokens / 1_000_000.0 * priceOutputPerMillion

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
        val baseUrl = prefs[KEY_BASE_URL] ?: AppSettings.DEFAULT_BASE_URL
        val currency = prefs[KEY_CURRENCY] ?: Pricing.defaultCurrency(baseUrl)
        AppSettings(
            baseUrl = baseUrl,
            apiKey = prefs[KEY_API_KEY]?.let { cryptoManager.decrypt(it) } ?: "",
            systemPrompt = prefs[KEY_SYSTEM_PROMPT] ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
            model = prefs[KEY_MODEL] ?: AppSettings.DEFAULT_MODEL,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            currency = currency,
            priceInputPerMillion = prefs[KEY_PRICE_IN] ?: Pricing.defaultInputPrice(currency),
            priceOutputPerMillion = prefs[KEY_PRICE_OUT] ?: Pricing.defaultOutputPrice(currency),
            maxTokens = prefs[KEY_MAX_TOKENS] ?: 0,
            contextDepth = prefs[KEY_CONTEXT_DEPTH] ?: 0,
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

    suspend fun setCurrency(value: String) {
        store.edit { it[KEY_CURRENCY] = value }
    }

    suspend fun setPriceInput(value: Double) {
        store.edit { it[KEY_PRICE_IN] = value }
    }

    suspend fun setPriceOutput(value: Double) {
        store.edit { it[KEY_PRICE_OUT] = value }
    }

    suspend fun setMaxTokens(value: Int) {
        store.edit { it[KEY_MAX_TOKENS] = value }
    }

    suspend fun setContextDepth(value: Int) {
        store.edit { it[KEY_CONTEXT_DEPTH] = value }
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_API_KEY = stringPreferencesKey("api_key_encrypted")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_MODEL = stringPreferencesKey("model")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_CURRENCY = stringPreferencesKey("currency")
        private val KEY_PRICE_IN = doublePreferencesKey("price_input_per_million")
        private val KEY_PRICE_OUT = doublePreferencesKey("price_output_per_million")
        private val KEY_MAX_TOKENS = intPreferencesKey("max_tokens")
        private val KEY_CONTEXT_DEPTH = intPreferencesKey("context_depth")
    }
}
