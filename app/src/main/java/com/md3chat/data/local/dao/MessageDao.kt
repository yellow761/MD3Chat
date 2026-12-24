package com.md3chat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.md3chat.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessages(sessionId: Long): List<MessageEntity>

    @Insert
    suspend fun insert(message: MessageEntity): Long

    @Query(
        "UPDATE messages SET content = :content, isStreaming = :isStreaming, " +
            "promptTokens = :promptTokens, completionTokens = :completionTokens, " +
            "cost = :cost, truncated = :truncated WHERE id = :id",
    )
    suspend fun finalize(
        id: Long,
        content: String,
        isStreaming: Boolean,
        promptTokens: Int,
        completionTokens: Int,
        cost: Double,
        truncated: Boolean,
    )

    @Query("DELETE FROM messages WHERE sessionId = :sessionId AND id >= :id")
    suspend fun deleteFrom(sessionId: Long, id: Long)
}
