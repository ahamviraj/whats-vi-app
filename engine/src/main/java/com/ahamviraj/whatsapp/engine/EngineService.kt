package com.ahamviraj.whatsapp.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import android.util.Log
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
    private val db by lazy { WaviDatabase.get(applicationContext) }

    @Volatile
    private var storeReady = false

    @Volatile
    private var lastChatCount = 0

    @Volatile
    private var lastMessageCount = 0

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
        Log.i(TAG, "state=$state")
        if (state == "loading" || state == "page-started" || state == "renderer-gone") {
            storeReady = false
            broadcastStats()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                .notify(WaviConstants.ENGINE_NOTIFICATION_ID, buildNotification(state))
        }
        broadcastState()
    }

    private fun onEngineQr(qr: String?) {
        lastQr = qr
        Log.i(TAG, if (qr == null) "QR cleared" else "QR available (length=${qr.length})")
        broadcastQr()
    }

    private fun onStoreEvent(json: String) {
        serviceScope.launch {
            try {
                val obj = JSONObject(json)
                when (obj.optString("type")) {
                    "store-ready" -> {
                        storeReady = true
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
                        val message = obj.optJSONObject("data")?.toMessageEntity()
                        if (message != null) {
                            db.messageDao().upsert(message)
                            WaviContentProvider.notifyMessages(applicationContext, message.chatId)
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
                    "error" -> Log.w(TAG, "Store error: ${obj.optString("error")}")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to handle store event", t)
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
            updatedAt = now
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
        storeReady = false
        lastChatCount = 0
        lastMessageCount = 0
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

    private companion object {
        const val TAG = "EngineService"

        /**
         * Keeps the CPU awake so the page's timers and WebSocket keep-alive keep
         * firing while the screen is off. This is a battery trade-off; it will
         * become a user-facing setting in a later milestone.
         */
        const val HOLD_WAKE_LOCK = true
    }
}
