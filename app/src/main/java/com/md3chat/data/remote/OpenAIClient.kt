package com.md3chat.data.remote

import com.md3chat.data.remote.dto.ChatMessage
import com.md3chat.data.remote.dto.ModelInfo
import com.md3chat.data.remote.dto.StreamEvent
import com.md3chat.data.remote.dto.TokenUsage
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONArray
import org.json.JSONObject

class OpenAIClient(
    private val baseUrlProvider: () -> String,
    private val apiKeyProvider: () -> String,
    private val okHttpClient: OkHttpClient = defaultClient(),
) {

    fun streamChat(
        messages: List<ChatMessage>,
        model: String,
        maxTokens: Int = 0,
        temperature: Double? = null,
    ): Flow<StreamEvent> = callbackFlow {
        val request = try {
            buildChatRequest(messages, model, maxTokens, temperature)
        } catch (e: Exception) {
            close(e)
            return@callbackFlow
        }

        val listener = object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String,
            ) {
                if (data == DONE_SENTINEL) {
                    close()
                    return
                }
                parseEvent(data)?.let { trySend(it) }
            }

            override fun onClosed(eventSource: EventSource) {
                close()
            }

            override fun onFailure(
                eventSource: EventSource,
                t: Throwable?,
                response: Response?,
            ) {
                close(t ?: IOException("SSE connection failed (HTTP ${response?.code})"))
            }
        }

        val eventSource = EventSources.createFactory(okHttpClient)
            .newEventSource(request, listener)

        awaitClose { eventSource.cancel() }
    }

    suspend fun listModels(): List<ModelInfo> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(buildUrl(MODELS_PATH))
            .get()
            .applyAuth()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${body.take(200)}")
            }
            parseModels(body)
        }
    }

    private fun buildChatRequest(
        messages: List<ChatMessage>,
        model: String,
        maxTokens: Int,
        temperature: Double?,
    ): Request {
        val messagesArray = JSONArray()
        messages.forEach { message ->
            val content: Any = if (message.imageDataUrl != null) {
                JSONArray().apply {
                    if (message.content.isNotBlank()) {
                        put(JSONObject().put("type", "text").put("text", message.content))
                    }
                    put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", message.imageDataUrl)),
                    )
                }
            } else {
                message.content
            }
            messagesArray.put(
                JSONObject()
                    .put("role", message.role)
                    .put("content", content),
            )
        }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messagesArray)
            .put("stream", true)
            .put("stream_options", JSONObject().put("include_usage", true))
        if (maxTokens > 0) payload.put("max_tokens", maxTokens)
        if (temperature != null) payload.put("temperature", temperature)

        return Request.Builder()
            .url(buildUrl(CHAT_PATH))
            .post(payload.toString().toRequestBody(JSON))
            .header("Accept", "text/event-stream")
            .applyAuth()
            .build()
    }

    private fun Request.Builder.applyAuth(): Request.Builder = apply {
        val key = apiKeyProvider().trim()
        if (key.isNotEmpty()) {
            header("Authorization", "Bearer $key")
        }
    }

    private fun buildUrl(path: String): String {
        val base = baseUrlProvider().trim().trimEnd('/')
        require(base.isNotEmpty()) { "Base URL is not configured" }
        return "$base/$path"
    }

    private fun parseEvent(data: String): StreamEvent? {
        return try {
            val json = JSONObject(data)
            StreamEvent(
                delta = parseDelta(json),
                usage = parseUsage(json),
                finishReason = parseFinishReason(json),
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun parseDelta(json: JSONObject): String {
        val choices = json.optJSONArray("choices") ?: return ""
        if (choices.length() == 0) return ""
        val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: return ""
        return delta.optString("content")
    }

    private fun parseFinishReason(json: JSONObject): String? {
        val choices = json.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val reason = choices.optJSONObject(0)?.optString("finish_reason").orEmpty()
        return reason.ifEmpty { null }
    }

    private fun parseUsage(json: JSONObject): TokenUsage? {
        val usage = json.optJSONObject("usage") ?: return null
        val prompt = usage.optInt("prompt_tokens")
        val completion = usage.optInt("completion_tokens")
        if (prompt == 0 && completion == 0) return null
        val total = usage.optInt("total_tokens", prompt + completion)
        return TokenUsage(promptTokens = prompt, completionTokens = completion, totalTokens = total)
    }

    private fun parseModels(body: String): List<ModelInfo> {
        val json = JSONObject(body)
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList(data.length()) {
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isEmpty()) continue
                val pricing = item.optJSONObject("pricing")
                add(
                    ModelInfo(
                        id = id,
                        ownedBy = item.optString("owned_by").ifEmpty { null },
                        promptPricePerToken = pricing?.optString("prompt")?.toDoubleOrNull() ?: 0.0,
                        completionPricePerToken = pricing?.optString("completion")?.toDoubleOrNull() ?: 0.0,
                    ),
                )
            }
        }
    }

    companion object {
        private const val CHAT_PATH = "chat/completions"
        private const val MODELS_PATH = "models"
        private const val DONE_SENTINEL = "[DONE]"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
