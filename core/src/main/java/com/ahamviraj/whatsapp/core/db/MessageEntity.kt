package com.ahamviraj.whatsapp.core.db

import androidx.room.ColumnInfo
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
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "''") val caption: String = "",
    @ColumnInfo(defaultValue = "''") val thumbnail: String = "",
    @ColumnInfo(defaultValue = "''") val mimeType: String = "",
    @ColumnInfo(defaultValue = "0") val mediaWidth: Int = 0,
    @ColumnInfo(defaultValue = "0") val mediaHeight: Int = 0,
    @ColumnInfo(defaultValue = "0") val mediaDuration: Int = 0,
    @ColumnInfo(defaultValue = "''") val fileName: String = "",
    @ColumnInfo(defaultValue = "0") val mediaSize: Long = 0,
    @ColumnInfo(defaultValue = "''") val reactions: String = ""
)
