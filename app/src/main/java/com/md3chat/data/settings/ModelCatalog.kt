package com.md3chat.data.settings

import com.md3chat.data.remote.dto.ModelInfo

object ModelCatalog {

    const val USD_TO_RUB = 90.0
    const val PROXYAPI_MARKUP = 1.85

    private val fallbackUsdPerMillion: List<Pair<String, Pair<Double, Double>>> = listOf(
        "deepseek" to (0.14 to 0.28),
        "haiku" to (0.80 to 4.00),
        "sonnet" to (3.00 to 15.00),
        "opus" to (15.00 to 75.00),
        "gpt-4o-mini" to (0.15 to 0.60),
        "gpt-4o" to (2.50 to 10.00),
        "gemini-flash" to (0.10 to 0.40),
        "gemini-pro" to (1.25 to 5.00),
    )

    fun basePricesUsdPerMillion(modelId: String): Pair<Double, Double> {
        val id = modelId.lowercase()
        return fallbackUsdPerMillion.firstOrNull { id.contains(it.first) }?.second ?: (0.15 to 0.60)
    }

    fun markupFor(baseUrl: String): Double =
        if (baseUrl.lowercase().contains("proxyapi")) PROXYAPI_MARKUP else 1.0

    fun pricesPerMillion(
        model: ModelInfo?,
        modelId: String,
        currency: String,
        baseUrl: String = "",
    ): Pair<Double, Double> {
        val fromApi = model != null && (model.promptPricePerToken > 0.0 || model.completionPricePerToken > 0.0)
        val usd = if (fromApi) {
            model!!.promptPricePerToken * 1_000_000 to model.completionPricePerToken * 1_000_000
        } else {
            val base = basePricesUsdPerMillion(modelId)
            val markup = markupFor(baseUrl)
            base.first * markup to base.second * markup
        }
        return if (currency == Pricing.RUB) {
            usd.first * USD_TO_RUB to usd.second * USD_TO_RUB
        } else {
            usd
        }
    }
}
