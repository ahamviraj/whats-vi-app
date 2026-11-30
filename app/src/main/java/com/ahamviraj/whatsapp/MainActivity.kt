package com.ahamviraj.whatsapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.ahamviraj.whatsapp.client.EngineClient
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.WhatsViApp
import com.ahamviraj.whatsapp.ui.theme.WhatsViTheme

class MainActivity : ComponentActivity() {

    private lateinit var engineClient: EngineClient
    private lateinit var chatRepository: ChatRepository

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Result is not acted on yet; the engine notification is low priority. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engineClient = EngineClient(applicationContext)
        chatRepository = ChatRepository(applicationContext)
        requestNotificationPermissionIfNeeded()
        setContent {
            val engineState by engineClient.state.collectAsState()
            WhatsViTheme {
                WhatsViApp(
                    engineState = engineState,
                    chatRepository = chatRepository,
                    sendResults = engineClient.sendResults,
                    onStartEngine = ::startEngine,
                    onStopEngine = ::stopEngine,
                    onSyncNow = ::syncNow,
                    onSyncChat = ::syncChat,
                    onSendText = engineClient::sendText
                )
            }
        }

        if (savedInstanceState == null &&
            intent?.getBooleanExtra(EXTRA_AUTOSTART, false) == true
        ) {
            startEngine()
        }
    }

    override fun onStart() {
        super.onStart()
        engineClient.bind()
    }

    override fun onStop() {
        engineClient.unbind()
        super.onStop()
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
