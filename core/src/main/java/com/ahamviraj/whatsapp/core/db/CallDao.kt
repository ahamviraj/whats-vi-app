package com.ahamviraj.whatsapp.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CallDao {
    @Query("SELECT * FROM calls ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<CallEntity>>

    @Query("SELECT * FROM calls ORDER BY timestamp DESC")
    suspend fun getAll(): List<CallEntity>

    @Upsert
    suspend fun upsertAll(calls: List<CallEntity>)

    @Query("DELETE FROM calls WHERE chatId = :chatId")
    suspend fun deleteForChat(chatId: String)

    @Query("DELETE FROM calls")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(calls: List<CallEntity>) {
        clear()
        if (calls.isNotEmpty()) upsertAll(calls)
    }
}
