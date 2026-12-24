package com.md3chat.data.remote

import com.md3chat.data.remote.dto.ChatMessage
import com.md3chat.data.remote.dto.ModelInfo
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
        temperature: Double? = null,
    ): Flow<String> = callbackFlow {
        val request = try {
            buildChatRequest(messages, model, temperature)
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
                parseDelta(data)?.let { trySend(it) }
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
        temperature: Double?,
    ): Request {
        val messagesArray = JSONArray()
        messages.forEach { message ->
            messagesArray.put(
                JSONObject()
                    .put("role", message.role)
                    .put("content", message.content),
            )
        }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messagesArray)
            .put("stream", true)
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

    private fun parseDelta(data: String): String? {
        return try {
            val json = JSONObject(data)
            val choices = json.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return null
            delta.optString("content").ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseModels(body: String): List<ModelInfo> {
        val json = JSONObject(body)
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList(data.length()) {
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isNotEmpty()) {
                    add(ModelInfo(id = id, ownedBy = item.optString("owned_by").ifEmpty { null }))
                }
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
