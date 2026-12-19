package com.ahamviraj.whatsapp.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusDao {
    @Query("SELECT * FROM statuses ORDER BY CASE WHEN id = '__me__' THEN 0 ELSE 1 END, latestTimestamp DESC")
    fun observeAll(): Flow<List<StatusEntity>>

    @Query("SELECT * FROM statuses ORDER BY CASE WHEN id = '__me__' THEN 0 ELSE 1 END, latestTimestamp DESC")
    suspend fun getAll(): List<StatusEntity>

    @Upsert
    suspend fun upsertAll(statuses: List<StatusEntity>)

    @Query("DELETE FROM statuses")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(statuses: List<StatusEntity>) {
        clear()
        if (statuses.isNotEmpty()) upsertAll(statuses)
    }
}
