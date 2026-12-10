package com.example

import android.util.Log
import com.example.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    // Working model ID rotation: tries "gemini-2.5-flash" first, falls back to "gemini-2.0-flash" on 404/not-found.
    private const val MODEL_PRIMARY = "gemini-3.5-flash-lite"
    private const val MODEL_FALLBACK = "gemini-3.0-flash-lite"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun getResponse(chatHistory: List<ChatMessage>, prompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (_: Exception) {
            ""
        }

        if (apiKey.isEmpty()) {
            Log.w(TAG, "Gemini API key is not set. Using simulated response.")
            return@withContext "AI is unavailable right now — showing a general suggestion instead.\n\n${getSimulatedResponse(prompt)}"
        }

        val primaryResult = callGeminiModel(apiKey, chatHistory, prompt, MODEL_PRIMARY)
        if (primaryResult.isSuccess) {
            return@withContext primaryResult.getOrThrow()
        } else {
            val errMessage = primaryResult.exceptionOrNull()?.message ?: ""
            Log.w(TAG, "Primary model $MODEL_PRIMARY failed ($errMessage). Trying fallback $MODEL_FALLBACK.")
            
            val fallbackResult = callGeminiModel(apiKey, chatHistory, prompt, MODEL_FALLBACK)
            if (fallbackResult.isSuccess) {
                return@withContext fallbackResult.getOrThrow()
            } else {
                Log.e(TAG, "Both Gemini models failed. Falling back to offline assistant.", fallbackResult.exceptionOrNull())
                return@withContext "AI is unavailable right now — showing a general suggestion instead.\n\n${getSimulatedResponse(prompt)}"
            }
        }
    }

    private fun callGeminiModel(apiKey: String, chatHistory: List<ChatMessage>, prompt: String, modelId: String): Result<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"

        val contentsArray = JSONArray().apply {
            for (message in chatHistory) {
                put(JSONObject().apply {
                    val role = if (message.isUser) "user" else "model"
                    put("role", role)
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", message.text) })
                    })
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", prompt) })
                })
            })
        }

        val jsonPayload = JSONObject().apply {
            put("contents", contentsArray)
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("text", "You are Kindly AI, a smart assistant helping NGOs and donors across Malaysia raise funds and run successful campaigns. Keep your answers clear, actionable, friendly, and structured. Incorporate SDG 17 (Partnerships for the Goals) where relevant. You do not have to reintroduce yourself after your first response")
                        }
                    )
                })
            })
        }

        val requestBody = jsonPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .post(requestBody)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    return Result.failure(Exception("API Error: status code ${response.code}, body: $errBody"))
                }

                val responseBody = response.body?.string() ?: return Result.failure(Exception("Empty response body"))
                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.optJSONArray("candidates")
                val firstCandidate = candidates?.optJSONObject(0)
                val content = firstCandidate?.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val firstPart = parts?.optJSONObject(0)
                val text = firstPart?.optString("text")

                if (!text.isNullOrEmpty()) {
                    Result.success(text)
                } else {
                    Result.failure(Exception("Empty text in Gemini response"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Context-aware fallback simulated responses
    private fun getSimulatedResponse(prompt: String): String {
        val lower = prompt.lowercase()
        return when {
            lower.contains("draft") || lower.contains("comprehensive fundraising proposal") -> {
                "**Proposed Proposal Draft**\n\n" +
                "**Title:** Subsidised Care & Community Impact Initiative — Partnership Proposal\n\n" +
                "**Executive Summary:**\n" +
                "This proposal outlines a strategic fundraising collaboration between university volunteers and the target NGO. By combining student-led awareness campaigns with Kindly's digital donation platform, we aim to raise vital funds supporting subsidised patient care and community outreach.\n\n" +
                "**Key Objectives:**\n" +
                "1. Raise RM500.00 in online contributions through secure QR campaigns.\n" +
                "2. Engage student volunteers in advocacy and community service under SDG 17 (Partnerships for the Goals).\n" +
                "3. Deliver transparent weekly progress reports and closing impact summaries.\n\n" +
                "**Fund Allocation:**\n" +
                "- 95% of confirmed donations go directly to the NGO.\n" +
                "- 5% platform fee covers secure payment processing and digital infrastructure."
            }
            lower.contains("review") || lower.contains("improvement") || lower.contains("actionable") -> {
                "**Proposal Review & Improvement Checklist**\n\n" +
                "1. **Specificity:** Ensure the fundraising target (e.g., RM500) matches the scope of planned activities.\n" +
                "2. **Clarity of Deliverables:** Explicitly outline what student volunteers will produce (e.g., social media assets, weekly reports).\n" +
                "3. **Alignment:** Highlight mutual benefits for students (leadership, credit/volunteer hours) and the NGO (sustained community support)."
            }
            lower.contains("criteria") || lower.contains("approval") || lower.contains("missing") -> {
                "**NGO Approval Criteria Checklist**\n\n" +
                "1. **Compliance:** Ensure all campaigns adhere to university fundraising guidelines and local regulations.\n" +
                "2. **Transparency:** Confirm that donation tracking through Kindly's live progress counter meets NGO reporting standards.\n" +
                "3. **Point of Contact:** Establish a designated liaison officer at the NGO for weekly check-ins."
            }
            lower.contains("proposal") || lower.contains("optimize") -> {
                "Here are 3 ways to optimize your project proposal:\n\n" +
                "1. **Quantify the Impact**: Clearly state how funds will directly translate to community care.\n" +
                "2. **University Collaboration**: Emphasize student-NGO alignment (SDG 17).\n" +
                "3. **Incentive Structure**: Propose offering student participation certificates."
            }
            lower.contains("budget") || lower.contains("fund") -> {
                "For your project budget, I recommend allocating:\n\n" +
                "- **40% Procurement**: Essential supplies and materials.\n" +
                "- **30% Promotion**: Digital awareness and outreach.\n" +
                "- **20% Logistics**: Operations and coordination.\n" +
                "- **10% Contingency**: Emergency reserve."
            }
            else -> {
                "Remember to coordinate with your target NGO early and align your efforts under SDG 17 to maximize impact!"
            }
        }
    }
}
