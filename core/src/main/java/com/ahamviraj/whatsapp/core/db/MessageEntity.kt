package com.ahamviraj.whatsapp.core.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [Index("chatId"), Index("timestamp")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val fromMe: Boolean,
    val timestamp: Long,
    val type: String,
    val body: String,
    val senderId: String,
    val isForwarded: Boolean,
    val ack: Int,
    val updatedAt: Long
)
