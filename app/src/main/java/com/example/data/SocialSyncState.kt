package com.example.data

enum class SocialSyncStatus {
    DISABLED,
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR
}

data class SocialSyncState(
    val status: SocialSyncStatus = SocialSyncStatus.DISABLED,
    val lastSyncedAt: Long? = null,
    val errorMessage: String? = null
)