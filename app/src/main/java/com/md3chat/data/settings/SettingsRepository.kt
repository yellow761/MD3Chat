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
import com.md3chat.data.remote.dto.ModelInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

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
    val liquidGlassEnabled: Boolean = false,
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
            liquidGlassEnabled = prefs[KEY_LIQUID_GLASS] ?: false,
        )
    }

    val cachedModels: Flow<List<ModelInfo>> = store.data.map { prefs ->
        decodeModels(prefs[KEY_MODELS])
    }

    val favoriteModels: Flow<Set<String>> = store.data.map { prefs ->
        decodeFavorites(prefs[KEY_FAVORITES])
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

    suspend fun setLiquidGlass(value: Boolean) {
        store.edit { it[KEY_LIQUID_GLASS] = value }
    }

    suspend fun setCachedModels(models: List<ModelInfo>) {
        store.edit { it[KEY_MODELS] = encodeModels(models) }
    }

    suspend fun toggleFavorite(modelId: String) {
        val id = modelId.trim()
        if (id.isEmpty()) return
        store.edit { prefs ->
            val favorites = decodeFavorites(prefs[KEY_FAVORITES]).toMutableSet()
            if (!favorites.add(id)) favorites.remove(id)
            prefs[KEY_FAVORITES] = favorites.joinToString(SEPARATOR)
        }
    }

    private fun encodeModels(models: List<ModelInfo>): String {
        val array = JSONArray()
        models.forEach { model ->
            array.put(
                JSONObject()
                    .put(FIELD_ID, model.id)
                    .put(FIELD_OWNED_BY, model.ownedBy ?: JSONObject.NULL)
                    .put(FIELD_PROMPT_PRICE, model.promptPricePerToken)
                    .put(FIELD_COMPLETION_PRICE, model.completionPricePerToken),
            )
        }
        return array.toString()
    }

    private fun decodeModels(raw: String?): List<ModelInfo> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString(FIELD_ID)
                    if (id.isEmpty()) continue
                    add(
                        ModelInfo(
                            id = id,
                            ownedBy = item.optString(FIELD_OWNED_BY).ifEmpty { null },
                            promptPricePerToken = item.optDouble(FIELD_PROMPT_PRICE, 0.0),
                            completionPricePerToken = item.optDouble(FIELD_COMPLETION_PRICE, 0.0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeFavorites(raw: String?): Set<String> =
        raw?.split(SEPARATOR)?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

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
        private val KEY_LIQUID_GLASS = booleanPreferencesKey("liquid_glass_enabled")
        private val KEY_MODELS = stringPreferencesKey("cached_models")
        private val KEY_FAVORITES = stringPreferencesKey("favorite_models")

        private const val FIELD_ID = "id"
        private const val FIELD_OWNED_BY = "owned_by"
        private const val FIELD_PROMPT_PRICE = "prompt"
        private const val FIELD_COMPLETION_PRICE = "completion"
        private const val SEPARATOR = "\n"
    }
}
