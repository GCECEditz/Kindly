package com.example.data

import android.util.Log
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class FeeSplit(
    val platformFee: Double,
    val ngoShare: Double
)

object KindlyUtils {
    var currentEmail: String = ""

    fun formatRm(amount: Double): String {
        return "RM " + String.format(Locale.US, "%.2f", amount)
    }

    fun splitFees(amount: Double): FeeSplit {
        val total = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
        val platformFee = total.multiply(BigDecimal("0.05")).setScale(2, RoundingMode.HALF_UP)
        val ngoShare = total.subtract(platformFee).setScale(2, RoundingMode.HALF_UP)
        return FeeSplit(platformFee.toDouble(), ngoShare.toDouble())
    }

    fun validateDonationAmount(text: String): Boolean {
        val d = text.trim().toDoubleOrNull() ?: return false
        if (d <= 0.0) return false
        val parts = text.trim().split(".")
        if (parts.size > 2) return false
        if (parts.size == 2 && parts[1].length > 2) return false
        return true
    }

    fun validateUrl(text: String): Boolean {
        if (text.isBlank()) return true
        val trimmed = text.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
    }

    fun validateRequired(text: String): Boolean {
        return text.isNotBlank()
    }

    fun currentUserUid(): String {
        return currentEmail.ifBlank { "anonymous_user" }
    }

    suspend fun ensureUserRow(userEmail: String, displayName: String = "") = withContext(Dispatchers.IO) {
        val cleanEmail = userEmail.trim().lowercase()
        if (cleanEmail.isBlank()) return@withContext
        try {
            val user = UserRecord(
                userId = cleanEmail,
                displayName = displayName.ifBlank { cleanEmail.substringBefore("@") },
                email = cleanEmail,
                createdAt = Instant.now().toString()
            )
            SupabaseClient.client.postgrest.from(DbTables.USERS).upsert(user)
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error upserting user row into ${DbTables.USERS}: ${e.message}", e)
        }
    }

    suspend fun logActivity(
        userId: String,
        title: String,
        message: String,
        type: String,
        notificationId: String = UUID.randomUUID().toString()
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanUserId = userId.trim().lowercase()
        if (cleanUserId.isBlank() || cleanUserId == "anonymous_user") {
            Log.e("KindlyDB", "logActivity blocked: invalid user_id [$userId]")
            return@withContext false
        }
        try {
            val record = NotificationRecord(
                notificationId = notificationId,
                userId = cleanUserId,
                type = type,
                eventText = "$title: $message",
                createdAt = Instant.now().toString()
            )
            KindlyModuleGateway.call(cleanUserId, "notification_create",
                KindlyModuleGateway.json.encodeToJsonElement(record).jsonObject)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error inserting notification into ${DbTables.NOTIFICATIONS}: ${e.message}", e)
            false
        }
    }
}

@Serializable
data class NotificationRecord(
    @SerialName("notification_id") val notificationId: String = UUID.randomUUID().toString(),
    @SerialName("user_id") val userId: String,
    @SerialName("event_type") val type: String,
    @SerialName("event_text") val eventText: String,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)
