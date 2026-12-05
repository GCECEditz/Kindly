package com.example.data

import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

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
        // Return the Supabase Auth user's UID when a session exists,
        // otherwise fall back to the app's current identity value (the loggedInEmail field).
        // one-line swap when the Account module lands — the team already created Google Sign-In OAuth client credentials (package com.example + debug SHA-1) during the UniFunder prototype, so the Account module can link Google Sign-In to Supabase Auth
        return currentEmail.ifBlank { "anonymous_user" }
    }

    suspend fun logActivity(
        userId: String,
        title: String,
        message: String,
        type: String
    ): Boolean = withContext(Dispatchers.IO) {
        // TODO: signature + event types to be agreed with the Notification module owner
        try {
            val record = NotificationRecord(
                userId = userId,
                title = title,
                message = message,
                type = type
            )
            SupabaseClient.client.postgrest.from("NOTIFICATIONS").insert(record)
            true
        } catch (e: Exception) {
            false
        }
    }
}

@Serializable
data class NotificationRecord(
    @SerialName("user_id")
    val userId: String,
    val title: String,
    val message: String,
    val type: String,
    @SerialName("created_at")
    val createdAt: String? = null
)
