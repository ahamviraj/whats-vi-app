package com.ahamviraj.whatsapp.core.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "calls")
data class CallEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val chatName: String,
    val isGroup: Boolean,
    val outgoing: Boolean,
    val isVideo: Boolean,
    val outcome: String,
    val durationSeconds: Int,
    val timestamp: Long,
    val updatedAt: Long
)
