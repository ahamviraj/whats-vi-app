package com.ahamviraj.whatsapp.data

import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import com.ahamviraj.whatsapp.core.WaviContract
import com.ahamviraj.whatsapp.core.db.CallEntity
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.SearchResult
import com.ahamviraj.whatsapp.core.db.SearchResultKind
import com.ahamviraj.whatsapp.core.db.StatusEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * UI-process view of the engine's read-only cache.
 *
 * Queries go through [WaviContract]'s ContentProvider and stay fresh via
 * [ContentObserver] notifications emitted by the engine after each write.
 */
class ChatRepository(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    fun observeChats(): Flow<List<ChatEntity>> =
        observe(WaviContract.chatsUri()) { queryChats() }

    fun observeStatuses(): Flow<List<StatusEntity>> =
        observe(WaviContract.statusesUri()) { queryStatuses() }

    fun observeCalls(): Flow<List<CallEntity>> =
        observe(WaviContract.callsUri()) { queryCalls() }

    fun observeChatLists(): Flow<List<ChatListEntity>> =
        observe(WaviContract.chatListsUri()) { queryChatLists() }

    fun observeMessages(
        chatId: String,
        limit: Int = WaviContract.DEFAULT_MESSAGE_LIMIT
    ): Flow<List<MessageEntity>> {
        val queryUri = WaviContract.messagesUri(chatId).buildUpon()
            .appendQueryParameter(WaviContract.QUERY_LIMIT, limit.toString())
            .build()
        return observe(WaviContract.messagesUri(chatId)) { queryMessages(queryUri) }
    }

    suspend fun search(
        query: String,
        limit: Int = WaviContract.DEFAULT_SEARCH_LIMIT
    ): List<SearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val cursor = resolver.query(WaviContract.searchUri(trimmed, limit), null, null, null, null)
            ?: return@withContext emptyList()
        cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toSearchResult())
            }
        }
    }

    private fun <T> observe(uri: Uri, loader: () -> List<T>): Flow<List<T>> = callbackFlow {
        fun emit() {
            try {
                trySend(loader())
            } catch (t: Throwable) {
                close(t)
            }
        }

        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                emit()
            }
        }
        resolver.registerContentObserver(uri, true, observer)
        emit()
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.flowOn(Dispatchers.IO)

    private fun queryChats(): List<ChatEntity> {
        val cursor = resolver.query(WaviContract.chatsUri(), null, null, null, null)
            ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toChat())
            }
        }
    }

    private fun queryStatuses(): List<StatusEntity> {
        val cursor = resolver.query(WaviContract.statusesUri(), null, null, null, null)
            ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toStatus())
            }
        }
    }

    private fun queryCalls(): List<CallEntity> {
        val cursor = resolver.query(WaviContract.callsUri(), null, null, null, null)
            ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toCall())
            }
        }
    }

    private fun queryChatLists(): List<ChatListEntity> {
        val cursor = resolver.query(WaviContract.chatListsUri(), null, null, null, null)
            ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toChatList())
            }
        }
    }

    private fun queryMessages(uri: Uri): List<MessageEntity> {
        val cursor = resolver.query(uri, null, null, null, null) ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(c.toMessage())
            }
        }
    }

    private fun Cursor.toChat(): ChatEntity = ChatEntity(
        id = getString(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        isGroup = getInt(getColumnIndexOrThrow("isGroup")) != 0,
        unreadCount = getInt(getColumnIndexOrThrow("unreadCount")),
        timestamp = getLong(getColumnIndexOrThrow("timestamp")),
        archived = getInt(getColumnIndexOrThrow("archived")) != 0,
        pinned = getInt(getColumnIndexOrThrow("pinned")) != 0,
        lastMessageText = getString(getColumnIndexOrThrow("lastMessageText")),
        lastMessageTimestamp = getLong(getColumnIndexOrThrow("lastMessageTimestamp")),
        lastMessageFromMe = getInt(getColumnIndexOrThrow("lastMessageFromMe")) != 0,
        updatedAt = getLong(getColumnIndexOrThrow("updatedAt")),
        avatarUrl = getString(getColumnIndexOrThrow("avatarUrl")).orEmpty(),
        avatarFullUrl = getString(getColumnIndexOrThrow("avatarFullUrl")).orEmpty(),
        phoneNumber = getString(getColumnIndexOrThrow("phoneNumber")).orEmpty(),
        about = getString(getColumnIndexOrThrow("about")).orEmpty(),
        isChannel = getInt(getColumnIndexOrThrow("isChannel")) != 0,
        isCommunity = getInt(getColumnIndexOrThrow("isCommunity")) != 0,
        labels = getString(getColumnIndexOrThrow("labels")).orEmpty(),
        isFavorite = getInt(getColumnIndexOrThrow("isFavorite")) != 0
    )

    private fun Cursor.toChatList(): ChatListEntity = ChatListEntity(
        id = getString(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")).orEmpty(),
        colorIndex = getInt(getColumnIndexOrThrow("colorIndex")),
        count = getInt(getColumnIndexOrThrow("count")),
        chatCount = getInt(getColumnIndexOrThrow("chatCount")),
        orderIndex = getInt(getColumnIndexOrThrow("orderIndex")),
        isActive = getInt(getColumnIndexOrThrow("isActive")) != 0,
        type = getInt(getColumnIndexOrThrow("type")),
        isImmutable = getInt(getColumnIndexOrThrow("isImmutable")) != 0,
        updatedAt = getLong(getColumnIndexOrThrow("updatedAt"))
    )

    private fun Cursor.toStatus(): StatusEntity = StatusEntity(
        id = getString(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")).orEmpty(),
        phoneNumber = getString(getColumnIndexOrThrow("phoneNumber")).orEmpty(),
        about = getString(getColumnIndexOrThrow("about")).orEmpty(),
        avatarUrl = getString(getColumnIndexOrThrow("avatarUrl")).orEmpty(),
        latestTimestamp = getLong(getColumnIndexOrThrow("latestTimestamp")),
        unviewedCount = getInt(getColumnIndexOrThrow("unviewedCount")),
        itemsJson = getString(getColumnIndexOrThrow("itemsJson")).orEmpty(),
        updatedAt = getLong(getColumnIndexOrThrow("updatedAt"))
    )

    private fun Cursor.toCall(): CallEntity = CallEntity(
        id = getString(getColumnIndexOrThrow("id")),
        chatId = getString(getColumnIndexOrThrow("chatId")),
        chatName = getString(getColumnIndexOrThrow("chatName")).orEmpty(),
        isGroup = getInt(getColumnIndexOrThrow("isGroup")) != 0,
        outgoing = getInt(getColumnIndexOrThrow("outgoing")) != 0,
        isVideo = getInt(getColumnIndexOrThrow("isVideo")) != 0,
        outcome = getString(getColumnIndexOrThrow("outcome")).orEmpty(),
        durationSeconds = getInt(getColumnIndexOrThrow("durationSeconds")),
        timestamp = getLong(getColumnIndexOrThrow("timestamp")),
        updatedAt = getLong(getColumnIndexOrThrow("updatedAt"))
    )

    private fun Cursor.toMessage(): MessageEntity = MessageEntity(
        id = getString(getColumnIndexOrThrow("id")),
        chatId = getString(getColumnIndexOrThrow("chatId")),
        fromMe = getInt(getColumnIndexOrThrow("fromMe")) != 0,
        timestamp = getLong(getColumnIndexOrThrow("timestamp")),
        type = getString(getColumnIndexOrThrow("type")),
        body = getString(getColumnIndexOrThrow("body")),
        senderId = getString(getColumnIndexOrThrow("senderId")),
        isForwarded = getInt(getColumnIndexOrThrow("isForwarded")) != 0,
        ack = getInt(getColumnIndexOrThrow("ack")),
        updatedAt = getLong(getColumnIndexOrThrow("updatedAt")),
        caption = getString(getColumnIndexOrThrow("caption")),
        thumbnail = getString(getColumnIndexOrThrow("thumbnail")),
        mimeType = getString(getColumnIndexOrThrow("mimeType")),
        mediaWidth = getInt(getColumnIndexOrThrow("mediaWidth")),
        mediaHeight = getInt(getColumnIndexOrThrow("mediaHeight")),
        mediaDuration = getInt(getColumnIndexOrThrow("mediaDuration")),
        fileName = getString(getColumnIndexOrThrow("fileName")),
        mediaSize = getLong(getColumnIndexOrThrow("mediaSize")),
        reactions = getString(getColumnIndexOrThrow("reactions")).orEmpty()
    )

    private fun Cursor.toSearchResult(): SearchResult = SearchResult(
        kind = if (getString(getColumnIndexOrThrow("kind")) == "chat") {
            SearchResultKind.CHAT
        } else {
            SearchResultKind.MESSAGE
        },
        chatId = getString(getColumnIndexOrThrow("chatId")),
        chatName = getString(getColumnIndexOrThrow("chatName")).orEmpty(),
        isGroup = getInt(getColumnIndexOrThrow("isGroup")) != 0,
        messageId = getString(getColumnIndexOrThrow("messageId")),
        body = getString(getColumnIndexOrThrow("body")).orEmpty(),
        timestamp = getLong(getColumnIndexOrThrow("timestamp")),
        type = getString(getColumnIndexOrThrow("type")).orEmpty(),
        fromMe = getInt(getColumnIndexOrThrow("fromMe")) != 0
    )
}
