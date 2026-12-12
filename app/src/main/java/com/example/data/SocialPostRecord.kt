package com.example.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SocialPostRecord(

    @SerialName("post_id")
    val postId: String,

    @SerialName("user_id")
    val userId: String,

    @SerialName("ngo_id")
    val ngoId: String,

    val platform: String,

    val caption: String,

    @SerialName("poster_url")
    val posterUrl: String? = null,

    val status: String = "draft",

    @SerialName("created_at")
    val createdAt: String,

    @SerialName("updated_at")
    val updatedAt: String,

    @SerialName("posted_at")
    val postedAt: String? = null
)