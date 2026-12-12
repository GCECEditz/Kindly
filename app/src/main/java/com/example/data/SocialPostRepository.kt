package com.example.data

import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

object SocialPostRepository {

    private const val TABLE_NAME = "social_posts"

    // Keep disabled until secure authentication
    // and RLS policies are implemented.
    private const val CLOUD_SYNC_ENABLED = false

    fun isCloudSyncEnabled(): Boolean {
        return CLOUD_SYNC_ENABLED
    }

    fun isValidPost(post: SocialPostRecord): Boolean {
        return post.postId.isNotBlank() &&
                post.userId.isNotBlank() &&
                post.ngoId.isNotBlank() &&
                post.platform.isNotBlank() &&
                post.platform.length <= 30 &&
                post.caption.isNotBlank() &&
                post.status in listOf("draft", "posted") &&
                post.postId.length <= 36 &&
                post.userId.length <= 36 &&
                post.ngoId.length <= 36 &&
                (post.posterUrl?.length ?: 0) <= 500
    }

    private fun requireCloudAccess() {
        check(CLOUD_SYNC_ENABLED) {
            "Social media cloud synchronization is disabled."
        }
    }

    private fun validateId(id: String) {
        require(id.isNotBlank() && id.length <= 36) {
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

    // CREATE: Save a new social media post
    suspend fun createPost(
        post: SocialPostRecord
    ): Result<SocialPostRecord> = execute {

        require(isValidPost(post)) {
            "Invalid social media post."
        }

        SupabaseClient.client.postgrest
            .from(TABLE_NAME)
            .insert(post) {
                select()
            }
            .decodeList<SocialPostRecord>()
            .single()
    }

    // READ: Retrieve posts belonging to the user
    suspend fun getUserPosts(
        userId: String
    ): Result<List<SocialPostRecord>> = execute {

        validateId(userId)

        SupabaseClient.client.postgrest
            .from(TABLE_NAME)
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<SocialPostRecord>()
            .sortedByDescending {
                Instant.parse(it.createdAt)
            }
    }

    @Serializable
    private data class UpdatePostPayload(
        val platform: String,
        val caption: String,

        @SerialName("updated_at")
        val updatedAt: String
    )

    // UPDATE: Edit platform and caption
    suspend fun updatePost(
        postId: String,
        userId: String,
        platform: String,
        caption: String
    ): Result<SocialPostRecord> = execute {

        validateId(postId)
        validateId(userId)

        require(platform.isNotBlank() &&
                platform.length <= 30) {
            "Invalid platform."
        }

        require(caption.isNotBlank()) {
            "Caption cannot be empty."
        }

        val payload = UpdatePostPayload(
            platform = platform.trim(),
            caption = caption.trim(),
            updatedAt = Instant.now().toString()
        )

        SupabaseClient.client.postgrest
            .from(TABLE_NAME)
            .update(payload) {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeList<SocialPostRecord>()
            .single()
    }

    @Serializable
    private data class PostedPayload(
        val status: String,

        @SerialName("posted_at")
        val postedAt: String,

        @SerialName("updated_at")
        val updatedAt: String
    )

    // UPDATE: Mark a draft as posted
    suspend fun markAsPosted(
        postId: String,
        userId: String
    ): Result<SocialPostRecord> = execute {

        validateId(postId)
        validateId(userId)

        val now = Instant.now().toString()

        val payload = PostedPayload(
            status = "posted",
            postedAt = now,
            updatedAt = now
        )

        SupabaseClient.client.postgrest
            .from(TABLE_NAME)
            .update(payload) {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                    eq("status", "draft")
                }
                select()
            }
            .decodeList<SocialPostRecord>()
            .single()
    }

    // DELETE: Remove a selected post
    suspend fun deletePost(
        postId: String,
        userId: String
    ): Result<Boolean> = execute {

        validateId(postId)
        validateId(userId)

        val deletedPosts = SupabaseClient.client.postgrest
            .from(TABLE_NAME)
            .delete {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeList<SocialPostRecord>()

        check(deletedPosts.size == 1) {
            "The selected post could not be deleted."
        }

        true
    }
}