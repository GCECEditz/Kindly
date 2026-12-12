package com.example.data

import com.example.NotificationItem
import java.time.Instant

object NotificationMapper {

    fun toRecord(
        item: NotificationItem,
        userId: String,
        eventType: String = item.eventType
    ): NotificationRecord {

        return NotificationRecord(
            notificationId = item.id,
            userId = userId,
            type = eventType,
            eventText = item.message,
            isRead = item.isRead,
            createdAt = Instant
                .ofEpochMilli(item.timestamp)
                .toString()
        )
    }

    fun toItem(
        record: NotificationRecord
    ): NotificationItem {

        return NotificationItem(
            id = record.notificationId,
            message = record.eventText,
            timestamp = record.createdAt?.let {
                Instant.parse(it).toEpochMilli()
            } ?: 0L,
            isRead = record.isRead,
            eventType = record.type
        )
    }
}