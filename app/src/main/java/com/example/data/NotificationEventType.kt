package com.example.data

object NotificationEventType {

    const val DONATION = "DONATION"
    const val PROPOSAL = "PROPOSAL"
    const val SOCIAL_MEDIA = "SOCIAL_MEDIA"
    const val BUDGET = "BUDGET"
    const val MILESTONE = "MILESTONE"
    const val REPORT = "REPORT"
    const val GENERAL = "GENERAL"

    fun isValid(type: String): Boolean {
        return type in setOf(
            DONATION,
            PROPOSAL,
            SOCIAL_MEDIA,
            BUDGET,
            MILESTONE,
            REPORT,
            GENERAL
        )
    }
}