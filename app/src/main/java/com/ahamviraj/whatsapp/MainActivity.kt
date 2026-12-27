package com.ahamviraj.whatsapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import com.ahamviraj.whatsapp.ui.theme.currentTheme
import com.ahamviraj.whatsapp.ui.theme.loadTheme
import com.ahamviraj.whatsapp.ui.theme.selectTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var engineClient: EngineClient
    private lateinit var chatRepository: ChatRepository

    private val openChatId = mutableStateOf<String?>(null)
    private val notificationsAllowed = mutableStateOf(false)
    private val online = mutableStateOf(true)
    private var activeChatId: String? = null
    private var pendingProfilePhotoPath: String? = null
    private var profilePhotoAttempts = 0
    private val profilePhotoHandler = Handler(Looper.getMainLooper())
    private val profilePhotoSendRunnable = object : Runnable {
        override fun run() {
            val path = pendingProfilePhotoPath ?: return
            if (engineClient.updateProfilePhoto(path)) {
                pendingProfilePhotoPath = null
                profilePhotoAttempts = 0
            } else if (++profilePhotoAttempts < 25) {
                profilePhotoHandler.postDelayed(this, 400)
            } else {
                pendingProfilePhotoPath = null
                profilePhotoAttempts = 0
                Toast.makeText(
                    this@MainActivity,
                    "Engine unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    private var groupPhotoTargetChatId: String? = null
    private var pendingGroupPhotoChatId: String? = null
    private var pendingGroupPhotoPath: String? = null
    private var groupPhotoAttempts = 0
    private val groupPhotoHandler = Handler(Looper.getMainLooper())
    private val groupPhotoSendRunnable = object : Runnable {
        override fun run() {
            val path = pendingGroupPhotoPath ?: return
            val chatId = pendingGroupPhotoChatId ?: return
            if (engineClient.setGroupPhoto(chatId, path) != null) {
                pendingGroupPhotoPath = null
                pendingGroupPhotoChatId = null
                groupPhotoAttempts = 0
            } else if (++groupPhotoAttempts < 25) {
                groupPhotoHandler.postDelayed(this, 400)
            } else {
                pendingGroupPhotoPath = null
                pendingGroupPhotoChatId = null
                groupPhotoAttempts = 0
                Toast.makeText(
                    this@MainActivity,
                    "Engine unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val connectivityManager by lazy {
        getSystemService(ConnectivityManager::class.java)
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            online.value = hasInternet()
        }

        override fun onLost(network: Network) {
            online.value = hasInternet()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            online.value = networkCapabilities.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET
            )
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notificationsAllowed.value =
            NotificationManagerCompat.from(this).areNotificationsEnabled()
    }

    private val profilePhotoPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        handleProfilePhotoResult(uri)
    }

    private val groupPhotoPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        handleGroupPhotoResult(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engineClient = EngineClient(applicationContext)
        chatRepository = ChatRepository(applicationContext)
        loadTheme(applicationContext)
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        online.value = hasInternet()
        requestNotificationPermissionIfNeeded()
        if (savedInstanceState == null) {
            openChatId.value = intent?.getStringExtra(WaviConstants.EXTRA_OPEN_CHAT_ID)
        }
        setContent {
            val engineState by engineClient.state.collectAsState()
            val theme = currentTheme
            WhatsViTheme {
                WhatsViApp(
                    engineState = engineState,
                    chatRepository = chatRepository,
                    sendResults = engineClient.sendResults,
                    mediaResults = engineClient.mediaResults,
                    messageActionResults = engineClient.messageActionResults,
                    profileUpdateResults = engineClient.profileUpdateResults,
                    logoutResults = engineClient.logoutResults,
                    chatDetails = engineClient.chatDetails,
                    chatActionResults = engineClient.chatActionResults,
                    startChatResults = engineClient.startChatResults,
                    onRequestChatDetail = { chatId ->
                        engineClient.requestChatDetail(chatId) != null
                    },
                    onChatAction = { chatId, action, memberIds, subject, description ->
                        engineClient.chatAction(
                            chatId,
                            action,
                            memberIds,
                            subject,
                            description
                        ) != null
                    },
                    onStartChat = { phone, mode ->
                        engineClient.startChat(phone, mode)
                    },
                    onCreateGroup = { subject, memberIds ->
                        engineClient.createGroup(subject, memberIds)
                    },
                    onPickGroupPhoto = { chatId ->
                        groupPhotoTargetChatId = chatId
                        groupPhotoPicker.launch("image/*")
                    },
                    onRequestChatLists = engineClient::requestChatLists,
                    theme = theme,
                    notificationsAllowed = notificationsAllowed.value,
                    online = online.value,
                    openChatId = openChatId.value,
                    onOpenChatConsumed = { openChatId.value = null },
                    onActiveChatChanged = ::onActiveChatChanged,
                    onOpenNotificationSettings = ::openNotificationSettings,
                    onSetNotificationPrefs = engineClient::setNotificationPrefs,
                    onRequestProfile = engineClient::requestProfile,
                    onUpdateProfileName = { engineClient.updateProfileName(it) },
                    onUpdateProfileAbout = { about, emoji ->
                        engineClient.updateProfileAbout(about, emoji)
                    },
                    onPickProfilePhoto = { profilePhotoPicker.launch("image/*") },
                    onDeleteProfilePhoto = { engineClient.deleteProfilePhoto() },
                    onSelectTheme = { selectTheme(applicationContext, it) },
                    onLogout = { engineClient.logout() },
                    onStartEngine = ::startEngine,
                    onStopEngine = ::stopEngine,
                    onSyncNow = ::syncNow,
                    onOpenRawWeb = ::openRawWeb,
                    onSyncChat = ::syncChat,
                    onSendText = engineClient::sendText,
                    onForwardMessage = engineClient::forwardMessage,
                    onReactMessage = engineClient::reactToMessage,
                    onDeleteMessage = engineClient::deleteMessage,
                    onSendMedia = engineClient::sendMedia,
                    onDownloadMedia = engineClient::downloadMedia,
                    onStartCall = ::startCall
                )
            }
        }

        if (savedInstanceState == null) {
            engineClient.start()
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

    override fun onDestroy() {
        profilePhotoHandler.removeCallbacks(profilePhotoSendRunnable)
        groupPhotoHandler.removeCallbacks(groupPhotoSendRunnable)
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: IllegalArgumentException) {
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(WaviConstants.EXTRA_OPEN_CHAT_ID)
            ?.takeIf { it.isNotBlank() }
            ?.let { openChatId.value = it }
    }

    private fun hasInternet(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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

    private fun openRawWeb() {
        startActivity(Intent(this, RawWebActivity::class.java))
    }

    private fun handleProfilePhotoResult(uri: Uri?) {
        if (uri == null) return
        try {
            val dir = File(cacheDir, "profile_photo").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val mime = contentResolver.getType(uri).orEmpty()
            val extension = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("gif") -> "gif"
                else -> "jpg"
            }
            val file = File(dir, "avatar_${System.currentTimeMillis()}.$extension")
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read photo")
            input.use { source ->
                file.outputStream().use { target -> source.copyTo(target) }
            }
            if (file.length() <= 0L) {
                throw IllegalStateException("Selected photo is empty")
            }
            pendingProfilePhotoPath = file.absolutePath
            profilePhotoAttempts = 0
            profilePhotoHandler.removeCallbacks(profilePhotoSendRunnable)
            profilePhotoSendRunnable.run()
        } catch (t: Throwable) {
            Toast.makeText(
                this,
                t.message ?: "Unable to use that photo",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun handleGroupPhotoResult(uri: Uri?) {
        val chatId = groupPhotoTargetChatId
        groupPhotoTargetChatId = null
        if (uri == null || chatId.isNullOrBlank()) return
        try {
            val dir = File(cacheDir, "group_photo").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val mime = contentResolver.getType(uri).orEmpty()
            val extension = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("gif") -> "gif"
                else -> "jpg"
            }
            val file = File(dir, "group_${System.currentTimeMillis()}.$extension")
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read photo")
            input.use { source ->
                file.outputStream().use { target -> source.copyTo(target) }
            }
            if (file.length() <= 0L) {
                throw IllegalStateException("Selected photo is empty")
            }
            pendingGroupPhotoChatId = chatId
            pendingGroupPhotoPath = file.absolutePath
            groupPhotoAttempts = 0
            groupPhotoHandler.removeCallbacks(groupPhotoSendRunnable)
            groupPhotoSendRunnable.run()
        } catch (t: Throwable) {
            Toast.makeText(
                this,
                t.message ?: "Unable to use that photo",
                Toast.LENGTH_LONG
            ).show()
        }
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

    private fun startCall(chatId: String) {
        if (chatId.isBlank()) return
        val intent = Intent(this, CallActivity::class.java).apply {
            putExtra(WaviConstants.EXTRA_CALL_ACTION, WaviConstants.CALL_ACTION_START)
            putExtra(WaviConstants.EXTRA_CALL_CHAT_ID, chatId)
            putExtra(WaviConstants.EXTRA_CALL_VIDEO, false)
        }
        startActivity(intent)
    }

    companion object {
        const val EXTRA_AUTOSTART = "autostart"
    }
}
