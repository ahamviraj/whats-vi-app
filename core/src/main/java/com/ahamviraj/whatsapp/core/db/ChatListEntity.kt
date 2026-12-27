package com.ahamviraj.whatsapp.core.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One chat list / label configured on the signed-in WhatsApp account.
 *
 * [type] mirrors WhatsApp's label type: 1 = Unread, 2 = Groups,
 * 3 = Favorites, 5 = Custom, 6 = Communities.
 */
@Entity(tableName = "chat_lists")
data class ChatListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorIndex: Int = 0,
    val count: Int = 0,
    val chatCount: Int = 0,
    val orderIndex: Int = 0,
    val isActive: Boolean = true,
    val type: Int = 5,
    val isImmutable: Boolean = false,
    val updatedAt: Long = 0L
)
