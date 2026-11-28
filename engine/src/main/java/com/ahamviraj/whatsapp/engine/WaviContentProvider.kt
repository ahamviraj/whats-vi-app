package com.ahamviraj.whatsapp.engine

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.ahamviraj.whatsapp.core.WaviContract
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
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
        addURI(WaviContract.AUTHORITY, WaviContract.PATH_STATS, MATCH_STATS)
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
        MATCH_STATS -> statsCursor(
            chats = runBlocking { db.chatDao().count() },
            messages = runBlocking { db.messageDao().count() }
        )
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        MATCH_CHATS -> WaviContract.MIME_CHATS
        MATCH_MESSAGES -> WaviContract.MIME_MESSAGES
        MATCH_STATS -> WaviContract.MIME_STATS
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
                        chat.updatedAt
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
                        message.updatedAt
                    )
                )
            }
        }

    private fun statsCursor(chats: Int, messages: Int): Cursor =
        MatrixCursor(STATS_COLUMNS, 1).apply {
            addRow(arrayOf<Any?>(chats, messages))
        }

    companion object {
        private const val MATCH_CHATS = 1
        private const val MATCH_MESSAGES = 2
        private const val MATCH_STATS = 3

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
            "updatedAt"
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
            "updatedAt"
        )

        private val STATS_COLUMNS = arrayOf("chatCount", "messageCount")

        fun notifyChats(context: Context) {
            context.contentResolver.notifyChange(WaviContract.chatsUri(), null)
        }

        fun notifyMessages(context: Context, chatId: String) {
            context.contentResolver.notifyChange(WaviContract.messagesUri(chatId), null)
        }
    }
}
