package com.ahamviraj.whatsapp.engine

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.ahamviraj.whatsapp.core.WaviContract
import com.ahamviraj.whatsapp.core.db.CallEntity
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.SearchResult
import com.ahamviraj.whatsapp.core.db.SearchResultKind
import com.ahamviraj.whatsapp.core.db.StatusEntity
import com.ahamviraj.whatsapp.core.db.WaviDatabase
import kotlinx.coroutines.runBlocking

/**
 * Read-only bridge from the UI process to the Room cache owned by `:engine`.
 *
 * Room invalidation does not cross processes, so every write in [EngineService]
 * calls [notifyChats] / [notifyMessages] and the UI observes these URIs with a
 * [android.database.ContentObserver].
 */
class WaviContentProvider : ContentProvider() {

    private val db by lazy { WaviDatabase.get(requireNotNull(context)) }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_CHATS, MATCH_CHATS)
        addURI(WaviContract.AUTHORITY, "${WaviContract.PATH_MESSAGES}/*", MATCH_MESSAGES)
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_SEARCH, MATCH_SEARCH)
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_STATS, MATCH_STATS)
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_STATUSES, MATCH_STATUSES)
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_CALLS, MATCH_CALLS)
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_CHAT_LISTS, MATCH_CHAT_LISTS)
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = when (matcher.match(uri)) {
        MATCH_CHATS -> chatsCursor(runBlocking { db.chatDao().getAll() })
        MATCH_MESSAGES -> {
            val chatId = uri.pathSegments.getOrNull(1)
                ?: throw IllegalArgumentException("Missing chat id: $uri")
            val limit = uri.getQueryParameter(WaviContract.QUERY_LIMIT)
                ?.toIntOrNull()
                ?.coerceIn(1, 500)
                ?: WaviContract.DEFAULT_MESSAGE_LIMIT
            messagesCursor(runBlocking { db.messageDao().getRecentForChat(chatId, limit) })
        }
        MATCH_SEARCH -> {
            val query = uri.getQueryParameter(WaviContract.QUERY_SEARCH)
                ?.trim()
                .orEmpty()
            val limit = uri.getQueryParameter(WaviContract.QUERY_LIMIT)
                ?.toIntOrNull()
                ?.coerceIn(1, 200)
                ?: WaviContract.DEFAULT_SEARCH_LIMIT
            searchCursor(runBlocking { searchResults(query, limit) })
        }
        MATCH_STATS -> statsCursor(
            chats = runBlocking { db.chatDao().count() },
            messages = runBlocking { db.messageDao().count() }
        )
        MATCH_STATUSES -> statusesCursor(runBlocking { db.statusDao().getAll() })
        MATCH_CALLS -> callsCursor(runBlocking { db.callDao().getAll() })
        MATCH_CHAT_LISTS -> chatListsCursor(runBlocking { db.chatListDao().getAll() })
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        MATCH_CHATS -> WaviContract.MIME_CHATS
        MATCH_MESSAGES -> WaviContract.MIME_MESSAGES
        MATCH_SEARCH -> WaviContract.MIME_SEARCH
        MATCH_STATS -> WaviContract.MIME_STATS
        MATCH_STATUSES -> WaviContract.MIME_STATUSES
        MATCH_CALLS -> WaviContract.MIME_CALLS
        MATCH_CHAT_LISTS -> WaviContract.MIME_CHAT_LISTS
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    private fun chatsCursor(chats: List<ChatEntity>): Cursor =
        MatrixCursor(CHAT_COLUMNS, chats.size).apply {
            chats.forEach { chat ->
                addRow(
                    arrayOf<Any?>(
                        chat.id,
                        chat.name,
                        if (chat.isGroup) 1 else 0,
                        chat.unreadCount,
                        chat.timestamp,
                        if (chat.archived) 1 else 0,
                        if (chat.pinned) 1 else 0,
                        chat.lastMessageText,
                        chat.lastMessageTimestamp,
                        if (chat.lastMessageFromMe) 1 else 0,
                        chat.updatedAt,
                        chat.avatarUrl,
                        chat.avatarFullUrl,
                        chat.phoneNumber,
                        chat.about,
                        if (chat.isChannel) 1 else 0,
                        if (chat.isCommunity) 1 else 0,
                        chat.labels,
                        if (chat.isFavorite) 1 else 0
                    )
                )
            }
        }

    private fun messagesCursor(messages: List<MessageEntity>): Cursor =
        MatrixCursor(MESSAGE_COLUMNS, messages.size).apply {
            messages.forEach { message ->
                addRow(
                    arrayOf<Any?>(
                        message.id,
                        message.chatId,
                        if (message.fromMe) 1 else 0,
                        message.timestamp,
                        message.type,
                        message.body,
                        message.senderId,
                        if (message.isForwarded) 1 else 0,
                        message.ack,
                        message.updatedAt,
                        message.caption,
                        message.thumbnail,
                        message.mimeType,
                        message.mediaWidth,
                        message.mediaHeight,
                        message.mediaDuration,
                        message.fileName,
                        message.mediaSize,
                        message.reactions
                    )
                )
            }
        }

    private suspend fun searchResults(query: String, limit: Int): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val chatMatches = db.chatDao().search(query, limit)
        val messageMatches = db.messageDao().search(query, limit)
        val chats = db.chatDao().getAll().associateBy { it.id }
        return buildList {
            chatMatches.forEach { chat ->
                add(
                    SearchResult(
                        kind = SearchResultKind.CHAT,
                        chatId = chat.id,
                        chatName = chat.name.ifBlank { chat.id },
                        isGroup = chat.isGroup,
                        messageId = null,
                        body = chat.lastMessageText,
                        timestamp = chat.timestamp,
                        type = "chat",
                        fromMe = chat.lastMessageFromMe
                    )
                )
            }
            messageMatches.forEach { message ->
                val chat = chats[message.chatId]
                add(
                    SearchResult(
                        kind = SearchResultKind.MESSAGE,
                        chatId = message.chatId,
                        chatName = chat?.name?.takeIf { it.isNotBlank() }
                            ?: message.chatId,
                        isGroup = chat?.isGroup ?: false,
                        messageId = message.id,
                        body = message.body,
                        timestamp = message.timestamp,
                        type = message.type,
                        fromMe = message.fromMe
                    )
                )
            }
        }
    }

    private fun searchCursor(results: List<SearchResult>): Cursor =
        MatrixCursor(SEARCH_COLUMNS, results.size).apply {
            results.forEach { result ->
                addRow(
                    arrayOf<Any?>(
                        result.kind.name.lowercase(),
                        result.chatId,
                        result.chatName,
                        if (result.isGroup) 1 else 0,
                        result.messageId,
                        result.body,
                        result.timestamp,
                        result.type,
                        if (result.fromMe) 1 else 0
                    )
                )
            }
        }

    private fun statsCursor(chats: Int, messages: Int): Cursor =
        MatrixCursor(STATS_COLUMNS, 1).apply {
            addRow(arrayOf<Any?>(chats, messages))
        }

    private fun statusesCursor(statuses: List<StatusEntity>): Cursor =
        MatrixCursor(STATUS_COLUMNS, statuses.size).apply {
            statuses.forEach { status ->
                addRow(
                    arrayOf<Any?>(
                        status.id,
                        status.name,
                        status.phoneNumber,
                        status.about,
                        status.avatarUrl,
                        status.latestTimestamp,
                        status.unviewedCount,
                        status.itemsJson,
                        status.updatedAt
                    )
                )
            }
        }

    private fun callsCursor(calls: List<CallEntity>): Cursor =
        MatrixCursor(CALL_COLUMNS, calls.size).apply {
            calls.forEach { call ->
                addRow(
                    arrayOf<Any?>(
                        call.id,
                        call.chatId,
                        call.chatName,
                        if (call.isGroup) 1 else 0,
                        if (call.outgoing) 1 else 0,
                        if (call.isVideo) 1 else 0,
                        call.outcome,
                        call.durationSeconds,
                        call.timestamp,
                        call.updatedAt
                    )
                )
            }
        }

    private fun chatListsCursor(lists: List<ChatListEntity>): Cursor =
        MatrixCursor(CHAT_LIST_COLUMNS, lists.size).apply {
            lists.forEach { list ->
                addRow(
                    arrayOf<Any?>(
                        list.id,
                        list.name,
                        list.colorIndex,
                        list.count,
                        list.chatCount,
                        list.orderIndex,
                        if (list.isActive) 1 else 0,
                        list.type,
                        if (list.isImmutable) 1 else 0,
                        list.updatedAt
                    )
                )
            }
        }

    companion object {
        private const val MATCH_CHATS = 1
        private const val MATCH_MESSAGES = 2
        private const val MATCH_SEARCH = 3
        private const val MATCH_STATS = 4
        private const val MATCH_STATUSES = 5
        private const val MATCH_CALLS = 6
        private const val MATCH_CHAT_LISTS = 7

        private val CHAT_COLUMNS = arrayOf(
            "id",
            "name",
            "isGroup",
            "unreadCount",
            "timestamp",
            "archived",
            "pinned",
            "lastMessageText",
            "lastMessageTimestamp",
            "lastMessageFromMe",
            "updatedAt",
            "avatarUrl",
            "avatarFullUrl",
            "phoneNumber",
            "about",
            "isChannel",
            "isCommunity",
            "labels",
            "isFavorite"
        )

        private val MESSAGE_COLUMNS = arrayOf(
            "id",
            "chatId",
            "fromMe",
            "timestamp",
            "type",
            "body",
            "senderId",
            "isForwarded",
            "ack",
            "updatedAt",
            "caption",
            "thumbnail",
            "mimeType",
            "mediaWidth",
            "mediaHeight",
            "mediaDuration",
            "fileName",
            "mediaSize",
            "reactions"
        )

        private val SEARCH_COLUMNS = arrayOf(
            "kind",
            "chatId",
            "chatName",
            "isGroup",
            "messageId",
            "body",
            "timestamp",
            "type",
            "fromMe"
        )

        private val STATS_COLUMNS = arrayOf("chatCount", "messageCount")

        private val STATUS_COLUMNS = arrayOf(
            "id",
            "name",
            "phoneNumber",
            "about",
            "avatarUrl",
            "latestTimestamp",
            "unviewedCount",
            "itemsJson",
            "updatedAt"
        )

        private val CALL_COLUMNS = arrayOf(
            "id",
            "chatId",
            "chatName",
            "isGroup",
            "outgoing",
            "isVideo",
            "outcome",
            "durationSeconds",
            "timestamp",
            "updatedAt"
        )

        private val CHAT_LIST_COLUMNS = arrayOf(
            "id",
            "name",
            "colorIndex",
            "count",
            "chatCount",
            "orderIndex",
            "isActive",
            "type",
            "isImmutable",
            "updatedAt"
        )

        fun notifyChats(context: Context) {
            context.contentResolver.notifyChange(WaviContract.chatsUri(), null)
        }

        fun notifyMessages(context: Context, chatId: String) {
            context.contentResolver.notifyChange(WaviContract.messagesUri(chatId), null)
        }

        fun notifyStatuses(context: Context) {
            context.contentResolver.notifyChange(WaviContract.statusesUri(), null)
        }

        fun notifyCalls(context: Context) {
            context.contentResolver.notifyChange(WaviContract.callsUri(), null)
        }

        fun notifyChatLists(context: Context) {
            context.contentResolver.notifyChange(WaviContract.chatListsUri(), null)
        }
    }
}
