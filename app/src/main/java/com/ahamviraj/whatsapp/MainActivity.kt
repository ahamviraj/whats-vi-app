package com.ahamviraj.whatsapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ahamviraj.whatsapp.client.EngineClient
import com.ahamviraj.whatsapp.core.WaviConstants
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.WhatsViApp
import com.ahamviraj.whatsapp.ui.theme.WhatsViTheme

class MainActivity : ComponentActivity() {

    private lateinit var engineClient: EngineClient
    private lateinit var chatRepository: ChatRepository

    private val openChatId = mutableStateOf<String?>(null)
    private val notificationsAllowed = mutableStateOf(false)
    private var activeChatId: String? = null

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notificationsAllowed.value =
            NotificationManagerCompat.from(this).areNotificationsEnabled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engineClient = EngineClient(applicationContext)
        chatRepository = ChatRepository(applicationContext)
        requestNotificationPermissionIfNeeded()
        if (savedInstanceState == null) {
            openChatId.value = intent?.getStringExtra(WaviConstants.EXTRA_OPEN_CHAT_ID)
        }
        setContent {
            val engineState by engineClient.state.collectAsState()
            WhatsViTheme {
                WhatsViApp(
                    engineState = engineState,
                    chatRepository = chatRepository,
                    sendResults = engineClient.sendResults,
                    mediaResults = engineClient.mediaResults,
                    notificationsAllowed = notificationsAllowed.value,
                    openChatId = openChatId.value,
                    onOpenChatConsumed = { openChatId.value = null },
                    onActiveChatChanged = ::onActiveChatChanged,
                    onOpenNotificationSettings = ::openNotificationSettings,
                    onStartEngine = ::startEngine,
                    onStopEngine = ::stopEngine,
                    onSyncNow = ::syncNow,
                    onSyncChat = ::syncChat,
                    onSendText = engineClient::sendText,
                    onDownloadMedia = engineClient::downloadMedia
                )
            }
        }

        if (savedInstanceState == null) {
            when {
                openChatId.value != null -> engineClient.start()
                intent?.getBooleanExtra(EXTRA_AUTOSTART, false) == true -> startEngine()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        engineClient.bind()
        engineClient.setAppVisible(true)
        engineClient.setActiveChat(activeChatId)
    }

    override fun onResume() {
        super.onResume()
        notificationsAllowed.value =
            NotificationManagerCompat.from(this).areNotificationsEnabled()
    }

    override fun onStop() {
        engineClient.setActiveChat(null)
        engineClient.setAppVisible(false)
        engineClient.unbind()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(WaviConstants.EXTRA_OPEN_CHAT_ID)
            ?.takeIf { it.isNotBlank() }
            ?.let { openChatId.value = it }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun onActiveChatChanged(chatId: String?) {
        activeChatId = chatId
        engineClient.setActiveChat(chatId)
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        startActivity(intent)
    }

    private fun startEngine() {
        engineClient.start()
        Toast.makeText(this, "Engine starting…", Toast.LENGTH_SHORT).show()
    }

    private fun stopEngine() {
        engineClient.stop()
        Toast.makeText(this, "Engine stopped", Toast.LENGTH_SHORT).show()
    }

    private fun syncNow() {
        engineClient.syncNow()
        Toast.makeText(this, "Sync requested", Toast.LENGTH_SHORT).show()
    }

    private fun syncChat(chatId: String) {
        engineClient.syncChat(chatId)
    }

    companion object {
        const val EXTRA_AUTOSTART = "autostart"
    }
}
