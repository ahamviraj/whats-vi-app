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
    const val MSG_CALL_STATE = 15

    const val MSG_CALL_START = 16
    const val MSG_CALL_ACCEPT = 17
    const val MSG_CALL_REJECT = 18
    const val MSG_CALL_END = 19
    const val MSG_CALL_MUTE = 20
    const val MSG_SEND_MEDIA = 21
    const val MSG_MESSAGE_ACTION = 22

    const val MSG_MESSAGE_ACTION_RESULT = 23
    const val MSG_PROFILE_REQUEST = 24
    const val MSG_PROFILE_UPDATE = 25
    const val MSG_PROFILE = 26
    const val MSG_PROFILE_UPDATE_RESULT = 27
    const val MSG_SET_NOTIFICATION_PREFS = 28
    const val MSG_LOGOUT = 29
    const val MSG_LOGOUT_RESULT = 30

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
    const val KEY_FILE_PATH = "filePath"
    const val KEY_FILE_NAME = "fileName"
    const val KEY_CAPTION = "caption"
    const val KEY_MEDIA_VOICE = "mediaVoice"
    const val KEY_MEDIA_DOCUMENT = "mediaDocument"
    const val KEY_ACTION = "action"
    const val KEY_REACTION = "reaction"
    const val KEY_FOR_EVERYONE = "forEveryone"
    const val KEY_TARGET_CHAT_ID = "targetChatId"
    const val KEY_QUOTED_MESSAGE_ID = "quotedMessageId"
    const val KEY_REQUEST_ID = "requestId"

    const val KEY_CALL_PHASE = "callPhase"
    const val KEY_CALL_AVAILABLE = "callAvailable"
    const val KEY_CALL_REASON = "callReason"
    const val KEY_CALL_ID = "callId"
    const val KEY_CALL_PEER_NAME = "callPeerName"
    const val KEY_CALL_VIDEO = "callVideo"
    const val KEY_CALL_OUTGOING = "callOutgoing"
    const val KEY_CALL_MUTED = "callMuted"
    const val KEY_CALL_CONNECTED_AT = "callConnectedAt"
    const val KEY_CALL_ERROR = "callError"
    const val KEY_CALL_MUTE = "callMute"

    const val KEY_PROFILE_FIELD = "profileField"
    const val KEY_PROFILE_NAME = "profileName"
    const val KEY_PROFILE_ABOUT = "profileAbout"
    const val KEY_PROFILE_ABOUT_EMOJI = "profileAboutEmoji"
    const val KEY_PROFILE_ABOUT_DURATION = "profileAboutDuration"
    const val KEY_PROFILE_PHONE = "profilePhone"
    const val KEY_PROFILE_AVATAR_URL = "profileAvatarUrl"
    const val KEY_PROFILE_LOADED = "profileLoaded"
    const val KEY_MESSAGE_NOTIFICATIONS = "messageNotifications"
    const val KEY_CALL_NOTIFICATIONS = "callNotifications"

    const val PROFILE_FIELD_NAME = "name"
    const val PROFILE_FIELD_ABOUT = "about"
    const val PROFILE_FIELD_PHOTO = "photo"
    const val PROFILE_FIELD_DELETE_PHOTO = "delete_photo"
}

/**
 * Outcome of one send attempt. [error] is a short diagnostic, never message text.
 * [requestId] echoes the id supplied when the send was requested.
 */
data class SendResult(
    val chatId: String,
    val ok: Boolean,
    val error: String = "",
    val messageId: String = "",
    val requestId: String = ""
)

/**
 * Outcome of a message action such as reply, forward, reaction, or delete.
 *
 * [action] is one of: reply, forward, react, delete.
 */
data class MessageActionResult(
    val chatId: String,
    val messageId: String = "",
    val action: String = "",
    val ok: Boolean = false,
    val error: String = ""
)

/**
 * Outcome of one media download. [path] points into the shared app cache and is
 * only set when the engine successfully decrypted and stored the media.
 * [requestId] echoes the id supplied when the download was requested.
 */
data class MediaResult(
    val messageId: String,
    val ok: Boolean,
    val path: String = "",
    val mimeType: String = "",
    val error: String = "",
    val requestId: String = ""
)

/**
 * State of the single call currently handled by WhatsApp Web.
 *
 * [phase] is one of: idle, outgoing, incoming, connecting, active, ended, failed.
 * [available] reports whether this WebView build can use WhatsApp Web calling at
 * all, and [reason] explains a negative answer in a short diagnostic string.
 */
data class CallStateInfo(
    val phase: String = "idle",
    val available: Boolean = false,
    val reason: String = "",
    val callId: String = "",
    val chatId: String = "",
    val peerName: String = "",
    val outgoing: Boolean = false,
    val isVideo: Boolean = false,
    val muted: Boolean = false,
    val connectedAt: Long = 0L,
    val error: String = ""
) {
    val isRinging: Boolean get() = phase == "incoming"
    val isInProgress: Boolean
        get() = phase == "outgoing" || phase == "incoming" ||
            phase == "connecting" || phase == "active"
}

/**
 * The signed-in user's own WhatsApp profile as read from the WebView store.
 * [loaded] is false until a snapshot has been received from the engine.
 */
data class UserProfile(
    val loaded: Boolean = false,
    val name: String = "",
    val about: String = "",
    val aboutEmoji: String = "",
    val phone: String = "",
    val avatarUrl: String = "",
    val aboutDurationSeconds: Int = 86400
)

/**
 * Outcome of an edit to the signed-in profile.
 *
 * [field] is one of: name, about, photo, delete_photo.
 */
data class ProfileUpdateResult(
    val field: String = "",
    val ok: Boolean = false,
    val error: String = "",
    val requestId: String = ""
)

/** Outcome of unlinking the current WhatsApp Web session. */
data class LogoutResult(
    val ok: Boolean = false,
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
    val enginePid: Int = 0,
    val call: CallStateInfo = CallStateInfo(),
    val profile: UserProfile = UserProfile(),
    val messageNotifications: Boolean = true,
    val callNotifications: Boolean = true
)
