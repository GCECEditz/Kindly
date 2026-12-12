package com.example

enum class Screen {
    SignInUp,
    Home,
    SelectNgo,
    Profile,
    Feed,
    SocialMedia,
    AskAi,
    Budget,
    QrCode,
    Donation,
    Donate,
    PaymentResult,
    DonationHistory,
    Proposals,
    ProposalEditor,
    Register,
    EditProfile
}

data class Ngo(
    val id: String,
    val name: String,
    val website: String,
    val email: String,
    val description: String,
    val initials: String,
    val docTemplateUrl: String
)



data class Budget(
    val id: String,
    val name: String,
    val info: String,
    val details: String,
    val sheetLink: String
)



data class SocialDraft(
    val platform: String,
    val text: String,
    val isPosted: Boolean = false,
    val id: String = java.util.UUID.randomUUID().toString(),
    val ngoId: String = "",
    val ngoName: String = "",
    val posterPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val postedAt: Long? = null
)

data class NotificationItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val eventType: String = "GENERAL"
)