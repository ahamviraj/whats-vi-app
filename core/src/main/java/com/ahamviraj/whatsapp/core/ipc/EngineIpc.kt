package com.ahamviraj.whatsapp.core.ipc

/**
 * Message contract between the `:app` UI process and the `:engine` service.
 *
 * Both sides share this module, so the wire format stays in one place.
 */
object EngineIpc {
    const val MSG_START = 1
    const val MSG_STOP = 2
    const val MSG_SUBSCRIBE = 3
    const val MSG_UNSUBSCRIBE = 4
    const val MSG_SYNC_NOW = 5
    const val MSG_SYNC_CHAT = 6
    const val MSG_SEND_TEXT = 7
    const val MSG_SET_UI_STATE = 8
    const val MSG_DOWNLOAD_MEDIA = 9

    const val MSG_STATE = 10
    const val MSG_QR = 11
    const val MSG_STATS = 12
    const val MSG_SEND_RESULT = 13
    const val MSG_MEDIA_RESULT = 14

    const val KEY_STATE = "state"
    const val KEY_QR = "qr"
    const val KEY_CHAT_ID = "chatId"
    const val KEY_ACTIVE_CHAT_ID = "activeChatId"
    const val KEY_TEXT = "text"
    const val KEY_OK = "ok"
    const val KEY_ERROR = "error"
    const val KEY_MESSAGE_ID = "messageId"
    const val KEY_STORE_READY = "storeReady"
    const val KEY_CHAT_COUNT = "chatCount"
    const val KEY_MESSAGE_COUNT = "messageCount"
    const val KEY_APP_VISIBLE = "appVisible"
    const val KEY_LAST_EVENT = "lastEvent"
    const val KEY_LAST_EVENT_AT = "lastEventAt"
    const val KEY_LAST_ERROR = "lastError"
    const val KEY_ENGINE_PID = "enginePid"
    const val KEY_MEDIA_PATH = "mediaPath"
    const val KEY_MIME_TYPE = "mimeType"
}

/**
 * Outcome of one send attempt. [error] is a short diagnostic, never message text.
 */
data class SendResult(
    val chatId: String,
    val ok: Boolean,
    val error: String = "",
    val messageId: String = ""
)

/**
 * Outcome of one media download. [path] points into the shared app cache and is
 * only set when the engine successfully decrypted and stored the media.
 */
data class MediaResult(
    val messageId: String,
    val ok: Boolean,
    val path: String = "",
    val mimeType: String = "",
    val error: String = ""
)

/**
 * Snapshot of what the engine is doing, as observed by the UI.
 *
 * [qr] is the raw `data-ref` string from WhatsApp Web. It is sensitive (it links a
 * device) and must never be logged; only its length is safe to log.
 */
data class EngineUiState(
    val state: String = "stopped",
    val qr: String? = null,
    val storeReady: Boolean = false,
    val chatCount: Int = 0,
    val messageCount: Int = 0,
    val appVisible: Boolean = false,
    val activeChatId: String? = null,
    val lastEvent: String = "",
    val lastEventAt: Long = 0L,
    val lastError: String = "",
    val enginePid: Int = 0
)
