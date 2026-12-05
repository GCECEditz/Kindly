package com.example.data

import android.util.Log
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

object AiTranscriptRepository {
    private const val TAG = "AiTranscriptRepository"

    suspend fun ensureConversation(userId: String, contextType: String): String = withContext(Dispatchers.IO) {
        try {
            val existing = SupabaseClient.client.postgrest.from("AI_CONVERSATIONS")
                .select() {
                    filter {
                        eq("user_id", userId)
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
                userId = userId,
                contextType = contextType,
                createdAt = now
            )
            SupabaseClient.client.postgrest.from("AI_CONVERSATIONS").insert(newConversation)
            newId
        } catch (e: Exception) {
            Log.e(TAG, "ensureConversation error", e)
            UUID.randomUUID().toString()
        }
    }

    suspend fun appendMessage(conversationId: String, sender: String, text: String): Boolean = withContext(Dispatchers.IO) {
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
            SupabaseClient.client.postgrest.from("AI_MESSAGES").insert(message)
            true
        } catch (e: Exception) {
            Log.e(TAG, "appendMessage error", e)
            false
        }
    }

    suspend fun getRecentMessages(conversationId: String, limit: Int = 50): List<AiMessage> = withContext(Dispatchers.IO) {
        try {
            val messages = SupabaseClient.client.postgrest.from("AI_MESSAGES")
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
            Log.e(TAG, "getRecentMessages error", e)
            emptyList()
        }
    }
}
