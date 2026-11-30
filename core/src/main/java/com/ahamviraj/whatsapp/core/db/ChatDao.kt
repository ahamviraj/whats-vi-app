package com.ahamviraj.whatsapp.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY pinned DESC, timestamp DESC")
    fun observeAll(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats ORDER BY pinned DESC, timestamp DESC")
    suspend fun getAll(): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE id = :id LIMIT 1")
    suspend fun get(id: String): ChatEntity?

    @Query(
        "SELECT * FROM chats WHERE instr(lower(name), lower(:query)) > 0 " +
            "ORDER BY pinned DESC, timestamp DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<ChatEntity>

    @Query("SELECT COUNT(*) FROM chats")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(chats: List<ChatEntity>)

    @Upsert
    suspend fun upsert(chat: ChatEntity)

    @Query("DELETE FROM chats")
    suspend fun clear()
}
