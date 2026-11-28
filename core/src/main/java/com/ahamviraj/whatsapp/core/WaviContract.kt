package com.ahamviraj.whatsapp.core

import android.net.Uri

/**
 * Read-only content contract for the engine-owned cache.
 *
 * The `:engine` process owns the Room database; the UI process reads it through a
 * [android.content.ContentProvider] because Room does not support cross-process
 * invalidation.
 */
object WaviContract {
    const val AUTHORITY = "com.ahamviraj.whatsapp.provider"

    const val PATH_CHATS = "chats"
    const val PATH_MESSAGES = "messages"
    const val PATH_STATS = "stats"

    const val QUERY_LIMIT = "limit"
    const val DEFAULT_MESSAGE_LIMIT = 200

    private val BASE_URI: Uri = Uri.parse("content://$AUTHORITY")

    fun chatsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_CHATS).build()

    fun messagesUri(chatId: String): Uri =
        BASE_URI.buildUpon().appendPath(PATH_MESSAGES).appendPath(chatId).build()

    fun statsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_STATS).build()

    const val MIME_CHATS = "vnd.android.cursor.dir/vnd.$AUTHORITY.chats"
    const val MIME_MESSAGES = "vnd.android.cursor.dir/vnd.$AUTHORITY.messages"
    const val MIME_STATS = "vnd.android.cursor.item/vnd.$AUTHORITY.stats"
}
