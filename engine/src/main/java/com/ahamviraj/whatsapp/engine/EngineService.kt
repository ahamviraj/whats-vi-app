package com.ahamviraj.whatsapp.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.PowerManager
import android.os.RemoteException
import android.util.Base64
import android.util.Log
import android.webkit.MimeTypeMap
import android.webkit.WebView
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.ahamviraj.whatsapp.core.WaviConstants
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.WaviDatabase
import com.ahamviraj.whatsapp.core.ipc.CallStateInfo
import com.ahamviraj.whatsapp.core.ipc.ChatDetail
import com.ahamviraj.whatsapp.core.ipc.ChatDetailCodec
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.core.ipc.StartChatResult
import com.ahamviraj.whatsapp.core.ipc.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Process-local access to the running engine. Raw web access and the engine
 * share the `:engine` process, so both can use the same WebView/session.
 */
object EngineProcess {
    @Volatile
    var service: EngineService? = null
        internal set
}

/**
 * Foreground service that owns the hidden WhatsApp Web engine.
 *
 * It lives in the dedicated `:engine` process so a WebView renderer crash cannot
 * take down the UI process. The [WebViewEngine] it hosts is never attached to a
 * window, which keeps it running in the background.
 */
class EngineService : Service() {

    private lateinit var engine: WebViewEngine
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastState: String = "stopped"
    private var lastQr: String? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val storeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val db by lazy { WaviDatabase.get(applicationContext) }

    @Volatile
    private var storeReady = false

    @Volatile
    private var lastChatCount = 0

    @Volatile
    private var lastMessageCount = 0

    @Volatile
    private var appVisible = false

    @Volatile
    private var activeChatId: String? = null

    @Volatile
    private var notificationsEnabledAt = 0L

    @Volatile
    private var lastEvent = ""

    @Volatile
    private var lastEventAt = 0L

    @Volatile
    private var lastError = ""

    @Volatile
    private var lastCall = CallStateInfo()

    @Volatile
    private var callNotificationKey = ""

    @Volatile
    private var lastProfile = UserProfile()

    @Volatile
    private var messageNotificationsEnabled = true

    @Volatile
    private var callNotificationsEnabled = true

    private var logoutPending = false
    private val logoutTimeoutRunnable = object : Runnable {
        override fun run() {
            if (logoutPending) finishLogout(true, "")
        }
    }

    private val notifiedMessageIds = LinkedHashSet<String>()

    private val mediaTransfers = ConcurrentHashMap<String, MediaTransfer>()
    private val deletedMessageIds = ConcurrentHashMap.newKeySet<String>()

    private val clients = CopyOnWriteArrayList<Messenger>()
    private val callForegroundHandler = Handler(Looper.getMainLooper())
    private var pendingEndCallId = ""
    private var pendingEndChatId = ""
    private var pendingEndAt = 0L
    private val endRetryRunnable = object : Runnable {
        override fun run() {
            if (pendingEndAt == 0L) return
            val call = lastCall
            val matches = call.isInProgress && (
                if (pendingEndCallId.isNotBlank()) {
                    call.callId == pendingEndCallId
                } else {
                    pendingEndChatId.isNotBlank() && call.chatId == pendingEndChatId
                }
            )
            if (matches) {
                Log.i(TAG, "Retrying call end id=${call.callId}")
                engine.endCall()
            }
            if (System.currentTimeMillis() - pendingEndAt > PENDING_END_TIMEOUT_MS) {
                clearPendingEnd()
                return
            }
            callForegroundHandler.postDelayed(this, PENDING_END_RETRY_MS)
        }
    }

    private val incomingHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                EngineIpc.MSG_START -> {
                    startAsForeground()
                    engine.start()
                }
                EngineIpc.MSG_STOP -> stopEngine()
                EngineIpc.MSG_SYNC_NOW -> {
                    engine.requestSnapshot()
                    serviceScope.launch { publishStats() }
                }
                EngineIpc.MSG_SYNC_CHAT -> {
                    msg.data.getString(EngineIpc.KEY_CHAT_ID)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { engine.requestChatSnapshot(it) }
                }
                EngineIpc.MSG_SEND_TEXT -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val text = msg.data.getString(EngineIpc.KEY_TEXT).orEmpty()
                    val quotedMessageId = msg.data.getString(EngineIpc.KEY_QUOTED_MESSAGE_ID)
                        .orEmpty()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    when {
                        chatId.isBlank() || text.isBlank() ->
                            broadcastSendResult(
                                chatId, false, "invalid message", "", requestId
                            )
                        !storeReady ->
                            broadcastSendResult(
                                chatId, false, "engine not ready", "", requestId
                            )
                        !engine.sendText(chatId, text, quotedMessageId, requestId) ->
                            broadcastSendResult(
                                chatId, false, "engine unavailable", "", requestId
                            )
                    }
                }
                EngineIpc.MSG_MESSAGE_ACTION -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val messageId = msg.data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty()
                    val action = msg.data.getString(EngineIpc.KEY_ACTION).orEmpty()
                    when {
                        chatId.isBlank() || messageId.isBlank() || action.isBlank() ->
                            broadcastMessageActionResult(
                                chatId, messageId, action, false, "invalid action"
                            )
                        !storeReady ->
                            broadcastMessageActionResult(
                                chatId, messageId, action, false, "engine not ready"
                            )
                        else -> {
                            val accepted = when (action) {
                                "forward" -> engine.forwardMessage(
                                    chatId,
                                    messageId,
                                    msg.data.getString(EngineIpc.KEY_TARGET_CHAT_ID).orEmpty()
                                )
                                "react" -> engine.reactToMessage(
                                    chatId,
                                    messageId,
                                    msg.data.getString(EngineIpc.KEY_REACTION).orEmpty()
                                )
                                "delete" -> engine.deleteMessage(
                                    chatId,
                                    messageId,
                                    msg.data.getBoolean(EngineIpc.KEY_FOR_EVERYONE)
                                )
                                else -> false
                            }
                            if (!accepted) {
                                broadcastMessageActionResult(
                                    chatId, messageId, action, false, "engine unavailable"
                                )
                            }
                        }
                    }
                }
                EngineIpc.MSG_SEND_MEDIA -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val path = msg.data.getString(EngineIpc.KEY_FILE_PATH).orEmpty()
                    val fileName = msg.data.getString(EngineIpc.KEY_FILE_NAME)
                        .orEmpty()
                        .ifBlank { File(path).name }
                    val caption = msg.data.getString(EngineIpc.KEY_CAPTION).orEmpty()
                    val asVoice = msg.data.getBoolean(EngineIpc.KEY_MEDIA_VOICE)
                    val asDocument = msg.data.getBoolean(EngineIpc.KEY_MEDIA_DOCUMENT)
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    val file = File(path)
                    val mime = msg.data.getString(EngineIpc.KEY_MIME_TYPE)
                        .orEmpty()
                        .ifBlank {
                            MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(file.extension.lowercase())
                                .orEmpty()
                        }
                        .ifBlank { "application/octet-stream" }
                    when {
                        chatId.isBlank() || path.isBlank() ->
                            broadcastSendResult(chatId, false, "invalid media", "", requestId)
                        !file.isFile || file.length() <= 0L ->
                            broadcastSendResult(
                                chatId, false, "media file not found", "", requestId
                            )
                        file.length() > MAX_OUTGOING_MEDIA_BYTES ->
                            broadcastSendResult(
                                chatId, false, "media file too large", "", requestId
                            )
                        !storeReady ->
                            broadcastSendResult(
                                chatId, false, "engine not ready", "", requestId
                            )
                        !engine.sendMedia(
                            chatId,
                            file,
                            mime,
                            fileName,
                            caption,
                            asVoice,
                            asDocument,
                            requestId
                        ) -> broadcastSendResult(
                            chatId, false, "engine unavailable", "", requestId
                        )
                    }
                }
                EngineIpc.MSG_DOWNLOAD_MEDIA -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val messageId = msg.data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    when {
                        chatId.isBlank() || messageId.isBlank() ->
                            broadcastMediaResult(
                                messageId,
                                false,
                                error = "invalid media",
                                requestId = requestId
                            )
                        !storeReady ->
                            broadcastMediaResult(
                                messageId,
                                false,
                                error = "engine not ready",
                                requestId = requestId
                            )
                        !engine.downloadMedia(chatId, messageId, requestId) ->
                            broadcastMediaResult(
                                messageId,
                                false,
                                error = "engine unavailable",
                                requestId = requestId
                            )
                    }
                }
                EngineIpc.MSG_CALL_START -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val video = msg.data.getBoolean(EngineIpc.KEY_CALL_VIDEO)
                    Log.i(TAG, "Call command=start chat=$chatId video=$video")
                    clearPendingEnd()
                    when {
                        chatId.isBlank() ->
                            broadcastCallFailure("invalid chat", chatId)
                        !storeReady ->
                            broadcastCallFailure("engine not ready", chatId)
                        !lastCall.available ->
                            broadcastCallFailure(
                                lastCall.reason.ifBlank { "calling unavailable" },
                                chatId
                            )
                        !engine.startCall(chatId, video) ->
                            broadcastCallFailure("engine unavailable", chatId)
                    }
                }
                EngineIpc.MSG_CALL_ACCEPT -> {
                    Log.i(TAG, "Call command=accept")
                    clearPendingEnd()
                    if (!engine.acceptCall()) broadcastCallFailure("engine unavailable")
                }
                EngineIpc.MSG_CALL_REJECT -> {
                    Log.i(TAG, "Call command=reject")
                    clearPendingEnd()
                    if (!engine.rejectCall()) broadcastCallFailure("engine unavailable")
                }
                EngineIpc.MSG_CALL_END -> {
                    val callId = msg.data.getString(EngineIpc.KEY_CALL_ID).orEmpty()
                    Log.i(TAG, "Call command=end id=$callId")
                    requestCallEnd(callId)
                }
                EngineIpc.MSG_CALL_MUTE -> {
                    val muted = msg.data.getBoolean(EngineIpc.KEY_CALL_MUTE)
                    Log.i(TAG, "Call command=mute muted=$muted")
                    if (!engine.setCallMuted(muted)) {
                        broadcastCallFailure("engine unavailable")
                    }
                }
                EngineIpc.MSG_PROFILE_REQUEST -> {
                    if (storeReady) {
                        if (!engine.requestProfile()) broadcastProfile()
                    } else {
                        broadcastProfile()
                    }
                }
                EngineIpc.MSG_PROFILE_UPDATE -> {
                    val field = msg.data.getString(EngineIpc.KEY_PROFILE_FIELD).orEmpty()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    if (!storeReady) {
                        broadcastProfileUpdateResult(
                            field, false, "engine not ready", requestId
                        )
                    } else {
                        var accepted: Boolean? = null
                        when (field) {
                            EngineIpc.PROFILE_FIELD_NAME -> accepted = engine.setProfileName(
                                msg.data.getString(EngineIpc.KEY_PROFILE_NAME).orEmpty(),
                                requestId
                            )
                            EngineIpc.PROFILE_FIELD_ABOUT -> accepted = engine.setProfileAbout(
                                msg.data.getString(EngineIpc.KEY_PROFILE_ABOUT).orEmpty(),
                                msg.data.getString(EngineIpc.KEY_PROFILE_ABOUT_EMOJI).orEmpty(),
                                requestId
                            )
                            EngineIpc.PROFILE_FIELD_PHOTO -> {
                                val file = File(
                                    msg.data.getString(EngineIpc.KEY_FILE_PATH).orEmpty()
                                )
                                if (!file.isFile || file.length() <= 0L) {
                                    broadcastProfileUpdateResult(
                                        field, false, "photo file not found", requestId
                                    )
                                } else {
                                    accepted = engine.setProfilePhoto(file, requestId)
                                }
                            }
                            EngineIpc.PROFILE_FIELD_DELETE_PHOTO -> accepted =
                                engine.deleteProfilePhoto(requestId)
                            else -> broadcastProfileUpdateResult(
                                field, false, "invalid profile field", requestId
                            )
                        }
                        if (accepted == false) {
                            broadcastProfileUpdateResult(
                                field, false, "engine unavailable", requestId
                            )
                        }
                    }
                }
                EngineIpc.MSG_SET_NOTIFICATION_PREFS -> {
                    messageNotificationsEnabled = msg.data.getBoolean(
                        EngineIpc.KEY_MESSAGE_NOTIFICATIONS,
                        messageNotificationsEnabled
                    )
                    callNotificationsEnabled = msg.data.getBoolean(
                        EngineIpc.KEY_CALL_NOTIFICATIONS,
                        callNotificationsEnabled
                    )
                    applicationContext.getSharedPreferences(
                        WaviConstants.PREF_NOTIFICATIONS,
                        MODE_PRIVATE
                    ).edit()
                        .putBoolean(
                            WaviConstants.PREF_MESSAGE_NOTIFICATIONS,
                            messageNotificationsEnabled
                        )
                        .putBoolean(
                            WaviConstants.PREF_CALL_NOTIFICATIONS,
                            callNotificationsEnabled
                        )
                        .apply()
                    if (!messageNotificationsEnabled) cancelMessageNotifications()
                    callNotificationKey = ""
                    updateCallNotification()
                    broadcastStats()
                }
                EngineIpc.MSG_LOGOUT -> {
                    if (logoutPending) {
                        Log.i(TAG, "Logout already in progress")
                    } else if (!storeReady && lastQr != null) {
                        logoutPending = true
                        finishLogout(true, "")
                    } else if (!engine.logout()) {
                        broadcastLogoutResult(false, "engine unavailable")
                    } else {
                        logoutPending = true
                        callForegroundHandler.removeCallbacks(logoutTimeoutRunnable)
                        callForegroundHandler.postDelayed(
                            logoutTimeoutRunnable,
                            LOGOUT_TIMEOUT_MS
                        )
                    }
                }
                EngineIpc.MSG_CHAT_DETAIL_REQUEST -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    when {
                        chatId.isBlank() -> broadcastChatDetail(
                            ChatDetail(
                                chatId = chatId,
                                requestId = requestId,
                                ok = false,
                                error = "invalid chat"
                            )
                        )
                        !storeReady -> broadcastChatDetail(
                            ChatDetail(
                                chatId = chatId,
                                requestId = requestId,
                                ok = false,
                                error = "engine not ready"
                            )
                        )
                        !engine.requestChatDetail(chatId, requestId) -> broadcastChatDetail(
                            ChatDetail(
                                chatId = chatId,
                                requestId = requestId,
                                ok = false,
                                error = "engine unavailable"
                            )
                        )
                    }
                }
                EngineIpc.MSG_CHAT_ACTION -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val action = msg.data.getString(EngineIpc.KEY_ACTION).orEmpty()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    val memberIds = msg.data.getString(EngineIpc.KEY_MEMBER_IDS).orEmpty()
                    val subject = msg.data.getString(EngineIpc.KEY_SUBJECT).orEmpty()
                    val description = msg.data.getString(EngineIpc.KEY_DESCRIPTION).orEmpty()
                    val memberAction = action == EngineIpc.CHAT_ACTION_ADD_MEMBERS ||
                        action == EngineIpc.CHAT_ACTION_REMOVE_MEMBER ||
                        action == EngineIpc.CHAT_ACTION_PROMOTE_MEMBER ||
                        action == EngineIpc.CHAT_ACTION_DEMOTE_MEMBER
                    when {
                        chatId.isBlank() ||
                            !EngineIpc.isChatAction(action) ||
                            action == EngineIpc.CHAT_ACTION_CREATE_GROUP ->
                            broadcastChatActionResult(
                                chatId, action, false, "invalid action", requestId
                            )
                        memberAction && memberIds.isBlank() ->
                            broadcastChatActionResult(
                                chatId, action, false, "member required", requestId
                            )
                        !storeReady ->
                            broadcastChatActionResult(
                                chatId, action, false, "engine not ready", requestId
                            )
                        action == EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO -> {
                            val file = File(
                                msg.data.getString(EngineIpc.KEY_FILE_PATH).orEmpty()
                            )
                            if (!file.isFile || file.length() <= 0L) {
                                broadcastChatActionResult(
                                    chatId, action, false, "photo file not found", requestId
                                )
                            } else if (!engine.setGroupPhoto(chatId, file, requestId)) {
                                broadcastChatActionResult(
                                    chatId, action, false, "engine unavailable", requestId
                                )
                            }
                        }
                        !engine.chatAction(
                            action,
                            chatId,
                            requestId,
                            memberIds,
                            subject,
                            description
                        ) -> broadcastChatActionResult(
                            chatId, action, false, "engine unavailable", requestId
                        )
                    }
                }
                EngineIpc.MSG_CHAT_LIST_REFRESH -> {
                    if (storeReady) engine.requestChatLists()
                }
                EngineIpc.MSG_START_CHAT -> {
                    val phone = msg.data.getString(EngineIpc.KEY_PHONE).orEmpty().trim()
                    val mode = msg.data.getString(EngineIpc.KEY_START_MODE)
                        .orEmpty()
                        .ifBlank { EngineIpc.START_MODE_CHAT }
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    when {
                        phone.isBlank() -> broadcastStartChatResult(
                            StartChatResult(
                                requestId = requestId,
                                ok = false,
                                error = "Enter a phone number",
                                phone = phone,
                                mode = mode
                            )
                        )
                        !storeReady -> broadcastStartChatResult(
                            StartChatResult(
                                requestId = requestId,
                                ok = false,
                                error = "engine not ready",
                                phone = phone,
                                mode = mode
                            )
                        )
                        !engine.startChat(phone, mode, requestId) ->
                            broadcastStartChatResult(
                                StartChatResult(
                                    requestId = requestId,
                                    ok = false,
                                    error = "engine unavailable",
                                    phone = phone,
                                    mode = mode
                                )
                            )
                    }
                }
                EngineIpc.MSG_CREATE_GROUP -> {
                    val subject = msg.data.getString(EngineIpc.KEY_SUBJECT).orEmpty().trim()
                    val memberIds = msg.data.getString(EngineIpc.KEY_MEMBER_IDS).orEmpty().trim()
                    val requestId = msg.data.getString(EngineIpc.KEY_REQUEST_ID).orEmpty()
                    when {
                        subject.isBlank() -> broadcastChatActionResult(
                            "",
                            EngineIpc.CHAT_ACTION_CREATE_GROUP,
                            false,
                            "Group name is required",
                            requestId
                        )
                        memberIds.isBlank() -> broadcastChatActionResult(
                            "",
                            EngineIpc.CHAT_ACTION_CREATE_GROUP,
                            false,
                            "Add at least one member",
                            requestId
                        )
                        !storeReady -> broadcastChatActionResult(
                            "",
                            EngineIpc.CHAT_ACTION_CREATE_GROUP,
                            false,
                            "engine not ready",
                            requestId
                        )
                        !engine.createGroup(subject, memberIds, requestId) ->
                            broadcastChatActionResult(
                                "",
                                EngineIpc.CHAT_ACTION_CREATE_GROUP,
                                false,
                                "engine unavailable",
                                requestId
                            )
                    }
                }
                EngineIpc.MSG_SET_UI_STATE -> {
                    appVisible = msg.data.getBoolean(EngineIpc.KEY_APP_VISIBLE, appVisible)
                    activeChatId = if (appVisible) {
                        msg.data.getString(EngineIpc.KEY_ACTIVE_CHAT_ID)
                            ?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    activeChatId?.let { chatId ->
                        cancelMessageNotification(chatId)
                        engine.markChatRead(chatId)
                        serviceScope.launch {
                            db.chatDao().markRead(chatId)
                            WaviContentProvider.notifyChats(applicationContext)
                        }
                    }
                    broadcastStats()
                }
                EngineIpc.MSG_SUBSCRIBE -> {
                    msg.replyTo?.let { client ->
                        if (!clients.contains(client)) clients.add(client)
                        Log.i(TAG, "Client subscribed (count=${clients.size})")
                        sendStateTo(client)
                        sendQrTo(client)
                        sendStatsTo(client)
                        sendCallStateTo(client)
                        sendProfileTo(client)
                    }
                }
                EngineIpc.MSG_UNSUBSCRIBE -> {
                    msg.replyTo?.let { client ->
                        clients.remove(client)
                        Log.i(TAG, "Client unsubscribed (count=${clients.size})")
                    }
                }
                else -> super.handleMessage(msg)
            }
        }
    }

    private val messenger = Messenger(incomingHandler)

    override fun onCreate() {
        super.onCreate()
        createChannel()

        // Must be called before any WebView is created in this process.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WebView.setDataDirectorySuffix("engine")
        }

        val notifPrefs = applicationContext.getSharedPreferences(
            WaviConstants.PREF_NOTIFICATIONS,
            MODE_PRIVATE
        )
        messageNotificationsEnabled = notifPrefs.getBoolean(
            WaviConstants.PREF_MESSAGE_NOTIFICATIONS,
            true
        )
        callNotificationsEnabled = notifPrefs.getBoolean(
            WaviConstants.PREF_CALL_NOTIFICATIONS,
            true
        )
        engine = WebViewEngine(
            applicationContext,
            ::onEngineState,
            ::onEngineQr,
            ::onStoreEvent
        )
        EngineProcess.service = this
        acquireWakeLock()
        Log.i(TAG, "EngineService created")
    }

    fun activeWebView(): WebView? = engine.viewForDisplay()

    fun restoreHiddenViewport() = engine.restoreHiddenViewport()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (lastState == "stopped" || lastState == "starting") {
            lastState = "starting"
            broadcastState()
        }
        startAsForeground()
        engine.start()
        intent?.getStringExtra(WaviConstants.EXTRA_CALL_ACTION)?.let {
            handleCallAction(intent, it)
        }
        return START_STICKY
    }

    private fun handleCallAction(intent: Intent, action: String) {
        if (!storeReady) return
        when (action) {
            WaviConstants.CALL_ACTION_ACCEPT -> {
                clearPendingEnd()
                if (!engine.acceptCall()) broadcastCallFailure("engine unavailable")
            }
            WaviConstants.CALL_ACTION_REJECT -> {
                clearPendingEnd()
                if (!engine.rejectCall()) broadcastCallFailure("engine unavailable")
            }
            WaviConstants.CALL_ACTION_END -> {
                val callId = intent.getStringExtra(WaviConstants.EXTRA_CALL_ID).orEmpty()
                Log.i(TAG, "Notification call command=end id=$callId")
                requestCallEnd(callId)
            }
        }
    }

    private fun requestCallEnd(callId: String) {
        pendingEndCallId = callId
        pendingEndChatId = lastCall.chatId
        pendingEndAt = System.currentTimeMillis()
        engine.endCall()
        callForegroundHandler.removeCallbacks(endRetryRunnable)
        callForegroundHandler.postDelayed(endRetryRunnable, PENDING_END_RETRY_MS)
    }

    private fun clearPendingEnd() {
        pendingEndCallId = ""
        pendingEndChatId = ""
        pendingEndAt = 0L
        callForegroundHandler.removeCallbacks(endRetryRunnable)
    }

    private fun onEngineState(state: String) {
        lastState = state
        lastEvent = "state:$state"
        lastEventAt = System.currentTimeMillis()
        if (state.startsWith("error") || state.startsWith("failed")) {
            lastError = state.take(MAX_ERROR_LENGTH)
        }
        Log.i(TAG, "state=$state")
        if (state == "loading" || state == "page-started" || state == "renderer-gone") {
            val wasReady = storeReady
            storeReady = false
            if (wasReady) resetCallState()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                .notify(WaviConstants.ENGINE_NOTIFICATION_ID, buildNotification(state))
        }
        broadcastState()
        broadcastStats()
    }

    private fun onEngineQr(qr: String?) {
        lastQr = qr
        Log.i(TAG, if (qr == null) "QR cleared" else "QR available (length=${qr.length})")
        broadcastQr()
        if (qr != null && logoutPending) finishLogout(true, "")
    }

    private fun onStoreEvent(json: String) {
        serviceScope.launch(storeDispatcher) {
            try {
                val obj = JSONObject(json)
                val type = obj.optString("type")
                lastEvent = type
                lastEventAt = System.currentTimeMillis()
                when (type) {
                    "store-ready" -> {
                        storeReady = true
                        notificationsEnabledAt = System.currentTimeMillis() / 1000
                        lastError = ""
                        Log.i(TAG, "Store ready")
                        callForegroundHandler.post {
                            engine.requestProfile()
                            engine.requestChatLists()
                        }
                        publishStats()
                    }
                    "chat-lists" -> {
                        val lists = StoreEventParser.parseChatLists(obj)
                        db.chatListDao().clear()
                        if (lists.isNotEmpty()) db.chatListDao().upsertAll(lists)
                        WaviContentProvider.notifyChatLists(applicationContext)
                        Log.i(TAG, "Chat lists snapshot: ${lists.size}")
                    }
                    "chats" -> {
                        val chats = StoreEventParser.parseChats(obj.optJSONArray("data"))
                        if (chats.isNotEmpty()) {
                            db.chatDao().upsertAll(chats)
                            WaviContentProvider.notifyChats(applicationContext)
                        }
                        Log.i(TAG, "Chats snapshot: ${chats.size}")
                        publishStats()
                    }
                    "avatars" -> {
                        val updates = obj.optJSONArray("data")
                        val now = System.currentTimeMillis()
                        var changed = 0
                        if (updates != null) {
                            for (i in 0 until updates.length()) {
                                val item = updates.optJSONObject(i) ?: continue
                                val id = item.optString("id")
                                val avatarUrl = item.optString("avatarUrl")
                                if (id.isBlank() || avatarUrl.isBlank()) continue
                                val avatarFullUrl = item.optString("avatarFullUrl")
                                    .ifBlank { avatarUrl }
                                db.chatDao().updateAvatar(id, avatarUrl, avatarFullUrl, now)
                                changed++
                            }
                        }
                        if (changed > 0) {
                            WaviContentProvider.notifyChats(applicationContext)
                        }
                        Log.i(TAG, "Avatar updates: $changed")
                    }
                    "statuses" -> {
                        val statuses = StoreEventParser.parseStatuses(obj)
                        db.statusDao().replaceAll(statuses)
                        WaviContentProvider.notifyStatuses(applicationContext)
                        Log.i(TAG, "Statuses snapshot: ${statuses.size}")
                    }
                    "calls" -> {
                        val calls = StoreEventParser.parseCalls(obj.optJSONArray("data"))
                        db.callDao().replaceAll(calls)
                        WaviContentProvider.notifyCalls(applicationContext)
                        Log.i(TAG, "Calls snapshot: ${calls.size}")
                    }
                    "message" -> {
                        val event = obj.optString("event", "add")
                        val message = obj.optJSONObject("data")?.let(StoreEventParser::parseMessage)
                        if (message != null && !deletedMessageIds.contains(message.id)) {
                            db.messageDao().upsert(message)
                            WaviContentProvider.notifyMessages(applicationContext, message.chatId)
                            if (event == "add") {
                                notifyMessageIfNeeded(message)
                            }
                            publishStats()
                        }
                    }
                    "messages" -> {
                        val messages = StoreEventParser.parseMessages(obj.optJSONArray("data"))
                            .filterNot { deletedMessageIds.contains(it.id) }
                        if (messages.isNotEmpty()) {
                            db.messageDao().upsertAll(messages)
                            messages.firstOrNull()?.chatId?.let {
                                WaviContentProvider.notifyMessages(applicationContext, it)
                            }
                        }
                        publishStats()
                    }
                    "call-capability" -> {
                        val capability = StoreEventParser.parseCallCapability(obj)
                        lastCall = lastCall.copy(
                            available = capability.available,
                            reason = capability.reason
                        )
                        Log.i(
                            TAG,
                            "Call capability available=${lastCall.available}" +
                                if (lastCall.available) "" else " reason=${lastCall.reason}"
                        )
                        broadcastCallState()
                    }
                    "call" -> {
                        val call = obj.optJSONObject("data")
                            ?.let(StoreEventParser::parseCallState)
                            ?: CallStateInfo()
                        applyCallState(call)
                    }
                    "profile" -> {
                        lastProfile = StoreEventParser.parseProfile(obj)
                        broadcastProfile()
                    }
                    "profile-update-result" -> {
                        val result = StoreEventParser.parseProfileUpdate(obj)
                        Log.i(
                            TAG,
                            "Profile update field=${result.field} ok=${result.ok}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        broadcastProfileUpdateResult(
                            result.field,
                            result.ok,
                            result.error,
                            result.requestId
                        )
                    }
                    "logout-result" -> {
                        val result = StoreEventParser.parseLogout(obj)
                        Log.i(
                            TAG,
                            "Logout result ok=${result.ok}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        finishLogout(result.ok, result.error)
                    }
                    "chat-detail" -> {
                        val event = StoreEventParser.parseChatDetailEvent(obj)
                        val detail = if (event.ok) {
                            ChatDetailCodec.fromJson(event.data)?.copy(
                                chatId = event.chatId,
                                requestId = event.requestId,
                                ok = true
                            )
                        } else {
                            null
                        } ?: ChatDetail(
                            chatId = event.chatId,
                            requestId = event.requestId,
                            ok = false,
                            error = event.error.ifBlank { "detail unavailable" }
                        )
                        broadcastChatDetail(detail)
                    }
                    "chat-action-result" -> {
                        val result = StoreEventParser.parseChatActionResult(obj)
                        Log.i(
                            TAG,
                            "Chat action action=${result.action} chat=${result.chatId} " +
                                "ok=${result.ok}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        if (result.ok && result.removedChatIds.isNotEmpty()) {
                            val removed = result.removedChatIds.distinct()
                            for (id in removed) {
                                db.chatDao().deleteById(id)
                                db.messageDao().deleteForChat(id)
                                db.callDao().deleteForChat(id)
                                cancelMessageNotification(id)
                            }
                            if (activeChatId != null && activeChatId in removed) {
                                activeChatId = null
                            }
                            WaviContentProvider.notifyChats(applicationContext)
                            WaviContentProvider.notifyCalls(applicationContext)
                            publishStats()
                        }
                        broadcastChatActionResult(
                            result.chatId,
                            result.action,
                            result.ok,
                            result.error,
                            result.requestId,
                            result.resultChatId,
                            result.resultName
                        )
                    }
                    "start-chat-result" -> {
                        val result = StoreEventParser.parseStartChat(obj)
                        Log.i(
                            TAG,
                            "Start chat ok=${result.ok} chat=${result.chatId}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        broadcastStartChatResult(
                            StartChatResult(
                                requestId = result.requestId,
                                ok = result.ok,
                                error = result.error,
                                chatId = result.chatId,
                                name = result.name,
                                phone = result.phone,
                                mode = result.mode
                            )
                        )
                    }
                    "send-result" -> {
                        val result = StoreEventParser.parseSendResult(obj)
                        Log.i(
                            TAG,
                            "Send result chat=${result.chatId} ok=${result.ok}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        broadcastSendResult(
                            result.chatId,
                            result.ok,
                            result.error,
                            result.messageId,
                            result.requestId
                        )
                    }
                    "action-result" -> {
                        val result = StoreEventParser.parseActionResult(obj)
                        Log.i(
                            TAG,
                            "Action result action=${result.action} chat=${result.chatId} ok=${result.ok}" +
                                if (result.ok) "" else " error=${result.error}"
                        )
                        if (result.ok && result.action == "delete" && result.messageId.isNotBlank()) {
                            deletedMessageIds.add(result.messageId)
                            Log.i(TAG, "Cache delete id=${result.messageId}")
                            serviceScope.launch {
                                db.messageDao().deleteById(result.messageId)
                                publishStats()
                                WaviContentProvider.notifyMessages(applicationContext, result.chatId)
                            }
                        }
                        broadcastMessageActionResult(
                            result.chatId,
                            result.messageId,
                            result.action,
                            result.ok,
                            result.error
                        )
                    }
                    "media-start" -> {
                        val start = StoreEventParser.parseMediaStart(obj)
                        if (start.messageId.isNotBlank() || start.requestId.isNotBlank()) {
                            val key = StoreEventParser.mediaKey(start.messageId, start.requestId)
                            mediaTransfers.remove(key)?.let(::discardTransfer)
                            if (start.size > MAX_MEDIA_BYTES) {
                                broadcastMediaResult(
                                    start.messageId,
                                    false,
                                    error = "Media too large",
                                    requestId = start.requestId
                                )
                            } else {
                                val dir = File(cacheDir, MEDIA_CACHE_DIR).apply { mkdirs() }
                                val token = StoreEventParser.safeFileName(
                                    start.requestId.ifBlank { System.nanoTime().toString() }
                                ).ifBlank { "transfer" }
                                val tempFile = File(dir, "tmp_$token.part")
                                tempFile.delete()
                                mediaTransfers[key] = MediaTransfer(
                                    messageId = start.messageId,
                                    requestId = start.requestId,
                                    mimeType = start.mimeType,
                                    tempFile = tempFile,
                                    maxBytes = MAX_MEDIA_BYTES
                                )
                            }
                        }
                    }
                    "media-chunk" -> {
                        val chunk = StoreEventParser.parseMediaChunk(obj)
                        val key = StoreEventParser.mediaKey(chunk.messageId, chunk.requestId)
                        val transfer = mediaTransfers[key]
                        if (transfer != null) {
                            try {
                                val bytes = Base64.decode(chunk.data, Base64.DEFAULT)
                                if (bytes.isNotEmpty() &&
                                    transfer.bytes + bytes.size > transfer.maxBytes
                                ) {
                                    mediaTransfers.remove(key)
                                    discardTransfer(transfer)
                                    broadcastMediaResult(
                                        chunk.messageId,
                                        false,
                                        error = "Media too large",
                                        requestId = transfer.requestId
                                    )
                                } else if (bytes.isNotEmpty()) {
                                    FileOutputStream(transfer.tempFile, true).use {
                                        it.write(bytes)
                                    }
                                    transfer.bytes += bytes.size
                                }
                            } catch (t: Throwable) {
                                Log.w(TAG, "Failed to write media chunk", t)
                                mediaTransfers.remove(key)
                                discardTransfer(transfer)
                                broadcastMediaResult(
                                    chunk.messageId,
                                    false,
                                    error = "Media download failed",
                                    requestId = transfer.requestId
                                )
                            }
                        }
                    }
                    "media-end" -> {
                        val end = StoreEventParser.parseMediaEnd(obj)
                        val transfer = mediaTransfers.remove(
                            StoreEventParser.mediaKey(end.messageId, end.requestId)
                        )
                        if (transfer != null) {
                            finishMediaDownload(
                                end.messageId.ifBlank { transfer.messageId },
                                transfer
                            )
                        }
                    }
                    "media-error" -> {
                        val error = StoreEventParser.parseMediaError(obj)
                        val transfer = mediaTransfers.remove(
                            StoreEventParser.mediaKey(error.messageId, error.requestId)
                        )
                        transfer?.let(::discardTransfer)
                        broadcastMediaResult(
                            error.messageId,
                            false,
                            error = error.error,
                            requestId = error.requestId.ifBlank { transfer?.requestId.orEmpty() }
                        )
                    }
                    "error" -> {
                        lastError = StoreEventParser.parseError(obj, MAX_ERROR_LENGTH)
                        Log.w(TAG, "Store error: $lastError")
                        publishStats()
                    }
                }
            } catch (t: Throwable) {
                lastError = (t.message ?: t.javaClass.simpleName).take(MAX_ERROR_LENGTH)
                Log.w(TAG, "Failed to handle store event", t)
                publishStats()
            }
        }
    }

    private suspend fun publishStats() {
        val chats = db.chatDao().count()
        val messages = db.messageDao().count()
        withContext(Dispatchers.Main) {
            lastChatCount = chats
            lastMessageCount = messages
            broadcastStats()
        }
    }

    private fun broadcastStats() {
        clients.forEach { sendStatsTo(it) }
    }

    private fun sendStatsTo(client: Messenger) {
        val msg = Message.obtain(null, EngineIpc.MSG_STATS)
        msg.data = Bundle().apply {
            putBoolean(EngineIpc.KEY_STORE_READY, storeReady)
            putInt(EngineIpc.KEY_CHAT_COUNT, lastChatCount)
            putInt(EngineIpc.KEY_MESSAGE_COUNT, lastMessageCount)
            putBoolean(EngineIpc.KEY_APP_VISIBLE, appVisible)
            putString(EngineIpc.KEY_ACTIVE_CHAT_ID, activeChatId.orEmpty())
            putString(EngineIpc.KEY_LAST_EVENT, lastEvent)
            putLong(EngineIpc.KEY_LAST_EVENT_AT, lastEventAt)
            putString(EngineIpc.KEY_LAST_ERROR, lastError)
            putInt(EngineIpc.KEY_ENGINE_PID, android.os.Process.myPid())
            putBoolean(
                EngineIpc.KEY_MESSAGE_NOTIFICATIONS,
                messageNotificationsEnabled
            )
            putBoolean(EngineIpc.KEY_CALL_NOTIFICATIONS, callNotificationsEnabled)
        }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping stats client: ${e.message}")
        }
    }

    private fun broadcastSendResult(
        chatId: String,
        ok: Boolean,
        error: String,
        messageId: String,
        requestId: String = ""
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_SEND_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_CHAT_ID, chatId)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
                putString(EngineIpc.KEY_MESSAGE_ID, messageId)
                putString(EngineIpc.KEY_REQUEST_ID, requestId)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping send-result client: ${e.message}")
            }
        }
    }

    private fun broadcastMessageActionResult(
        chatId: String,
        messageId: String,
        action: String,
        ok: Boolean,
        error: String
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_MESSAGE_ACTION_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_CHAT_ID, chatId)
                putString(EngineIpc.KEY_MESSAGE_ID, messageId)
                putString(EngineIpc.KEY_ACTION, action)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping action-result client: ${e.message}")
            }
        }
    }

    private fun broadcastProfile() {
        clients.forEach { sendProfileTo(it) }
    }

    private fun sendProfileTo(client: Messenger) {
        val profile = lastProfile
        val msg = Message.obtain(null, EngineIpc.MSG_PROFILE)
        msg.data = Bundle().apply {
            putBoolean(EngineIpc.KEY_PROFILE_LOADED, profile.loaded)
            putString(EngineIpc.KEY_PROFILE_NAME, profile.name)
            putString(EngineIpc.KEY_PROFILE_ABOUT, profile.about)
            putString(EngineIpc.KEY_PROFILE_ABOUT_EMOJI, profile.aboutEmoji)
            putInt(
                EngineIpc.KEY_PROFILE_ABOUT_DURATION,
                profile.aboutDurationSeconds
            )
            putString(EngineIpc.KEY_PROFILE_PHONE, profile.phone)
            putString(EngineIpc.KEY_PROFILE_AVATAR_URL, profile.avatarUrl)
        }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping profile client: ${e.message}")
        }
    }

    private fun broadcastProfileUpdateResult(
        field: String,
        ok: Boolean,
        error: String,
        requestId: String
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_PROFILE_UPDATE_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_PROFILE_FIELD, field)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
                putString(EngineIpc.KEY_REQUEST_ID, requestId)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping profile-result client: ${e.message}")
            }
        }
    }

    private fun broadcastLogoutResult(ok: Boolean, error: String) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_LOGOUT_RESULT)
            msg.data = Bundle().apply {
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping logout-result client: ${e.message}")
            }
        }
    }

    private fun broadcastChatDetail(detail: ChatDetail) {
        val payload = ChatDetailCodec.toJson(detail)
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_CHAT_DETAIL)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_CHAT_ID, detail.chatId)
                putString(EngineIpc.KEY_REQUEST_ID, detail.requestId)
                putBoolean(EngineIpc.KEY_OK, detail.ok)
                putString(EngineIpc.KEY_ERROR, detail.error)
                putString(EngineIpc.KEY_CHAT_DETAIL, payload)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping chat-detail client: ${e.message}")
            }
        }
    }

    private fun broadcastChatActionResult(
        chatId: String,
        action: String,
        ok: Boolean,
        error: String,
        requestId: String,
        resultChatId: String = "",
        resultName: String = ""
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_CHAT_ACTION_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_CHAT_ID, chatId)
                putString(EngineIpc.KEY_ACTION, action)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
                putString(EngineIpc.KEY_REQUEST_ID, requestId)
                putString(EngineIpc.KEY_RESULT_CHAT_ID, resultChatId)
                putString(EngineIpc.KEY_RESULT_NAME, resultName)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping chat-action client: ${e.message}")
            }
        }
    }

    private fun broadcastStartChatResult(result: StartChatResult) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_START_CHAT_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_REQUEST_ID, result.requestId)
                putBoolean(EngineIpc.KEY_OK, result.ok)
                putString(EngineIpc.KEY_ERROR, result.error)
                putString(EngineIpc.KEY_CHAT_ID, result.chatId)
                putString(EngineIpc.KEY_RESULT_NAME, result.name)
                putString(EngineIpc.KEY_PHONE, result.phone)
                putString(EngineIpc.KEY_START_MODE, result.mode)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping start-chat client: ${e.message}")
            }
        }
    }

    private fun finishLogout(ok: Boolean, error: String) {
        callForegroundHandler.post {
            if (!logoutPending) {
                Log.i(TAG, "Ignoring duplicate logout completion")
                return@post
            }
            logoutPending = false
            callForegroundHandler.removeCallbacks(logoutTimeoutRunnable)
            if (!ok) {
                broadcastLogoutResult(false, error.ifBlank { "logout failed" })
                return@post
            }
            serviceScope.launch {
                try {
                    db.chatDao().clear()
                    db.messageDao().clear()
                    db.statusDao().clear()
                    db.callDao().clear()
                    db.chatListDao().clear()
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to clear cache on logout", t)
                }
                mediaTransfers.values.forEach(::discardTransfer)
                mediaTransfers.clear()
                try {
                    File(cacheDir, MEDIA_CACHE_DIR)
                        .listFiles()
                        ?.forEach { it.deleteRecursively() }
                } catch (_: Throwable) {
                }
                withContext(Dispatchers.Main) {
                    storeReady = false
                    notificationsEnabledAt = 0L
                    lastProfile = UserProfile()
                    lastChatCount = 0
                    lastMessageCount = 0
                    lastError = ""
                    lastState = "loading"
                    lastQr = null
                    deletedMessageIds.clear()
                    synchronized(notifiedMessageIds) { notifiedMessageIds.clear() }
                    resetCallState()
                    cancelMessageNotifications()
                    engine.clearSessionAndReload()
                    WaviContentProvider.notifyChats(applicationContext)
                    WaviContentProvider.notifyStatuses(applicationContext)
                    WaviContentProvider.notifyCalls(applicationContext)
                    WaviContentProvider.notifyChatLists(applicationContext)
                    broadcastProfile()
                    broadcastState()
                    broadcastQr()
                    broadcastStats()
                    broadcastLogoutResult(true, "")
                }
            }
        }
    }

    private fun cancelMessageNotifications() {
        try {
            val manager = getSystemService(NotificationManager::class.java)
            val base = WaviConstants.MESSAGES_NOTIFICATION_ID_BASE
            manager.activeNotifications.forEach { entry ->
                val id = entry.id
                if (id >= base && id < base + 10_000) manager.cancel(id)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to cancel message notifications", t)
        }
    }

    private fun finishMediaDownload(messageId: String, transfer: MediaTransfer) {
        try {
            val temp = transfer.tempFile
            val total = if (temp.isFile) temp.length() else 0L
            if (total <= 0L || transfer.bytes <= 0L) {
                Log.w(TAG, "Empty media id=$messageId")
                temp.delete()
                broadcastMediaResult(
                    messageId,
                    false,
                    error = "Media download failed",
                    requestId = transfer.requestId
                )
                return
            }
            if (total > MAX_MEDIA_BYTES) {
                temp.delete()
                broadcastMediaResult(
                    messageId,
                    false,
                    error = "Media too large",
                    requestId = transfer.requestId
                )
                return
            }
            val dir = File(cacheDir, MEDIA_CACHE_DIR).apply { mkdirs() }
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(transfer.mimeType.substringBefore(';'))
                ?: "bin"
            val name = StoreEventParser.safeFileName(messageId.ifBlank { transfer.messageId })
                .ifBlank { "media" }
            val file = File(dir, "$name.$extension")
            if (file.exists()) file.delete()
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
            Log.i(TAG, "Media saved id=$messageId bytes=$total")
            broadcastMediaResult(
                messageId,
                true,
                path = file.absolutePath,
                mimeType = transfer.mimeType,
                requestId = transfer.requestId
            )
        } catch (t: Throwable) {
            discardTransfer(transfer)
            Log.w(TAG, "Failed to save media", t)
            broadcastMediaResult(
                messageId,
                false,
                error = "Could not save media",
                requestId = transfer.requestId
            )
        }
    }

    private fun discardTransfer(transfer: MediaTransfer) {
        try {
            transfer.tempFile.delete()
        } catch (_: Throwable) {
        }
    }

    private fun broadcastMediaResult(
        messageId: String,
        ok: Boolean,
        path: String = "",
        mimeType: String = "",
        error: String = "",
        requestId: String = ""
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_MEDIA_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_MESSAGE_ID, messageId)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_MEDIA_PATH, path)
                putString(EngineIpc.KEY_MIME_TYPE, mimeType)
                putString(EngineIpc.KEY_ERROR, error)
                putString(EngineIpc.KEY_REQUEST_ID, requestId)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping media-result client: ${e.message}")
            }
        }
    }

    private fun applyCallState(call: CallStateInfo) {
        val sameCall = call.callId.isNotBlank() && call.callId == lastCall.callId
        val merged = if (sameCall) {
            call.copy(
                chatId = call.chatId.ifBlank { lastCall.chatId },
                peerName = call.peerName.ifBlank { lastCall.peerName },
                outgoing = if (call.phase == "ended" || call.phase == "failed") {
                    lastCall.outgoing
                } else {
                    call.outgoing
                },
                isVideo = call.isVideo || lastCall.isVideo,
                connectedAt = call.connectedAt.takeIf { it > 0 } ?: lastCall.connectedAt
            )
        } else {
            call
        }
        lastCall = merged.copy(
            phase = merged.phase.ifBlank { "idle" },
            error = merged.error.take(MAX_ERROR_LENGTH)
        )
        if (lastCall.phase == "ended" || lastCall.phase == "idle") {
            clearPendingEnd()
        }
        Log.i(
            TAG,
            "Call phase=${lastCall.phase} id=${lastCall.callId} chat=${lastCall.chatId} " +
                "outgoing=${lastCall.outgoing} video=${lastCall.isVideo} muted=${lastCall.muted}"
        )
        broadcastCallState()
        val key = listOf(
            lastCall.phase,
            lastCall.callId,
            lastCall.chatId,
            lastCall.peerName,
            lastCall.muted.toString(),
            lastCall.error
        ).joinToString("|")
        if (key != callNotificationKey) {
            callNotificationKey = key
            updateCallNotification()
        }
    }

    private fun broadcastCallFailure(error: String, chatId: String = "") {
        val phase = if (lastCall.isInProgress) lastCall.phase else "failed"
        applyCallState(
            lastCall.copy(
                phase = phase,
                chatId = chatId.ifBlank { lastCall.chatId },
                error = error
            )
        )
    }

    private fun broadcastCallState() {
        clients.forEach { sendCallStateTo(it) }
    }

    private fun sendCallStateTo(client: Messenger) {
        val call = lastCall
        val msg = Message.obtain(null, EngineIpc.MSG_CALL_STATE)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CALL_PHASE, call.phase)
            putBoolean(EngineIpc.KEY_CALL_AVAILABLE, call.available)
            putString(EngineIpc.KEY_CALL_REASON, call.reason)
            putString(EngineIpc.KEY_CALL_ID, call.callId)
            putString(EngineIpc.KEY_CHAT_ID, call.chatId)
            putString(EngineIpc.KEY_CALL_PEER_NAME, call.peerName)
            putBoolean(EngineIpc.KEY_CALL_VIDEO, call.isVideo)
            putBoolean(EngineIpc.KEY_CALL_OUTGOING, call.outgoing)
            putBoolean(EngineIpc.KEY_CALL_MUTED, call.muted)
            putLong(EngineIpc.KEY_CALL_CONNECTED_AT, call.connectedAt)
            putString(EngineIpc.KEY_CALL_ERROR, call.error)
        }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping call-state client: ${e.message}")
        }
    }

    private fun updateCallNotification() {
        val call = lastCall
        if (!call.isRinging && !call.isInProgress) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                callForegroundHandler.post(::updateCallForegroundType)
            } else {
                getSystemService(NotificationManager::class.java)
                    .cancel(WaviConstants.CALLS_NOTIFICATION_ID)
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            callForegroundHandler.post(::updateCallForegroundType)
        } else {
            Log.i(TAG, "Posting call notification phase=${call.phase}")
            getSystemService(NotificationManager::class.java)
                .notify(
                    WaviConstants.CALLS_NOTIFICATION_ID,
                    buildCallNotification(call, silent = !callNotificationsEnabled)
                )
        }
    }

    private fun buildCallNotification(
        call: CallStateInfo,
        silent: Boolean = false
    ): Notification {
        val title = call.peerName.ifBlank { call.chatId.ifBlank { "WhatsApp call" } }
        val person = Person.Builder()
            .setName(title)
            .setImportant(true)
            .build()
        val open = callPendingIntent(WaviConstants.CALL_ACTION_OPEN, call, 100)
        val channel = if (silent) {
            WaviConstants.ENGINE_NOTIFICATION_CHANNEL
        } else {
            WaviConstants.CALLS_NOTIFICATION_CHANNEL
        }
        val builder = NotificationCompat.Builder(this, channel)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(callText(call))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(open)

        if (call.isRinging) {
            if (!silent) builder.setFullScreenIntent(open, true)
            builder.setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    person,
                    callPendingIntent(WaviConstants.CALL_ACTION_REJECT, call, 101),
                    callPendingIntent(WaviConstants.CALL_ACTION_ACCEPT, call, 102)
                )
            )
        } else {
            builder.setStyle(
                NotificationCompat.CallStyle.forOngoingCall(
                    person,
                    callPendingIntent(WaviConstants.CALL_ACTION_END, call, 103)
                )
            )
        }
        return builder.build()
    }

    private fun callText(call: CallStateInfo): String {
        val kind = if (call.isVideo) "Video call" else "Voice call"
        return when (call.phase) {
            "incoming" -> "Incoming $kind"
            "outgoing" -> "Calling"
            "connecting" -> "Connecting"
            "active" -> if (call.muted) "In call - muted" else "In call"
            else -> kind
        }
    }

    private fun callPendingIntent(
        action: String,
        call: CallStateInfo,
        requestCode: Int
    ): PendingIntent {
        if (action == WaviConstants.CALL_ACTION_OPEN ||
            action == WaviConstants.CALL_ACTION_ACCEPT
        ) {
            val activityIntent = Intent()
                .setClassName(packageName, "com.ahamviraj.whatsapp.CallActivity")
                .apply {
                    this.action = "com.ahamviraj.whatsapp.call.$action"
                    putExtra(WaviConstants.EXTRA_CALL_ACTION, action)
                    putExtra(WaviConstants.EXTRA_CALL_ID, call.callId)
                    putExtra(WaviConstants.EXTRA_CALL_CHAT_ID, call.chatId)
                    putExtra(WaviConstants.EXTRA_CALL_PEER_NAME, call.peerName)
                    putExtra(WaviConstants.EXTRA_CALL_VIDEO, call.isVideo)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
            return PendingIntent.getActivity(
                this,
                requestCode,
                activityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val actionIntent = Intent(this, EngineService::class.java).apply {
            this.action = "com.ahamviraj.whatsapp.call.$action"
            putExtra(WaviConstants.EXTRA_CALL_ACTION, action)
            putExtra(WaviConstants.EXTRA_CALL_ID, call.callId)
            putExtra(WaviConstants.EXTRA_CALL_CHAT_ID, call.chatId)
            putExtra(WaviConstants.EXTRA_CALL_PEER_NAME, call.peerName)
            putExtra(WaviConstants.EXTRA_CALL_VIDEO, call.isVideo)
        }
        return PendingIntent.getService(
            this,
            requestCode,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun resetCallState() {
        lastCall = CallStateInfo()
        callNotificationKey = ""
        getSystemService(NotificationManager::class.java)
            .cancel(WaviConstants.CALLS_NOTIFICATION_ID)
        broadcastCallState()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            callForegroundHandler.post(::updateCallForegroundType)
        }
    }

    private suspend fun notifyMessageIfNeeded(message: MessageEntity) {
        if (message.fromMe) return
        if (!storeReady || appVisible) return
        if (!activeChatId.isNullOrBlank() && activeChatId == message.chatId) return
        if (message.chatId == "status@broadcast" || message.chatId.endsWith("@broadcast")) return
        if (notificationsEnabledAt <= 0L) return
        if (message.timestamp > 0 && message.timestamp < notificationsEnabledAt) return
        if (!isNotifiableType(message.type)) return
        if (!messageNotificationsEnabled) return
        if (!rememberNotified(message.id)) return

        val chat = runCatching { db.chatDao().get(message.chatId) }.getOrNull()
        val title = chat?.name?.takeIf { it.isNotBlank() } ?: "WhatsApp"
        val body = notificationBody(message)
        val whenMillis = (message.timestamp.takeIf { it > 0 }
            ?: (System.currentTimeMillis() / 1000)) * 1000

        val notification = NotificationCompat.Builder(
            this,
            WaviConstants.MESSAGES_NOTIFICATION_CHANNEL
        )
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setWhen(whenMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(WaviConstants.MESSAGES_NOTIFICATION_GROUP)
            .setContentIntent(messagePendingIntent(message.chatId))
            .build()

        getSystemService(NotificationManager::class.java)
            .notify(notificationId(message.chatId), notification)
    }

    private fun rememberNotified(messageId: String): Boolean {
        synchronized(notifiedMessageIds) {
            if (!notifiedMessageIds.add(messageId)) return false
            if (notifiedMessageIds.size > MAX_NOTIFIED_IDS) {
                val iterator = notifiedMessageIds.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                }
            }
        }
        return true
    }

    private fun isNotifiableType(type: String): Boolean = when (type) {
        "e2e_notification", "notification", "gp2", "call_log", "revoked", "protocol" -> false
        else -> true
    }

    private fun notificationPreview(type: String): String = when (type) {
        "image" -> "Photo"
        "video" -> "Video"
        "ptt" -> "Voice message"
        "audio" -> "Audio"
        "document" -> "Document"
        "sticker" -> "Sticker"
        "location" -> "Location"
        "vcard" -> "Contact"
        else -> "New message"
    }

    private fun notificationBody(message: MessageEntity): String {
        val preview = notificationPreview(message.type)
        val body = message.body.trim()
        if (body.isBlank()) return preview
        if (body.length > MAX_NOTIFICATION_BODY_LENGTH) return preview
        if (message.type != "chat" && message.type != "text" && body.length > 80) {
            return preview
        }
        return body
    }

    private fun messagePendingIntent(chatId: String): PendingIntent {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent().setClassName(packageName, "com.ahamviraj.whatsapp.MainActivity")
        launch.putExtra(WaviConstants.EXTRA_OPEN_CHAT_ID, chatId)
        launch.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        return PendingIntent.getActivity(
            this,
            notificationId(chatId),
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelMessageNotification(chatId: String) {
        getSystemService(NotificationManager::class.java).cancel(notificationId(chatId))
    }

    private fun notificationId(chatId: String): Int =
        WaviConstants.MESSAGES_NOTIFICATION_ID_BASE +
            (chatId.hashCode() and 0x7fffffff) % 10_000

    private fun broadcastState() {
        clients.forEach { sendStateTo(it) }
    }

    private fun broadcastQr() {
        clients.forEach { sendQrTo(it) }
    }

    private fun sendStateTo(client: Messenger) {
        val msg = Message.obtain(null, EngineIpc.MSG_STATE)
        msg.data = Bundle().apply { putString(EngineIpc.KEY_STATE, lastState) }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping state client: ${e.message}")
        }
    }

    private fun sendQrTo(client: Messenger) {
        val msg = Message.obtain(null, EngineIpc.MSG_QR)
        msg.data = Bundle().apply { putString(EngineIpc.KEY_QR, lastQr) }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping QR client: ${e.message}")
        }
    }

    private fun stopEngine() {
        engine.stop()
        lastQr = null
        lastState = "stopped"
        lastEvent = "stopped"
        lastEventAt = System.currentTimeMillis()
        storeReady = false
        appVisible = false
        activeChatId = null
        notificationsEnabledAt = 0L
        lastChatCount = 0
        logoutPending = false
        callForegroundHandler.removeCallbacks(logoutTimeoutRunnable)
        lastMessageCount = 0
        mediaTransfers.values.forEach(::discardTransfer)
        mediaTransfers.clear()
        synchronized(notifiedMessageIds) { notifiedMessageIds.clear() }
        resetCallState()
        broadcastState()
        broadcastQr()
        broadcastStats()
        stopForeground(Service.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startAsForeground() {
        val notification = buildNotification(lastState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                WaviConstants.ENGINE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(WaviConstants.ENGINE_NOTIFICATION_ID, notification)
        }
    }

    private fun updateCallForegroundType() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val hasCall = lastCall.isInProgress
        val usesMicrophone = hasCall && lastCall.phase != "incoming"
        val microphoneAllowed = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val type = if (usesMicrophone && microphoneAllowed) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        val notificationId = if (hasCall) {
            WaviConstants.CALLS_NOTIFICATION_ID
        } else {
            WaviConstants.ENGINE_NOTIFICATION_ID
        }
        val notification = if (hasCall) {
            buildCallNotification(lastCall, silent = !callNotificationsEnabled)
        } else {
            buildNotification(lastState)
        }
        try {
            startForeground(notificationId, notification, type)
            getSystemService(NotificationManager::class.java).cancel(
                if (hasCall) {
                    WaviConstants.ENGINE_NOTIFICATION_ID
                } else {
                    WaviConstants.CALLS_NOTIFICATION_ID
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Could not update foreground service type", t)
            try {
                startForeground(
                    notificationId,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } catch (fallback: Throwable) {
                Log.w(TAG, "Foreground fallback failed", fallback)
            }
        }
    }

    private fun buildNotification(state: String): Notification =
        NotificationCompat.Builder(this, WaviConstants.ENGINE_NOTIFICATION_CHANNEL)
            .setContentTitle("Whats Vi engine")
            .setContentText(state)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WaviConstants.ENGINE_NOTIFICATION_CHANNEL,
                "Engine status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background sync engine"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            createMessageChannel()
            createCallChannel()
        }
    }

    private fun createCallChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WaviConstants.CALLS_NOTIFICATION_CHANNEL,
                "Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming and ongoing WhatsApp calls"
                enableVibration(true)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createMessageChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WaviConstants.MESSAGES_NOTIFICATION_CHANNEL,
                "Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "New WhatsApp messages"
                enableVibration(true)
                setShowBadge(true)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (!HOLD_WAKE_LOCK) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Wavi::Engine").apply {
            setReferenceCounted(false)
            acquire()
        }
        Log.i(TAG, "Partial wake lock acquired")
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    override fun onDestroy() {
        Log.i(TAG, "EngineService destroyed")
        if (EngineProcess.service === this) {
            EngineProcess.service = null
        }
        engine.stop()
        clearPendingEnd()
        releaseWakeLock()
        clients.clear()
        lastQr = null
        getSystemService(NotificationManager::class.java)
            .cancel(WaviConstants.CALLS_NOTIFICATION_ID)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    private data class MediaTransfer(
        val messageId: String,
        val requestId: String,
        val mimeType: String,
        val tempFile: File,
        val maxBytes: Long,
        var bytes: Long = 0L
    )

    private companion object {
        const val TAG = "EngineService"
        const val MEDIA_CACHE_DIR = "media"
        const val MAX_MEDIA_BYTES = 64L * 1024L * 1024L
        const val MAX_OUTGOING_MEDIA_BYTES = 100L * 1024L * 1024L

        /**
         * Keeps the CPU awake so the page's timers and WebSocket keep-alive keep
         * firing while the screen is off. This is a battery trade-off; it will
         * become a user-facing setting in a later milestone.
         */
        const val HOLD_WAKE_LOCK = true

        const val MAX_ERROR_LENGTH = 200
        const val MAX_NOTIFIED_IDS = 256
        const val MAX_NOTIFICATION_BODY_LENGTH = 240
        const val PENDING_END_RETRY_MS = 1200L
        const val PENDING_END_TIMEOUT_MS = 12000L
        const val LOGOUT_TIMEOUT_MS = 15000L
    }
}
