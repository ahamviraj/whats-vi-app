package com.ahamviraj.whatsapp.client

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import androidx.core.content.ContextCompat
import com.ahamviraj.whatsapp.core.ipc.CallStateInfo
import com.ahamviraj.whatsapp.core.ipc.ChatActionResult
import com.ahamviraj.whatsapp.core.ipc.ChatDetail
import com.ahamviraj.whatsapp.core.ipc.ChatDetailCodec
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.core.ipc.LogoutResult
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.MessageActionResult
import com.ahamviraj.whatsapp.core.ipc.ProfileUpdateResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.core.ipc.StartChatResult
import com.ahamviraj.whatsapp.core.ipc.UserProfile
import com.ahamviraj.whatsapp.engine.EngineService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * UI-process handle to the `:engine` service.
 *
 * The UI only ever needs commands in and a tiny state/QR stream out, so a
 * [Messenger] pair is enough and avoids AIDL code generation.
 */
class EngineClient(context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(EngineUiState())
    val state: StateFlow<EngineUiState> = _state.asStateFlow()

    private val _sendResults = MutableSharedFlow<SendResult>(extraBufferCapacity = 8)
    val sendResults: SharedFlow<SendResult> = _sendResults.asSharedFlow()

    private val _mediaResults = MutableSharedFlow<MediaResult>(extraBufferCapacity = 8)
    val mediaResults: SharedFlow<MediaResult> = _mediaResults.asSharedFlow()

    private val _messageActionResults =
        MutableSharedFlow<MessageActionResult>(extraBufferCapacity = 8)
    val messageActionResults: SharedFlow<MessageActionResult> =
        _messageActionResults.asSharedFlow()

    private val _profileUpdateResults =
        MutableSharedFlow<ProfileUpdateResult>(extraBufferCapacity = 8)
    val profileUpdateResults: SharedFlow<ProfileUpdateResult> =
        _profileUpdateResults.asSharedFlow()

    private val _logoutResults = MutableSharedFlow<LogoutResult>(extraBufferCapacity = 4)
    val logoutResults: SharedFlow<LogoutResult> = _logoutResults.asSharedFlow()

    private val _chatDetails = MutableSharedFlow<ChatDetail>(extraBufferCapacity = 16)
    val chatDetails: SharedFlow<ChatDetail> = _chatDetails.asSharedFlow()

    private val _chatActionResults =
        MutableSharedFlow<ChatActionResult>(extraBufferCapacity = 8)
    val chatActionResults: SharedFlow<ChatActionResult> =
        _chatActionResults.asSharedFlow()

    private val _startChatResults =
        MutableSharedFlow<StartChatResult>(extraBufferCapacity = 8)
    val startChatResults: SharedFlow<StartChatResult> =
        _startChatResults.asSharedFlow()

    private var serviceMessenger: Messenger? = null
    private var bound = false
    private var wantBound = false
    private var appVisible = false
    private var activeChatId: String? = null

    private val incomingHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                EngineIpc.MSG_STATE -> {
                    val newState = msg.data.getString(EngineIpc.KEY_STATE) ?: return
                    _state.update { it.copy(state = newState) }
                }
                EngineIpc.MSG_QR -> {
                    val qr = msg.data.getString(EngineIpc.KEY_QR)
                    _state.update { it.copy(qr = qr) }
                }
                EngineIpc.MSG_STATS -> {
                    val data = msg.data
                    _state.update {
                        it.copy(
                            storeReady = data.getBoolean(
                                EngineIpc.KEY_STORE_READY,
                                it.storeReady
                            ),
                            chatCount = data.getInt(EngineIpc.KEY_CHAT_COUNT, it.chatCount),
                            messageCount = data.getInt(
                                EngineIpc.KEY_MESSAGE_COUNT,
                                it.messageCount
                            ),
                            appVisible = data.getBoolean(
                                EngineIpc.KEY_APP_VISIBLE,
                                it.appVisible
                            ),
                            activeChatId = data.getString(EngineIpc.KEY_ACTIVE_CHAT_ID)
                                ?.takeIf { id -> id.isNotBlank() },
                            lastEvent = data.getString(
                                EngineIpc.KEY_LAST_EVENT,
                                it.lastEvent
                            ).orEmpty(),
                            lastEventAt = data.getLong(
                                EngineIpc.KEY_LAST_EVENT_AT,
                                it.lastEventAt
                            ),
                            lastError = data.getString(
                                EngineIpc.KEY_LAST_ERROR,
                                it.lastError
                            ).orEmpty(),
                            enginePid = data.getInt(
                                EngineIpc.KEY_ENGINE_PID,
                                it.enginePid
                            ),
                            messageNotifications = data.getBoolean(
                                EngineIpc.KEY_MESSAGE_NOTIFICATIONS,
                                it.messageNotifications
                            ),
                            callNotifications = data.getBoolean(
                                EngineIpc.KEY_CALL_NOTIFICATIONS,
                                it.callNotifications
                            )
                        )
                    }
                }
                EngineIpc.MSG_SEND_RESULT -> {
                    val data = msg.data
                    _sendResults.tryEmit(
                        SendResult(
                            chatId = data.getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty(),
                            messageId = data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty(),
                            requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_MEDIA_RESULT -> {
                    val data = msg.data
                    _mediaResults.tryEmit(
                        MediaResult(
                            messageId = data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            path = data.getString(EngineIpc.KEY_MEDIA_PATH).orEmpty(),
                            mimeType = data.getString(EngineIpc.KEY_MIME_TYPE).orEmpty(),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty(),
                            requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_MESSAGE_ACTION_RESULT -> {
                    val data = msg.data
                    _messageActionResults.tryEmit(
                        MessageActionResult(
                            chatId = data.getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
                            messageId = data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty(),
                            action = data.getString(EngineIpc.KEY_ACTION).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_CALL_STATE -> {
                    val call = msg.data.toCallState()
                    _state.update { it.copy(call = call) }
                }
                EngineIpc.MSG_PROFILE -> {
                    val profile = msg.data.toUserProfile()
                    _state.update { it.copy(profile = profile) }
                }
                EngineIpc.MSG_PROFILE_UPDATE_RESULT -> {
                    val data = msg.data
                    _profileUpdateResults.tryEmit(
                        ProfileUpdateResult(
                            field = data.getString(EngineIpc.KEY_PROFILE_FIELD).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty(),
                            requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_LOGOUT_RESULT -> {
                    val data = msg.data
                    _logoutResults.tryEmit(
                        LogoutResult(
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_CHAT_DETAIL -> {
                    val data = msg.data
                    val raw = data.getString(EngineIpc.KEY_CHAT_DETAIL).orEmpty()
                    val parsed = ChatDetailCodec.fromJson(raw)
                    val detail = parsed ?: ChatDetail(
                        chatId = data.getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
                        requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty(),
                        ok = data.getBoolean(EngineIpc.KEY_OK),
                        error = data.getString(EngineIpc.KEY_ERROR).orEmpty()
                    )
                    _chatDetails.tryEmit(detail)
                }
                EngineIpc.MSG_CHAT_ACTION_RESULT -> {
                    val data = msg.data
                    _chatActionResults.tryEmit(
                        ChatActionResult(
                            chatId = data.getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
                            action = data.getString(EngineIpc.KEY_ACTION).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty(),
                            requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty(),
                            resultChatId = data.getString(EngineIpc.KEY_RESULT_CHAT_ID).orEmpty(),
                            resultName = data.getString(EngineIpc.KEY_RESULT_NAME).orEmpty()
                        )
                    )
                }
                EngineIpc.MSG_START_CHAT_RESULT -> {
                    val data = msg.data
                    _startChatResults.tryEmit(
                        StartChatResult(
                            requestId = data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty(),
                            ok = data.getBoolean(EngineIpc.KEY_OK),
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty(),
                            chatId = data.getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
                            name = data.getString(EngineIpc.KEY_RESULT_NAME).orEmpty(),
                            phone = data.getString(EngineIpc.KEY_PHONE).orEmpty(),
                            mode = data.getString(EngineIpc.KEY_START_MODE).orEmpty().ifBlank {
                                EngineIpc.START_MODE_CHAT
                            }
                        )
                    )
                }
                else -> super.handleMessage(msg)
            }
        }
    }

    private val replyMessenger = Messenger(incomingHandler)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null) return
            if (!wantBound) {
                try {
                    appContext.unbindService(this)
                } catch (_: IllegalArgumentException) {
                }
                return
            }
            serviceMessenger = Messenger(service)
            bound = true
            Log.i(TAG, "Connected to engine")
            subscribe()
            sendUiState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "Engine service disconnected")
            serviceMessenger = null
            bound = false
            _state.update { EngineUiState() }
        }

        override fun onBindingDied(name: ComponentName?) {
            Log.w(TAG, "Engine binding died")
            serviceMessenger = null
            bound = false
            _state.update { EngineUiState() }
        }
    }

    fun bind() {
        wantBound = true
        if (bound) return
        val intent = Intent(appContext, EngineService::class.java)
        bound = appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        Log.i(TAG, "bind requested (bound=$bound)")
    }

    fun unbind() {
        wantBound = false
        if (!bound) return
        unsubscribe()
        try {
            appContext.unbindService(connection)
        } catch (_: IllegalArgumentException) {
        }
        bound = false
        serviceMessenger = null
    }

    fun start() {
        ContextCompat.startForegroundService(
            appContext,
            Intent(appContext, EngineService::class.java)
        )
        sendCommand(EngineIpc.MSG_START)
    }

    fun stop() {
        sendCommand(EngineIpc.MSG_STOP)
        appContext.stopService(Intent(appContext, EngineService::class.java))
    }

    fun setAppVisible(visible: Boolean) {
        appVisible = visible
        if (!visible) activeChatId = null
        sendUiState()
    }

    fun setActiveChat(chatId: String?) {
        activeChatId = chatId?.takeIf { it.isNotBlank() }
        if (appVisible) sendUiState()
    }

    fun syncNow() {
        sendCommand(EngineIpc.MSG_SYNC_NOW)
    }

    fun syncChat(chatId: String) {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, EngineIpc.MSG_SYNC_CHAT)
        msg.data = Bundle().apply { putString(EngineIpc.KEY_CHAT_ID, chatId) }
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "Chat sync failed", e)
        }
    }

    fun downloadMedia(chatId: String, messageId: String): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_DOWNLOAD_MEDIA)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_MESSAGE_ID, messageId)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Media download failed", e)
            null
        }
    }

    fun sendMedia(
        chatId: String,
        filePath: String,
        mimeType: String,
        fileName: String,
        caption: String = "",
        asVoiceNote: Boolean = false,
        asDocument: Boolean = false
    ): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_SEND_MEDIA)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_FILE_PATH, filePath)
            putString(EngineIpc.KEY_MIME_TYPE, mimeType)
            putString(EngineIpc.KEY_FILE_NAME, fileName)
            putString(EngineIpc.KEY_CAPTION, caption)
            putBoolean(EngineIpc.KEY_MEDIA_VOICE, asVoiceNote)
            putBoolean(EngineIpc.KEY_MEDIA_DOCUMENT, asDocument)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Media send failed", e)
            null
        }
    }

    fun sendText(
        chatId: String,
        text: String,
        quotedMessageId: String? = null
    ): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_SEND_TEXT)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_TEXT, text)
            putString(EngineIpc.KEY_QUOTED_MESSAGE_ID, quotedMessageId)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Send failed", e)
            null
        }
    }

    fun forwardMessage(chatId: String, messageId: String, targetChatId: String): Boolean =
        sendMessageAction("forward") {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_MESSAGE_ID, messageId)
            putString(EngineIpc.KEY_TARGET_CHAT_ID, targetChatId)
        }

    fun reactToMessage(chatId: String, messageId: String, reaction: String): Boolean =
        sendMessageAction("react") {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_MESSAGE_ID, messageId)
            putString(EngineIpc.KEY_REACTION, reaction)
        }

    fun deleteMessage(chatId: String, messageId: String, forEveryone: Boolean): Boolean =
        sendMessageAction("delete") {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_MESSAGE_ID, messageId)
            putBoolean(EngineIpc.KEY_FOR_EVERYONE, forEveryone)
        }

    private fun sendMessageAction(action: String, fill: Bundle.() -> Unit): Boolean {
        val messenger = serviceMessenger ?: return false
        val msg = Message.obtain(null, EngineIpc.MSG_MESSAGE_ACTION)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_ACTION, action)
            fill()
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Message action $action failed", e)
            false
        }
    }

    fun startCall(chatId: String, video: Boolean = false): Boolean {
        if (chatId.isBlank()) return false
        return sendCallCommand(EngineIpc.MSG_CALL_START) {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putBoolean(EngineIpc.KEY_CALL_VIDEO, video)
        }
    }

    fun acceptCall(callId: String? = null): Boolean =
        sendCallCommand(EngineIpc.MSG_CALL_ACCEPT) {
            putString(EngineIpc.KEY_CALL_ID, callId.orEmpty())
        }

    fun rejectCall(callId: String? = null): Boolean =
        sendCallCommand(EngineIpc.MSG_CALL_REJECT) {
            putString(EngineIpc.KEY_CALL_ID, callId.orEmpty())
        }

    fun endCall(callId: String? = null): Boolean =
        sendCallCommand(EngineIpc.MSG_CALL_END) {
            putString(EngineIpc.KEY_CALL_ID, callId.orEmpty())
        }

    fun setCallMuted(muted: Boolean): Boolean =
        sendCallCommand(EngineIpc.MSG_CALL_MUTE) {
            putBoolean(EngineIpc.KEY_CALL_MUTE, muted)
        }

    fun requestProfile() {
        sendCommand(EngineIpc.MSG_PROFILE_REQUEST)
    }

    fun updateProfileName(name: String): Boolean =
        sendProfileUpdate(EngineIpc.PROFILE_FIELD_NAME) {
            putString(EngineIpc.KEY_PROFILE_NAME, name)
        }

    fun updateProfileAbout(about: String, emoji: String = ""): Boolean =
        sendProfileUpdate(EngineIpc.PROFILE_FIELD_ABOUT) {
            putString(EngineIpc.KEY_PROFILE_ABOUT, about)
            putString(EngineIpc.KEY_PROFILE_ABOUT_EMOJI, emoji)
        }

    fun updateProfilePhoto(filePath: String): Boolean =
        sendProfileUpdate(EngineIpc.PROFILE_FIELD_PHOTO) {
            putString(EngineIpc.KEY_FILE_PATH, filePath)
        }

    fun deleteProfilePhoto(): Boolean =
        sendProfileUpdate(EngineIpc.PROFILE_FIELD_DELETE_PHOTO) {}

    private fun sendProfileUpdate(field: String, fill: Bundle.() -> Unit): Boolean {
        val messenger = serviceMessenger ?: return false
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_PROFILE_UPDATE)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_PROFILE_FIELD, field)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
            fill()
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Profile update $field failed", e)
            false
        }
    }

    fun setNotificationPrefs(messageNotifications: Boolean, callNotifications: Boolean) {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, EngineIpc.MSG_SET_NOTIFICATION_PREFS)
        msg.data = Bundle().apply {
            putBoolean(EngineIpc.KEY_MESSAGE_NOTIFICATIONS, messageNotifications)
            putBoolean(EngineIpc.KEY_CALL_NOTIFICATIONS, callNotifications)
        }
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "Notification prefs update failed", e)
        }
    }

    fun logout(): Boolean {
        val messenger = serviceMessenger ?: return false
        val msg = Message.obtain(null, EngineIpc.MSG_LOGOUT)
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Logout failed", e)
            false
        }
    }

    fun requestChatDetail(chatId: String): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_CHAT_DETAIL_REQUEST)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Chat detail request failed", e)
            null
        }
    }

    fun requestChatLists() {
        sendCommand(EngineIpc.MSG_CHAT_LIST_REFRESH)
    }

    fun chatAction(
        chatId: String,
        action: String,
        memberIds: String = "",
        subject: String = "",
        description: String = ""
    ): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_CHAT_ACTION)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_ACTION, action)
            putString(EngineIpc.KEY_MEMBER_IDS, memberIds)
            putString(EngineIpc.KEY_SUBJECT, subject)
            putString(EngineIpc.KEY_DESCRIPTION, description)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Chat action $action failed", e)
            null
        }
    }

    fun setGroupPhoto(chatId: String, filePath: String): String? {
        val messenger = serviceMessenger ?: return null
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_CHAT_ACTION)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_ACTION, EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO)
            putString(EngineIpc.KEY_FILE_PATH, filePath)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            requestId
        } catch (e: RemoteException) {
            Log.w(TAG, "Group photo update failed", e)
            null
        }
    }

    fun startChat(
        phone: String,
        mode: String = EngineIpc.START_MODE_CHAT
    ): Boolean {
        val messenger = serviceMessenger ?: return false
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_START_CHAT)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_PHONE, phone)
            putString(EngineIpc.KEY_START_MODE, mode)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Start chat failed", e)
            false
        }
    }

    fun createGroup(subject: String, memberIds: String): Boolean {
        val messenger = serviceMessenger ?: return false
        val requestId = UUID.randomUUID().toString()
        val msg = Message.obtain(null, EngineIpc.MSG_CREATE_GROUP)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_SUBJECT, subject)
            putString(EngineIpc.KEY_MEMBER_IDS, memberIds)
            putString(EngineIpc.KEY_REQUEST_ID, requestId)
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Create group failed", e)
            false
        }
    }

    private fun sendCallCommand(what: Int, fill: Bundle.() -> Unit): Boolean {
        val messenger = serviceMessenger ?: return false
        val msg = Message.obtain(null, what)
        msg.data = Bundle().apply(fill)
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Call command $what failed", e)
            false
        }
    }

    private fun Bundle.toCallState(): CallStateInfo = CallStateInfo(
        phase = getString(EngineIpc.KEY_CALL_PHASE).orEmpty().ifBlank { "idle" },
        available = getBoolean(EngineIpc.KEY_CALL_AVAILABLE),
        reason = getString(EngineIpc.KEY_CALL_REASON).orEmpty(),
        callId = getString(EngineIpc.KEY_CALL_ID).orEmpty(),
        chatId = getString(EngineIpc.KEY_CHAT_ID).orEmpty(),
        peerName = getString(EngineIpc.KEY_CALL_PEER_NAME).orEmpty(),
        outgoing = getBoolean(EngineIpc.KEY_CALL_OUTGOING),
        isVideo = getBoolean(EngineIpc.KEY_CALL_VIDEO),
        muted = getBoolean(EngineIpc.KEY_CALL_MUTED),
        connectedAt = getLong(EngineIpc.KEY_CALL_CONNECTED_AT),
        error = getString(EngineIpc.KEY_CALL_ERROR).orEmpty()
    )

    private fun Bundle.toUserProfile(): UserProfile = UserProfile(
        loaded = getBoolean(EngineIpc.KEY_PROFILE_LOADED),
        name = getString(EngineIpc.KEY_PROFILE_NAME).orEmpty(),
        about = getString(EngineIpc.KEY_PROFILE_ABOUT).orEmpty(),
        aboutEmoji = getString(EngineIpc.KEY_PROFILE_ABOUT_EMOJI).orEmpty(),
        aboutDurationSeconds = getInt(EngineIpc.KEY_PROFILE_ABOUT_DURATION)
            .takeIf { it > 0 } ?: 86400,
        phone = getString(EngineIpc.KEY_PROFILE_PHONE).orEmpty(),
        avatarUrl = getString(EngineIpc.KEY_PROFILE_AVATAR_URL).orEmpty()
    )

    private fun sendUiState() {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, EngineIpc.MSG_SET_UI_STATE)
        msg.data = Bundle().apply {
            putBoolean(EngineIpc.KEY_APP_VISIBLE, appVisible)
            putString(EngineIpc.KEY_ACTIVE_CHAT_ID, activeChatId)
        }
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "UI state update failed", e)
        }
    }

    private fun subscribe() {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, EngineIpc.MSG_SUBSCRIBE)
        msg.replyTo = replyMessenger
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "Subscribe failed", e)
        }
    }

    private fun unsubscribe() {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, EngineIpc.MSG_UNSUBSCRIBE)
        msg.replyTo = replyMessenger
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "Unsubscribe failed", e)
        }
    }

    private fun sendCommand(what: Int) {
        val messenger = serviceMessenger ?: return
        val msg = Message.obtain(null, what)
        try {
            messenger.send(msg)
        } catch (e: RemoteException) {
            Log.w(TAG, "Command $what failed", e)
        }
    }

    private companion object {
        const val TAG = "EngineClient"
    }
}
