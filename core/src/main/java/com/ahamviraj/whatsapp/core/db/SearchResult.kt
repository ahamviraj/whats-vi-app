package com.ahamviraj.whatsapp.core.db

enum class SearchResultKind {
    CHAT,
    MESSAGE
}

data class SearchResult(
    val kind: SearchResultKind,
    val chatId: String,
    val chatName: String,
    val isGroup: Boolean,
    val messageId: String?,
    val body: String,
    val timestamp: Long,
    val type: String,
    val fromMe: Boolean
)
