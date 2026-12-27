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
    const val PATH_SEARCH = "search"
    const val PATH_STATS = "stats"
    const val PATH_STATUSES = "statuses"
    const val PATH_CALLS = "calls"
    const val PATH_CHAT_LISTS = "chat_lists"

    const val QUERY_LIMIT = "limit"
    const val QUERY_SEARCH = "q"
    const val DEFAULT_MESSAGE_LIMIT = 200
    const val DEFAULT_SEARCH_LIMIT = 50

    private val BASE_URI: Uri = Uri.parse("content://$AUTHORITY")

    fun chatsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_CHATS).build()

    fun messagesUri(chatId: String): Uri =
        BASE_URI.buildUpon().appendPath(PATH_MESSAGES).appendPath(chatId).build()

    fun searchUri(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): Uri =
        BASE_URI.buildUpon()
            .appendPath(PATH_SEARCH)
            .appendQueryParameter(QUERY_SEARCH, query)
            .appendQueryParameter(QUERY_LIMIT, limit.toString())
            .build()

    fun statsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_STATS).build()

    fun statusesUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_STATUSES).build()

    fun callsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_CALLS).build()

    fun chatListsUri(): Uri = BASE_URI.buildUpon().appendPath(PATH_CHAT_LISTS).build()

    const val MIME_CHATS = "vnd.android.cursor.dir/vnd.$AUTHORITY.chats"
    const val MIME_MESSAGES = "vnd.android.cursor.dir/vnd.$AUTHORITY.messages"
    const val MIME_SEARCH = "vnd.android.cursor.dir/vnd.$AUTHORITY.search"
    const val MIME_STATS = "vnd.android.cursor.item/vnd.$AUTHORITY.stats"
    const val MIME_STATUSES = "vnd.android.cursor.dir/vnd.$AUTHORITY.statuses"
    const val MIME_CALLS = "vnd.android.cursor.dir/vnd.$AUTHORITY.calls"
    const val MIME_CHAT_LISTS = "vnd.android.cursor.dir/vnd.$AUTHORITY.chat_lists"
}
