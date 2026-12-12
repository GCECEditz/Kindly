package com.example.data

import com.example.SocialDraft
import java.time.Instant

object SocialPostMapper {

    // Convert local draft into a Supabase record
    fun toRecord(
        draft: SocialDraft,
        userId: String,
        posterUrl: String? = null
    ): SocialPostRecord {

        return SocialPostRecord(
            postId = draft.id,
            userId = userId,
            ngoId = draft.ngoId,
            platform = draft.platform,
            caption = draft.text,
            posterUrl = posterUrl,

            status = if (draft.isPosted) {
                "posted"
            } else {
                "draft"
            },

            createdAt = Instant
                .ofEpochMilli(draft.createdAt)
                .toString(),

            updatedAt = Instant
                .ofEpochMilli(draft.updatedAt)
                .toString(),

            postedAt = draft.postedAt?.let {
                Instant.ofEpochMilli(it).toString()
            }
        )
    }

    // Convert Supabase record into a local draft
    fun toDraft(
        record: SocialPostRecord,
        ngoName: String,
        localPosterPath: String = ""
    ): SocialDraft {

        return SocialDraft(
            id = record.postId,
            platform = record.platform,
            text = record.caption,
            isPosted = record.status == "posted",
            ngoId = record.ngoId,
            ngoName = ngoName,
            posterPath = localPosterPath,

            createdAt = Instant
                .parse(record.createdAt)
                .toEpochMilli(),

            updatedAt = Instant
                .parse(record.updatedAt)
                .toEpochMilli(),

            postedAt = record.postedAt?.let {
                Instant.parse(it).toEpochMilli()
            }
        )
    }
}