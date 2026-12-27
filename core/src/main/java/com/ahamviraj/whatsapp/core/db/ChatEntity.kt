package com.ahamviraj.whatsapp.core.db

import androidx.room.ColumnInfo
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
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "''") val avatarUrl: String = "",
    @ColumnInfo(defaultValue = "''") val avatarFullUrl: String = "",
    @ColumnInfo(defaultValue = "''") val phoneNumber: String = "",
    @ColumnInfo(defaultValue = "''") val about: String = "",
    @ColumnInfo(defaultValue = "0") val isChannel: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isCommunity: Boolean = false,
    @ColumnInfo(defaultValue = "''") val labels: String = "",
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false
)
