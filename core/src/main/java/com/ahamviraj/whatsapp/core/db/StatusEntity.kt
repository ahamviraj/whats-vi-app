package com.ahamviraj.whatsapp.core.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "statuses")
data class StatusEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phoneNumber: String,
    val about: String,
    val avatarUrl: String,
    val latestTimestamp: Long,
    val unviewedCount: Int,
    val itemsJson: String,
    val updatedAt: Long
)
