package com.example.data

import com.example.NotificationItem

object NotificationSyncManager {

    fun isEnabled(): Boolean {
        return NotificationRepository.isCloudSyncEnabled()
    }

    // CREATE: Synchronize a new notification
    suspend fun createNotification(
        item: NotificationItem,
        userId: String,
        eventType: String
    ): Result<NotificationRecord> {

        val record = NotificationMapper.toRecord(
            item = item,
            userId = userId,
            eventType = eventType
        )

        return NotificationRepository.createNotification(record)
    }

    // READ: Retrieve cloud notifications
    suspend fun loadNotifications(
        userId: String
    ): Result<List<NotificationRecord>> {

        return NotificationRepository.getNotifications(userId)
    }

    // UPDATE: Mark as read or unread
    suspend fun updateReadStatus(
        notificationId: String,
        userId: String,
        isRead: Boolean
    ): Result<NotificationRecord> {

        return NotificationRepository.updateReadStatus(
            notificationId = notificationId,
            userId = userId,
            isRead = isRead
        )
    }

    // DELETE: Remove selected notification
    suspend fun deleteNotification(
        notificationId: String,
        userId: String
    ): Result<Boolean> {

        return NotificationRepository.deleteNotification(
            notificationId = notificationId,
            userId = userId
        )
    }

    // DELETE: Clear all user notifications
    suspend fun clearNotifications(
        userId: String
    ): Result<Int> {

        return NotificationRepository.clearNotifications(userId)
    }
}