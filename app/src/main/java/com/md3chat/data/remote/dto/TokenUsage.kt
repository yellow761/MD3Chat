package com.md3chat.data.remote.dto

data class TokenUsage(
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
)

data class StreamEvent(
    val delta: String = "",
    val usage: TokenUsage? = null,
    val finishReason: String? = null,
)
