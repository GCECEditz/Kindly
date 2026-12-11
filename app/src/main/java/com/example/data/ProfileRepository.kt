package com.example.data

import android.util.Log
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class UserProfile(
    val userId: String,
    val fullName: String,
    val role: String,
    val email: String,
    val verified: Boolean? = true
)

@Serializable
private data class UsersRow(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    val email: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

object ProfileRepository {
    private const val TAG = "KindlyDB"

    suspend fun getProfile(userId: String): UserProfile? = withContext(Dispatchers.IO) {
        val cleanUserId = userId.trim().lowercase()
        if (cleanUserId.isBlank() || cleanUserId == "anonymous_user") return@withContext null
        try {
            val rows = SupabaseClient.client.postgrest.from(DbTables.USERS)
                .select() {
                    filter {
                        eq("user_id", cleanUserId)
                    }
                }
                .decodeList<UsersRow>()

            val row = rows.firstOrNull() ?: return@withContext null
            UserProfile(
                userId = row.userId ?: cleanUserId,
                fullName = row.displayName ?: cleanUserId.substringBefore("@"),
                role = "DONOR",
                email = row.email ?: cleanUserId,
                verified = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.USERS}: ${e.message}", e)
            null
        }
    }

    suspend fun updateProfile(userId: String, fullName: String, role: String): Boolean = withContext(Dispatchers.IO) {
        val cleanUserId = userId.trim().lowercase()
        if (cleanUserId.isBlank() || cleanUserId == "anonymous_user") return@withContext false
        try {
            @Serializable
            data class UsersUpdatePayload(
                @SerialName("display_name") val displayName: String
            )

            val payload = UsersUpdatePayload(
                displayName = fullName.trim()
            )

            SupabaseClient.client.postgrest.from(DbTables.USERS).update(payload) {
                filter {
                    eq("user_id", cleanUserId)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error updating ${DbTables.USERS}: ${e.message}", e)
            false
        }
    }
}
