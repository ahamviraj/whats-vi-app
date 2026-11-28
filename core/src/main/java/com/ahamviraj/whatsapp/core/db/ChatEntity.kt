package com.ahamviraj.whatsapp.core.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isGroup: Boolean,
    val unreadCount: Int,
    val timestamp: Long,
    val archived: Boolean,
    val pinned: Boolean,
    val lastMessageText: String,
    val lastMessageTimestamp: Long,
    val lastMessageFromMe: Boolean,
    val updatedAt: Long
)
