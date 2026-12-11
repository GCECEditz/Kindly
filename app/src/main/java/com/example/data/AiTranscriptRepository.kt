package com.example.data

import android.util.Log
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

object AiTranscriptRepository {
    private const val TAG = "KindlyDB"

    suspend fun ensureConversation(userId: String, contextType: String): String? = withContext(Dispatchers.IO) {
        val cleanUserId = userId.trim().lowercase()
        if (cleanUserId.isBlank() || cleanUserId == "anonymous_user") {
            Log.e(TAG, "ensureConversation blocked: invalid user_id [$userId]")
            return@withContext null
        }
        try {
            KindlyUtils.ensureUserRow(cleanUserId)
            val existing = SupabaseClient.client.postgrest.from(DbTables.AI_CONVERSATIONS)
                .select() {
                    filter {
                        eq("user_id", cleanUserId)
                        eq("context_type", contextType)
                    }
                }
                .decodeList<AiConversation>()
                .sortedByDescending { it.createdAt ?: "" }

            if (existing.isNotEmpty()) {
                return@withContext existing.first().conversationId
            }

            val newId = UUID.randomUUID().toString()
            val now = Instant.now().toString()
            val newConversation = AiConversation(
                conversationId = newId,
                userId = cleanUserId,
                contextType = contextType,
                createdAt = now
            )
            SupabaseClient.client.postgrest.from(DbTables.AI_CONVERSATIONS).insert(newConversation)
            newId
        } catch (e: Exception) {
            Log.e(TAG, "Error in ensureConversation on ${DbTables.AI_CONVERSATIONS}: ${e.message}", e)
            null
        }
    }

    suspend fun appendMessage(conversationId: String, sender: String, text: String): Boolean = withContext(Dispatchers.IO) {
        if (conversationId.isBlank()) return@withContext false
        try {
            val messageId = UUID.randomUUID().toString()
            val now = Instant.now().toString()
            val message = AiMessage(
                messageId = messageId,
                conversationId = conversationId,
                sender = sender,
                messageText = text.trim(),
                createdAt = now
            )
            SupabaseClient.client.postgrest.from(DbTables.AI_MESSAGES).insert(message)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting into ${DbTables.AI_MESSAGES}: ${e.message}", e)
            false
        }
    }

    suspend fun getRecentMessages(conversationId: String, limit: Int = 50): List<AiMessage> = withContext(Dispatchers.IO) {
        if (conversationId.isBlank()) return@withContext emptyList()
        try {
            val messages = SupabaseClient.client.postgrest.from(DbTables.AI_MESSAGES)
                .select() {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                }
                .decodeList<AiMessage>()
                .sortedBy { it.createdAt ?: "" }

            if (messages.size > limit) {
                messages.takeLast(limit)
            } else {
                messages
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.AI_MESSAGES}: ${e.message}", e)
            emptyList()
        }
    }
}
