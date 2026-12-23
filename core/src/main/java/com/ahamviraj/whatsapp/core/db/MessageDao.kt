package com.ahamviraj.whatsapp.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun observeForChat(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    suspend fun getForChat(chatId: String): List<MessageEntity>

    @Query(
        "SELECT * FROM (" +
            "SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp DESC LIMIT :limit" +
        ") ORDER BY timestamp ASC"
    )
    suspend fun getRecentForChat(chatId: String, limit: Int): List<MessageEntity>

    @Query(
        "SELECT * FROM messages WHERE instr(lower(body), lower(:query)) > 0 " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun search(query: String, limit: Int): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Upsert
    suspend fun upsert(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun deleteForChat(chatId: String)

    @Query("DELETE FROM messages")
    suspend fun clear()
}
