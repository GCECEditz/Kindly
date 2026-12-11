package com.example.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FundraisingProgress(
    @SerialName("progress_id") val progressId: String,
    @SerialName("ngo_id") val ngoId: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("starting_amount") val startingAmount: Double = 0.0,
    @SerialName("goal_amount") val goalAmount: Double = 500.0,
    @SerialName("donation_channel_url") val donationChannelUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    val id: Long get() = progressId.hashCode().toLong()
    val user_id: String get() = createdBy
    val ngo_id: String get() = ngoId
    val goal_amount: Double get() = goalAmount
    val raised_amount: Double get() = startingAmount
    val qr_content: String get() = donationChannelUrl ?: "https://kindly.org/donate/$ngoId"
}
