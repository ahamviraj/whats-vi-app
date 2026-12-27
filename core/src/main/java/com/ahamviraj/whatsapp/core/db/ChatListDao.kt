package com.ahamviraj.whatsapp.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatListDao {
    @Query("SELECT * FROM chat_lists ORDER BY orderIndex ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ChatListEntity>>

    @Query("SELECT * FROM chat_lists ORDER BY orderIndex ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<ChatListEntity>

    @Upsert
    suspend fun upsertAll(lists: List<ChatListEntity>)

    @Query("DELETE FROM chat_lists")
    suspend fun clear()
}
