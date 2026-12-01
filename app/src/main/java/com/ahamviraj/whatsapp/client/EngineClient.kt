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
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.engine.EngineService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
                            messageId = data.getString(EngineIpc.KEY_MESSAGE_ID).orEmpty()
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
                            error = data.getString(EngineIpc.KEY_ERROR).orEmpty()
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

    fun downloadMedia(chatId: String, messageId: String): Boolean {
        val messenger = serviceMessenger ?: return false
        val msg = Message.obtain(null, EngineIpc.MSG_DOWNLOAD_MEDIA)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_MESSAGE_ID, messageId)
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Media download failed", e)
            false
        }
    }

    fun sendText(chatId: String, text: String): Boolean {
        val messenger = serviceMessenger ?: return false
        val msg = Message.obtain(null, EngineIpc.MSG_SEND_TEXT)
        msg.data = Bundle().apply {
            putString(EngineIpc.KEY_CHAT_ID, chatId)
            putString(EngineIpc.KEY_TEXT, text)
        }
        return try {
            messenger.send(msg)
            true
        } catch (e: RemoteException) {
            Log.w(TAG, "Send failed", e)
            false
        }
    }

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
