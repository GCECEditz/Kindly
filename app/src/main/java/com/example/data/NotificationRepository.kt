package com.example.data

import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

object NotificationRepository {

    private const val CLOUD_SYNC_ENABLED = false

    fun isCloudSyncEnabled(): Boolean {
        return CLOUD_SYNC_ENABLED
    }

    private fun requireCloudAccess() {
        check(CLOUD_SYNC_ENABLED) {
            "Notification cloud synchronization is disabled."
        }
    }

    private fun validateId(id: String) {
        require(
            id.isNotBlank() &&
                    id.length <= 36 &&
                    id != "anonymous_user"
        ) {
            "Invalid record ID."
        }
    }

    private suspend fun <T> execute(
        action: suspend () -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            requireCloudAccess()
            Result.success(action())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // CREATE: Insert a new notification
    suspend fun createNotification(
        record: NotificationRecord
    ): Result<NotificationRecord> = execute {

        validateId(record.notificationId)
        validateId(record.userId)

        require(record.type.isNotBlank() &&
                record.type.length <= 50)

        require(record.eventText.isNotBlank())

        val notification = record.copy(
            createdAt = record.createdAt
                ?: Instant.now().toString()
        )

        SupabaseClient.client.postgrest
            .from(DbTables.NOTIFICATIONS)
            .insert(notification) {
                select()
            }
            .decodeList<NotificationRecord>()
            .single()
    }

    // READ: Retrieve user notifications
    suspend fun getNotifications(
        userId: String
    ): Result<List<NotificationRecord>> = execute {

        validateId(userId)

        SupabaseClient.client.postgrest
            .from(DbTables.NOTIFICATIONS)
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<NotificationRecord>()
            .sortedByDescending {
                it.createdAt?.let { timestamp ->
                    Instant.parse(timestamp)
                } ?: Instant.EPOCH
            }
    }

    @Serializable
    private data class ReadStatusPayload(
        @SerialName("is_read")
        val isRead: Boolean
    )

    // UPDATE: Mark notification as read or unread
    suspend fun updateReadStatus(
        notificationId: String,
        userId: String,
        isRead: Boolean
    ): Result<NotificationRecord> = execute {

        validateId(notificationId)
        validateId(userId)

        val payload = ReadStatusPayload(isRead)

        SupabaseClient.client.postgrest
            .from(DbTables.NOTIFICATIONS)
            .update(payload) {
                filter {
                    eq("notification_id", notificationId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeList<NotificationRecord>()
            .single()
    }

    // DELETE: Remove an individual notification
    suspend fun deleteNotification(
        notificationId: String,
        userId: String
    ): Result<Boolean> = execute {

        validateId(notificationId)
        validateId(userId)

        val deleted = SupabaseClient.client.postgrest
            .from(DbTables.NOTIFICATIONS)
            .delete {
                filter {
                    eq("notification_id", notificationId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeList<NotificationRecord>()

        check(deleted.size == 1) {
            "The selected notification could not be deleted."
        }

        true
    }

    // DELETE: Clear all notifications for a user
    suspend fun clearNotifications(
        userId: String
    ): Result<Int> = execute {

        validateId(userId)

        SupabaseClient.client.postgrest
            .from(DbTables.NOTIFICATIONS)
            .delete {
                filter {
                    eq("user_id", userId)
                }
                select()
            }
            .decodeList<NotificationRecord>()
            .size
    }
}