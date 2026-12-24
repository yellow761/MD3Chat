package com.md3chat.data.remote.dto

data class ChatMessage(
    val role: String,
    val content: String,
    val imageDataUrl: String? = null,
) {
    companion object {
        const val ROLE_SYSTEM = "system"
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}

data class ModelInfo(
    val id: String,
    val ownedBy: String? = null,
    val promptPricePerToken: Double = 0.0,
    val completionPricePerToken: Double = 0.0,
)
