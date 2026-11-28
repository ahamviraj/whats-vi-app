package com.ahamviraj.whatsapp.core.model

/** A single WhatsApp chat/conversation as exposed to the native UI. */
data class Chat(
    val id: String,
    val name: String,
    val isGroup: Boolean,
    val unreadCount: Int = 0,
    val lastMessagePreview: String? = null,
    val lastTimestamp: Long = 0L,
    val muted: Boolean = false,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val avatarUrl: String? = null
)

/** A single message inside a chat. */
data class Message(
    val id: String,
    val chatId: String,
    val fromMe: Boolean,
    val author: String? = null,
    val timestamp: Long = 0L,
    val type: MessageType = MessageType.UNKNOWN,
    val body: String? = null,
    val ack: Int = 0,
    val quotedId: String? = null
)

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    STICKER,
    LOCATION,
    UNKNOWN
}

/** Lifecycle of the background engine. */
enum class ConnectionState {
    STOPPED,
    STARTING,
    LOADING,
    WAITING_FOR_QR,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    FAILED
}

/** Raw QR reference string emitted by WhatsApp Web, to be rendered natively. */
data class QrPayload(
    val ref: String,
    val timestamp: Long = System.currentTimeMillis()
)

/** Snapshot of engine health, surfaced in the diagnostics screen. */
data class EngineStatus(
    val state: ConnectionState = ConnectionState.STOPPED,
    val webViewVersion: String? = null,
    val bridgeVersion: Int = 0,
    val lastEventAt: Long? = null,
    val message: String? = null
)
