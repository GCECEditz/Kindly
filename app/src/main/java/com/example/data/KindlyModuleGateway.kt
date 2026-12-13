package com.example.data

import com.example.BuildConfig
import com.example.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Only the public API key and verified user access token are used on Android.
object KindlyModuleGateway {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    @Volatile private var activeEmail: String? = null

    fun activate(email: String) { activeEmail = email.trim().lowercase() }
    fun deactivate() { activeEmail = null }
    fun isActive(email: String): Boolean = activeEmail == email.trim().lowercase()

    suspend fun call(email: String, action: String, payload: JsonObject = buildJsonObject {}): String = withContext(Dispatchers.IO) {
        val owner = email.trim().lowercase()
        check(owner.isNotBlank() && isActive(owner)) { "Sign in to Kindly with your verified account." }
        val session = SupabaseClient.client.auth.currentSessionOrNull() ?: error("Sign in to Kindly again.")
        check(session.user?.email?.trim()?.lowercase() == owner) { "Account mismatch." }
        val url = BuildConfig.SUPABASE_URL.trim().trimEnd('/').toHttpUrl().newBuilder()
            .addPathSegments("rest/v1/rpc/kindly_module_access").build()
        check(url.isHttps && url.host.endsWith(".supabase.co"))
        val body = buildJsonObject { put("p_action", action); put("p_payload", payload) }
        val request = Request.Builder().url(url)
            .header("apikey", BuildConfig.SUPABASE_API_KEY.trim())
            .header("Authorization", "Bearer ${session.accessToken}")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "KindlyDB operation failed: HTTP ${response.code}" }
            check(isActive(owner)) { "Account changed." }
            response.body?.string() ?: error("Empty database response.")
        }
    }
}
