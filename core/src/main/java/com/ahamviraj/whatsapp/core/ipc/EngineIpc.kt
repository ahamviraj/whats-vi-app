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
    const val MSG_CHAT_DETAIL_REQUEST = 31
    const val MSG_CHAT_ACTION = 32
    const val MSG_CHAT_DETAIL = 33
    const val MSG_CHAT_ACTION_RESULT = 34
    const val MSG_START_CHAT = 35
    const val MSG_START_CHAT_RESULT = 36
    const val MSG_CREATE_GROUP = 37
    const val MSG_CHAT_LIST_REFRESH = 38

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
    const val KEY_CHAT_DETAIL = "chatDetail"
    const val KEY_MEMBER_IDS = "memberIds"
    const val KEY_SUBJECT = "subject"
    const val KEY_DESCRIPTION = "description"
    const val KEY_PHONE = "phone"
    const val KEY_START_MODE = "startMode"
    const val KEY_RESULT_CHAT_ID = "resultChatId"
    const val KEY_RESULT_NAME = "resultName"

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

    const val CHAT_ACTION_DELETE_CHAT = "delete_chat"
    const val CHAT_ACTION_DELETE_CONTACT = "delete_contact"
    const val CHAT_ACTION_EXIT_GROUP = "exit_group"
    const val CHAT_ACTION_DELETE_GROUP = "delete_group"
    const val CHAT_ACTION_EXIT_COMMUNITY = "exit_community"
    const val CHAT_ACTION_DELETE_COMMUNITY = "delete_community"
    const val CHAT_ACTION_CREATE_GROUP = "create_group"
    const val CHAT_ACTION_ADD_MEMBERS = "add_members"
    const val CHAT_ACTION_REMOVE_MEMBER = "remove_member"
    const val CHAT_ACTION_PROMOTE_MEMBER = "promote_member"
    const val CHAT_ACTION_DEMOTE_MEMBER = "demote_member"
    const val CHAT_ACTION_SET_SUBJECT = "set_subject"
    const val CHAT_ACTION_SET_DESCRIPTION = "set_description"
    const val CHAT_ACTION_SET_GROUP_PHOTO = "set_group_photo"
    const val CHAT_ACTION_DELETE_GROUP_PHOTO = "delete_group_photo"

    const val START_MODE_CHAT = "chat"
    const val START_MODE_CALL = "call"

    fun isChatAction(action: String): Boolean = when (action) {
        CHAT_ACTION_DELETE_CHAT,
        CHAT_ACTION_DELETE_CONTACT,
        CHAT_ACTION_EXIT_GROUP,
        CHAT_ACTION_DELETE_GROUP,
        CHAT_ACTION_EXIT_COMMUNITY,
        CHAT_ACTION_DELETE_COMMUNITY,
        CHAT_ACTION_CREATE_GROUP,
        CHAT_ACTION_ADD_MEMBERS,
        CHAT_ACTION_REMOVE_MEMBER,
        CHAT_ACTION_PROMOTE_MEMBER,
        CHAT_ACTION_DEMOTE_MEMBER,
        CHAT_ACTION_SET_SUBJECT,
        CHAT_ACTION_SET_DESCRIPTION,
        CHAT_ACTION_SET_GROUP_PHOTO,
        CHAT_ACTION_DELETE_GROUP_PHOTO -> true
        else -> false
    }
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

/** One member of a group or community returned by the detailed profile view. */
data class ChatDetailParticipant(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val isAdmin: Boolean = false,
    val isSuperAdmin: Boolean = false,
    val isMe: Boolean = false
)

/** One linked subgroup of a community returned by the detailed profile view. */
data class ChatDetailSubgroup(
    val id: String = "",
    val name: String = "",
    val memberCount: Int = 0,
    val avatarUrl: String = ""
)

/**
 * Fresh metadata for a contact, group, community, or channel, read directly
 * from the WhatsApp Web store when the detailed view opens.
 */
data class ChatDetail(
    val chatId: String = "",
    val requestId: String = "",
    val ok: Boolean = false,
    val error: String = "",
    val kind: String = "contact",
    val name: String = "",
    val avatarUrl: String = "",
    val avatarFullUrl: String = "",
    val phone: String = "",
    val username: String = "",
    val about: String = "",
    val isBusiness: Boolean = false,
    val isEnterprise: Boolean = false,
    val isBlocked: Boolean = false,
    val isMyContact: Boolean = false,
    val description: String = "",
    val owner: String = "",
    val createdAt: Long = 0L,
    val memberCount: Int = 0,
    val adminCount: Int = 0,
    val participants: List<ChatDetailParticipant> = emptyList(),
    val isAdmin: Boolean = false,
    val isSuperAdmin: Boolean = false,
    val isMember: Boolean = true,
    val isReadOnly: Boolean = false,
    val isAnnounce: Boolean = false,
    val isRestrict: Boolean = false,
    val ephemeralSeconds: Int = 0,
    val membershipApproval: Boolean = false,
    val parentCommunityId: String = "",
    val parentCommunityName: String = "",
    val isParentGroup: Boolean = false,
    val subgroups: List<ChatDetailSubgroup> = emptyList(),
    val subgroupCount: Int = 0,
    val isTerminated: Boolean = false,
    val isSuspended: Boolean = false,
    val followers: Int = 0,
    val isVerified: Boolean = false
)

/** Outcome of a chat/contact/group/community action, including group management. */
data class ChatActionResult(
    val chatId: String = "",
    val action: String = "",
    val ok: Boolean = false,
    val error: String = "",
    val requestId: String = "",
    val resultChatId: String = "",
    val resultName: String = ""
)

/** Outcome of resolving/creating a direct chat from a phone number or username. */
data class StartChatResult(
    val requestId: String = "",
    val ok: Boolean = false,
    val error: String = "",
    val chatId: String = "",
    val name: String = "",
    val phone: String = "",
    val mode: String = "chat"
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
