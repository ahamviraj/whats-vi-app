package com.ahamviraj.whatsapp.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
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
import com.ahamviraj.whatsapp.core.WaviConstants
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.WaviDatabase
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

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

    private val notifiedMessageIds = LinkedHashSet<String>()

    private val mediaTransfers = ConcurrentHashMap<String, MediaTransfer>()

    private val clients = CopyOnWriteArrayList<Messenger>()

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
                    when {
                        chatId.isBlank() || text.isBlank() ->
                            broadcastSendResult(chatId, false, "invalid message", "")
                        !storeReady ->
                            broadcastSendResult(chatId, false, "engine not ready", "")
                        !engine.sendText(chatId, text) ->
                            broadcastSendResult(chatId, false, "engine unavailable", "")
                    }
                }
                EngineIpc.MSG_DOWNLOAD_MEDIA -> {
                    val chatId = msg.data.getString(EngineIpc.KEY_CHAT_ID).orEmpty()
                    val messageId = msg.data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty()
                    when {
                        chatId.isBlank() || messageId.isBlank() ->
                            broadcastMediaResult(messageId, false, error = "invalid media")
                        !storeReady ->
                            broadcastMediaResult(messageId, false, error = "engine not ready")
                        !engine.downloadMedia(chatId, messageId) ->
                            broadcastMediaResult(messageId, false, error = "engine unavailable")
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
                    activeChatId?.let(::cancelMessageNotification)
                    broadcastStats()
                }
                EngineIpc.MSG_SUBSCRIBE -> {
                    msg.replyTo?.let { client ->
                        if (!clients.contains(client)) clients.add(client)
                        Log.i(TAG, "Client subscribed (count=${clients.size})")
                        sendStateTo(client)
                        sendQrTo(client)
                        sendStatsTo(client)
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

        engine = WebViewEngine(
            applicationContext,
            ::onEngineState,
            ::onEngineQr,
            ::onStoreEvent
        )
        acquireWakeLock()
        Log.i(TAG, "EngineService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (lastState == "stopped" || lastState == "starting") {
            lastState = "starting"
            broadcastState()
        }
        startAsForeground()
        engine.start()
        return START_STICKY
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
            storeReady = false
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
                        publishStats()
                    }
                    "chats" -> {
                        val chats = parseChats(obj.optJSONArray("data"))
                        if (chats.isNotEmpty()) {
                            db.chatDao().upsertAll(chats)
                            WaviContentProvider.notifyChats(applicationContext)
                        }
                        Log.i(TAG, "Chats snapshot: ${chats.size}")
                        publishStats()
                    }
                    "message" -> {
                        val event = obj.optString("event", "add")
                        val message = obj.optJSONObject("data")?.toMessageEntity()
                        if (message != null) {
                            db.messageDao().upsert(message)
                            WaviContentProvider.notifyMessages(applicationContext, message.chatId)
                            if (event == "add") {
                                notifyMessageIfNeeded(message)
                            }
                            publishStats()
                        }
                    }
                    "messages" -> {
                        val messages = parseMessages(obj.optJSONArray("data"))
                        if (messages.isNotEmpty()) {
                            db.messageDao().upsertAll(messages)
                            messages.firstOrNull()?.chatId?.let {
                                WaviContentProvider.notifyMessages(applicationContext, it)
                            }
                        }
                        publishStats()
                    }
                    "send-result" -> {
                        val chatId = obj.optString("chatId")
                        val ok = obj.optBoolean("ok")
                        val error = obj.optString("error")
                        val messageId = obj.optString("messageId")
                        Log.i(
                            TAG,
                            "Send result chat=$chatId ok=$ok" +
                                if (ok) "" else " error=$error"
                        )
                        broadcastSendResult(chatId, ok, error, messageId)
                    }
                    "media-start" -> {
                        val messageId = obj.optString("messageId")
                        val size = obj.optLong("size")
                        if (messageId.isNotBlank()) {
                            if (size > MAX_MEDIA_BYTES) {
                                broadcastMediaResult(
                                    messageId,
                                    false,
                                    error = "Media too large"
                                )
                            } else {
                                mediaTransfers[messageId] = MediaTransfer(
                                    mimeType = obj.optString("mimeType"),
                                    data = StringBuilder()
                                )
                            }
                        }
                    }
                    "media-chunk" -> {
                        val messageId = obj.optString("messageId")
                        val chunk = obj.optString("data")
                        mediaTransfers[messageId]?.data?.append(chunk)
                    }
                    "media-end" -> {
                        val messageId = obj.optString("messageId")
                        val transfer = mediaTransfers.remove(messageId)
                        if (transfer != null) {
                            finishMediaDownload(messageId, transfer)
                        }
                    }
                    "media-error" -> {
                        val messageId = obj.optString("messageId")
                        mediaTransfers.remove(messageId)
                        broadcastMediaResult(
                            messageId,
                            false,
                            error = obj.optString("error").ifBlank { "Media download failed" }
                        )
                    }
                    "error" -> {
                        lastError = obj.optString("error").take(MAX_ERROR_LENGTH)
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
        }
        try {
            client.send(msg)
        } catch (e: RemoteException) {
            clients.remove(client)
            Log.w(TAG, "Dropping stats client: ${e.message}")
        }
    }

    private fun broadcastSendResult(chatId: String, ok: Boolean, error: String, messageId: String) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_SEND_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_CHAT_ID, chatId)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_ERROR, error)
                putString(EngineIpc.KEY_MESSAGE_ID, messageId)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping send-result client: ${e.message}")
            }
        }
    }

    private fun finishMediaDownload(messageId: String, transfer: MediaTransfer) {
        try {
            val bytes = Base64.decode(transfer.data.toString(), Base64.DEFAULT)
            if (bytes.isEmpty()) {
                Log.w(TAG, "Empty media id=$messageId")
                broadcastMediaResult(messageId, false, error = "Media download failed")
                return
            }
            if (bytes.size > MAX_MEDIA_BYTES) {
                broadcastMediaResult(messageId, false, error = "Media too large")
                return
            }
            val dir = File(cacheDir, MEDIA_CACHE_DIR).apply { mkdirs() }
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(transfer.mimeType.substringBefore(';'))
                ?: "bin"
            val file = File(dir, "${safeFileName(messageId)}.$extension")
            file.writeBytes(bytes)
            Log.i(TAG, "Media saved id=$messageId bytes=${bytes.size}")
            broadcastMediaResult(
                messageId,
                true,
                path = file.absolutePath,
                mimeType = transfer.mimeType
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to save media", t)
            broadcastMediaResult(messageId, false, error = "Could not save media")
        }
    }

    private fun broadcastMediaResult(
        messageId: String,
        ok: Boolean,
        path: String = "",
        mimeType: String = "",
        error: String = ""
    ) {
        clients.forEach { client ->
            val msg = Message.obtain(null, EngineIpc.MSG_MEDIA_RESULT)
            msg.data = Bundle().apply {
                putString(EngineIpc.KEY_MESSAGE_ID, messageId)
                putBoolean(EngineIpc.KEY_OK, ok)
                putString(EngineIpc.KEY_MEDIA_PATH, path)
                putString(EngineIpc.KEY_MIME_TYPE, mimeType)
                putString(EngineIpc.KEY_ERROR, error)
            }
            try {
                client.send(msg)
            } catch (e: RemoteException) {
                clients.remove(client)
                Log.w(TAG, "Dropping media-result client: ${e.message}")
            }
        }
    }

    private fun safeFileName(messageId: String): String =
        messageId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)

    private suspend fun notifyMessageIfNeeded(message: MessageEntity) {
        if (message.fromMe) return
        if (!storeReady || appVisible) return
        if (!activeChatId.isNullOrBlank() && activeChatId == message.chatId) return
        if (message.chatId == "status@broadcast" || message.chatId.endsWith("@broadcast")) return
        if (notificationsEnabledAt <= 0L) return
        if (message.timestamp > 0 && message.timestamp < notificationsEnabledAt) return
        if (!isNotifiableType(message.type)) return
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

    private fun parseChats(array: JSONArray?): List<ChatEntity> {
        if (array == null) return emptyList()
        val now = System.currentTimeMillis()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    ChatEntity(
                        id = id,
                        name = o.optString("name"),
                        isGroup = o.optBoolean("isGroup"),
                        unreadCount = o.optInt("unreadCount"),
                        timestamp = o.optLong("timestamp"),
                        archived = o.optBoolean("archived"),
                        pinned = o.optBoolean("pinned"),
                        lastMessageText = o.optString("lastMessageText"),
                        lastMessageTimestamp = o.optLong("lastMessageTimestamp"),
                        lastMessageFromMe = o.optBoolean("lastMessageFromMe"),
                        updatedAt = now
                    )
                )
            }
        }
    }

    private fun parseMessages(array: JSONArray?): List<MessageEntity> {
        if (array == null) return emptyList()
        val now = System.currentTimeMillis()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                add(o.toMessageEntity(now) ?: continue)
            }
        }
    }

    private fun JSONObject.toMessageEntity(now: Long = System.currentTimeMillis()): MessageEntity? {
        val id = optString("id")
        val chatId = optString("chatId")
        if (id.isBlank() || chatId.isBlank()) return null
        return MessageEntity(
            id = id,
            chatId = chatId,
            fromMe = optBoolean("fromMe"),
            timestamp = optLong("timestamp"),
            type = optString("type", "unknown"),
            body = optString("body"),
            senderId = optString("senderId"),
            isForwarded = optBoolean("isForwarded"),
            ack = optInt("ack"),
            updatedAt = now,
            caption = optString("caption"),
            thumbnail = optString("thumbnail"),
            mimeType = optString("mimeType"),
            mediaWidth = optInt("mediaWidth"),
            mediaHeight = optInt("mediaHeight"),
            mediaDuration = optInt("mediaDuration"),
            fileName = optString("fileName"),
            mediaSize = optLong("mediaSize")
        )
    }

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
        lastMessageCount = 0
        synchronized(notifiedMessageIds) { notifiedMessageIds.clear() }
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
        engine.stop()
        releaseWakeLock()
        clients.clear()
        lastQr = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    private data class MediaTransfer(
        val mimeType: String,
        val data: StringBuilder
    )

    private companion object {
        const val TAG = "EngineService"
        const val MEDIA_CACHE_DIR = "media"
        const val MAX_MEDIA_BYTES = 12L * 1024L * 1024L

        /**
         * Keeps the CPU awake so the page's timers and WebSocket keep-alive keep
         * firing while the screen is off. This is a battery trade-off; it will
         * become a user-facing setting in a later milestone.
         */
        const val HOLD_WAKE_LOCK = true

        const val MAX_ERROR_LENGTH = 200
        const val MAX_NOTIFIED_IDS = 256
        const val MAX_NOTIFICATION_BODY_LENGTH = 240
    }
}
