package com.example.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Proposal(
    @SerialName("proposal_id") val proposalId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("ngo_id") val ngoId: String,
    val title: String,
    val body: String,
    @SerialName("document_url") val documentUrl: String? = null,
    val status: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("sent_at") val sentAt: String? = null
)

@Serializable
data class Donation(
    @SerialName("donation_id") val donationId: String,
    @SerialName("donor_id") val donorId: String,
    @SerialName("ngo_id") val ngoId: String,
    val amount: Double,
    @SerialName("personal_message") val personalMessage: String? = null,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("donor_display_name") val donorDisplayName: String? = null,
    val status: String,
    @SerialName("platform_fee") val platformFee: Double,
    @SerialName("ngo_share") val ngoShare: Double,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class PaymentTransaction(
    @SerialName("payment_id") val paymentId: String,
    @SerialName("donation_id") val donationId: String,
    @SerialName("gateway_reference") val gatewayReference: String? = null,
    val amount: Double,
    @SerialName("gateway_fee") val gatewayFee: Double,
    @SerialName("payment_status") val paymentStatus: String,
    @SerialName("processed_at") val processedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AiConversation(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("context_type") val contextType: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AiMessage(
    @SerialName("message_id") val messageId: String,
    @SerialName("conversation_id") val conversationId: String,
    val sender: String,
    @SerialName("message_text") val messageText: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class BudgetRecord(
    @SerialName("budget_id") val budgetId: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val description: String? = null,
    @SerialName("spreadsheet_url") val spreadsheetUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

object Statuses {
    object Proposal {
        const val DRAFT = "draft"
        const val SENT = "sent"
        const val APPROVED = "approved"
        const val REJECTED = "rejected"
    }

    object Donation {
        const val PENDING = "pending"
        const val CONFIRMED = "confirmed"
        const val FAILED = "failed"
        const val RETRACTED = "retracted"
        const val EXPIRED = "expired"
        const val REFUNDED = "refunded"
        const val VOIDED = "voided"
    }

    object Ai {
        const val CONTEXT_GENERAL = "GENERAL"
        const val CONTEXT_PROPOSAL = "PROPOSAL"
        const val CONTEXT_BUDGET = "BUDGET"
        const val SENDER_USER = "user"
        const val SENDER_AI = "ai"
    }
}
