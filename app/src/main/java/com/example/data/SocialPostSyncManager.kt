package com.example.data

import com.example.SocialDraft

object SocialPostSyncManager {

    fun isEnabled(): Boolean {
        return SocialPostRepository.isCloudSyncEnabled()
    }

    // Synchronize a newly created draft
    suspend fun createDraft(
        draft: SocialDraft,
        userId: String,
        posterUrl: String? = null
    ): Result<SocialPostRecord> {

        val record = SocialPostMapper.toRecord(
            draft = draft,
            userId = userId,
            posterUrl = posterUrl
        )

        return SocialPostRepository.createPost(record)
    }

    // Retrieve saved cloud records
    suspend fun loadDrafts(
        userId: String
    ): Result<List<SocialPostRecord>> {

        return SocialPostRepository.getUserPosts(userId)
    }

    // Synchronize edited draft
    suspend fun updateDraft(
        draft: SocialDraft,
        userId: String
    ): Result<SocialPostRecord> {

        return SocialPostRepository.updatePost(
            postId = draft.id,
            userId = userId,
            platform = draft.platform,
            caption = draft.text
        )
    }

    // Synchronize posted status
    suspend fun markAsPosted(
        draftId: String,
        userId: String
    ): Result<SocialPostRecord> {

        return SocialPostRepository.markAsPosted(
            postId = draftId,
            userId = userId
        )
    }

    // Synchronize deleted draft
    suspend fun deleteDraft(
        draftId: String,
        userId: String
    ): Result<Boolean> {

        return SocialPostRepository.deletePost(
            postId = draftId,
            userId = userId
        )
    }
}