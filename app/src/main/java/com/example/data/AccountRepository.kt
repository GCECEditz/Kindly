package com.example.data

import android.util.Log
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.time.Instant

@Serializable
data class UserRecord(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    val email: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

data class AuthResult(
    val success: Boolean,
    val error: String? = null,
    val fullName: String? = null,
    val role: String? = null
)

object AccountRepository {
    private const val TAG = "KindlyDB"

    private fun sha256Hex(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: String
    ): AuthResult = withContext(Dispatchers.IO) {
        val trimmedName = fullName.trim()
        val cleanEmail = email.trim().lowercase()

        if (trimmedName.isBlank()) {
            return@withContext AuthResult(false, "Full name cannot be blank.")
        }
        if (!cleanEmail.contains("@") || cleanEmail.contains(" ")) {
            return@withContext AuthResult(false, "Please enter a valid email address.")
        }
        if (password.length < 6) {
            return@withContext AuthResult(false, "Password must be at least 6 characters.")
        }
        if (role != "DONOR" && role != "FUNDRAISER") {
            return@withContext AuthResult(false, "Invalid role selected.")
        }

        try {
            val existing = SupabaseClient.client.postgrest.from(DbTables.USERS)
                .select() {
                    filter {
                        eq("user_id", cleanEmail)
                    }
                }
                .decodeList<UserRecord>()

            if (existing.isNotEmpty()) {
                return@withContext AuthResult(false, "An account with this email already exists. Please sign in.")
            }

            SupabaseClient.client.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            val newUser = UserRecord(
                userId = cleanEmail,
                displayName = trimmedName,
                email = cleanEmail,
                createdAt = Instant.now().toString()
            )

            SupabaseClient.client.postgrest.from(DbTables.USERS).insert(newUser)
            // With email confirmation enabled, sign in after confirming the email.
            AuthResult(false, "Account created. Confirm your email, then sign in.")
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting into ${DbTables.USERS}: ${e.message}", e)
            AuthResult(false, "Registration failed — please try again.")
        }
    }

    suspend fun signIn(
        email: String,
        password: String
    ): AuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()

        if (!cleanEmail.contains("@") || cleanEmail.contains(" ")) {
            return@withContext AuthResult(false, "Please enter a valid email address.")
        }
        if (password.isBlank()) {
            return@withContext AuthResult(false, "Password cannot be blank.")
        }

        try {
            val rows = SupabaseClient.client.postgrest.from(DbTables.USERS)
                .select() {
                    filter {
                        eq("user_id", cleanEmail)
                    }
                }
                .decodeList<UserRecord>()

            val row = rows.firstOrNull()
                ?: return@withContext AuthResult(false, "No Kindly account found for this email. Create one first.")

            SupabaseClient.client.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            check(SupabaseClient.client.auth.currentSessionOrNull()?.user?.email?.lowercase() == cleanEmail)
            AuthResult(true, fullName = row.displayName, role = "DONOR")
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.USERS}: ${e.message}", e)
            AuthResult(false, "Sign-in failed — please try again.")
        }
    }

    suspend fun ensureGoogleUserRow(
        email: String,
        displayName: String
    ) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return@withContext

        try {
            val existing = SupabaseClient.client.postgrest.from(DbTables.USERS)
                .select() {
                    filter {
                        eq("user_id", cleanEmail)
                    }
                }
                .decodeList<UserRecord>()

            if (existing.isEmpty()) {
                val newUser = UserRecord(
                    userId = cleanEmail,
                    displayName = displayName.ifBlank { cleanEmail.substringBefore("@") },
                    email = cleanEmail,
                    createdAt = Instant.now().toString()
                )
                SupabaseClient.client.postgrest.from(DbTables.USERS).insert(newUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting Google user into ${DbTables.USERS}: ${e.message}", e)
        }
    }
}
