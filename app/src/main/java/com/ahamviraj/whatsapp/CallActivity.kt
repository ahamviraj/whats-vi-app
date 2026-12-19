package com.ahamviraj.whatsapp

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ahamviraj.whatsapp.client.EngineClient
import com.ahamviraj.whatsapp.core.WaviConstants
import com.ahamviraj.whatsapp.core.ipc.CallStateInfo
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Night
import com.ahamviraj.whatsapp.ui.theme.NightSoft
import kotlinx.coroutines.delay

class CallActivity : ComponentActivity() {

    private lateinit var engineClient: EngineClient
    private lateinit var audioManager: AudioManager

    private var focusRequest: AudioFocusRequest? = null
    private var pendingMicAction: (() -> Unit)? = null
    private var pendingMicDenied: (() -> Unit)? = null

    private var callAction by mutableStateOf("")
    private var callChatId by mutableStateOf("")
    private var callVideo by mutableStateOf(false)
    private var callId by mutableStateOf("")
    private var callIntentVersion by mutableStateOf(0)
    private var acceptDispatched by mutableStateOf(false)

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingMicAction
        val denied = pendingMicDenied
        pendingMicAction = null
        pendingMicDenied = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(this, "Microphone permission is required", Toast.LENGTH_LONG).show()
            denied?.invoke()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engineClient = EngineClient(applicationContext)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        applyCallIntent(intent)
        if (callAction == WaviConstants.CALL_ACTION_START) {
            engineClient.start()
        }
        engineClient.bind()

        setContent {
            val engineState by engineClient.state.collectAsState()
            val call = engineState.call
            var startDispatched by rememberSaveable { mutableStateOf(false) }
            var sawCall by remember { mutableStateOf(false) }
            var speakerOn by remember { mutableStateOf(false) }

            LaunchedEffect(call.phase) {
                if (call.isInProgress) sawCall = true
                if (sawCall && call.phase in terminalPhases) {
                    delay(if (call.phase == "failed") 2500L else 1200L)
                    finish()
                }
            }

            LaunchedEffect(call.phase, sawCall) {
                if (!sawCall && call.phase == "failed") {
                    delay(5000L)
                    finish()
                }
            }

            LaunchedEffect(call.phase) {
                val inCall = call.isInProgress
                audioManager.mode = if (inCall) {
                    AudioManager.MODE_IN_COMMUNICATION
                } else {
                    AudioManager.MODE_NORMAL
                }
                if (inCall) {
                    requestAudioFocus()
                } else {
                    abandonAudioFocus()
                    audioManager.isSpeakerphoneOn = false
                    speakerOn = false
                }
            }

            LaunchedEffect(
                callAction,
                callChatId,
                callVideo,
                callIntentVersion,
                engineState.storeReady,
                call.available,
                call.phase,
                startDispatched
            ) {
                if (callAction != WaviConstants.CALL_ACTION_START || startDispatched) {
                    return@LaunchedEffect
                }
                if (!engineState.storeReady || !call.available || call.phase != "idle") {
                    return@LaunchedEffect
                }
                startDispatched = true
                requestMicrophone(
                    onGranted = {
                        if (!engineClient.startCall(callChatId, callVideo)) {
                            startDispatched = false
                        }
                    },
                    onDenied = { startDispatched = false }
                )
            }

            LaunchedEffect(
                callAction,
                callId,
                callIntentVersion,
                call.phase,
                call.callId
            ) {
                if (callAction != WaviConstants.CALL_ACTION_ACCEPT || acceptDispatched) {
                    return@LaunchedEffect
                }
                if (call.phase != "incoming") return@LaunchedEffect
                if (callId.isNotBlank() && call.callId != callId) {
                    return@LaunchedEffect
                }
                acceptDispatched = true
                requestMicrophone(
                    onGranted = {
                        if (!engineClient.acceptCall(call.callId.ifBlank { null })) {
                            acceptDispatched = false
                        }
                    },
                    onDenied = { acceptDispatched = false }
                )
            }

            CallScreen(
                call = call,
                preparing = callAction == WaviConstants.CALL_ACTION_START &&
                    !sawCall && call.phase == "idle" && call.error.isBlank() &&
                    call.available,
                storeReady = engineState.storeReady,
                speakerOn = speakerOn,
                onClose = { finish() },
                onAccept = {
                    requestMicrophone(onGranted = { engineClient.acceptCall(call.callId) })
                },
                onReject = { engineClient.rejectCall(call.callId) },
                onEnd = { engineClient.endCall(call.callId) },
                onMute = { engineClient.setCallMuted(!call.muted) },
                onSpeaker = {
                    speakerOn = !speakerOn
                    audioManager.isSpeakerphoneOn = speakerOn
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyCallIntent(intent)
        if (callAction == WaviConstants.CALL_ACTION_START) {
            engineClient.start()
        }
    }

    private fun applyCallIntent(intent: Intent?) {
        val action = intent?.getStringExtra(WaviConstants.EXTRA_CALL_ACTION).orEmpty()
        val chatId = intent?.getStringExtra(WaviConstants.EXTRA_CALL_CHAT_ID).orEmpty()
        val video = intent?.getBooleanExtra(WaviConstants.EXTRA_CALL_VIDEO, false) == true
        val nextCallId = intent?.getStringExtra(WaviConstants.EXTRA_CALL_ID).orEmpty()
        val actionChanged = action != callAction
        val callChanged = nextCallId != callId
        callAction = action
        callChatId = chatId
        callVideo = video
        callId = nextCallId
        callIntentVersion += 1
        if (action == WaviConstants.CALL_ACTION_ACCEPT && (actionChanged || callChanged)) {
            acceptDispatched = false
        }
    }

    private fun requestMicrophone(
        onGranted: () -> Unit,
        onDenied: (() -> Unit)? = null
    ) {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            onGranted()
            return
        }
        pendingMicAction = onGranted
        pendingMicDenied = onDenied
        micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun requestAudioFocus() {
        if (focusRequest != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .build()
        audioManager.requestAudioFocus(request)
        focusRequest = request
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    override fun onDestroy() {
        engineClient.unbind()
        abandonAudioFocus()
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false
        super.onDestroy()
    }

    private companion object {
        val terminalPhases = setOf("ended", "failed", "idle")
    }
}

@Composable
private fun CallScreen(
    call: CallStateInfo,
    preparing: Boolean,
    storeReady: Boolean,
    speakerOn: Boolean,
    onClose: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEnd: () -> Unit,
    onMute: () -> Unit,
    onSpeaker: () -> Unit
) {
    val elapsed by produceState(0L, call.phase, call.connectedAt) {
        while (call.phase == "active") {
            val start = call.connectedAt.takeIf { it > 0 } ?: System.currentTimeMillis()
            value = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    val title = call.peerName.ifBlank {
        call.chatId.removeSuffix("@s.whatsapp.net").ifBlank { "WhatsApp call" }
    }
    val status = when {
        call.error.isNotBlank() -> call.error
        call.phase == "incoming" -> "Incoming ${callKind(call)}"
        call.phase == "outgoing" -> "Calling..."
        call.phase == "connecting" -> "Connecting..."
        call.phase == "active" -> formatDuration(elapsed)
        call.phase == "ended" -> "Call ended"
        call.phase == "failed" -> "Call failed"
        !call.available && call.reason.isNotBlank() -> call.reason
        preparing -> if (storeReady) "Starting call..." else "Starting engine..."
        else -> "Waiting for call..."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(NightSoft, Night))
            )
    ) {
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Minimize call",
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(top = 12.dp)
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(36.dp))
            Text(
                text = "WhatsApp call",
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(36.dp))
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(Mint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials(title),
                    color = Mint,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (preparing && call.available && call.error.isBlank()) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Mint,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = status,
                color = if (call.error.isNotBlank()) Coral else Color.White.copy(alpha = 0.68f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.weight(1f))
            Controls(
                call = call,
                preparing = preparing,
                speakerOn = speakerOn,
                onClose = onClose,
                onAccept = onAccept,
                onReject = onReject,
                onEnd = onEnd,
                onMute = onMute,
                onSpeaker = onSpeaker
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Controls(
    call: CallStateInfo,
    preparing: Boolean,
    speakerOn: Boolean,
    onClose: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEnd: () -> Unit,
    onMute: () -> Unit,
    onSpeaker: () -> Unit
) {
    if (call.isRinging) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallButton(
                icon = Icons.Rounded.CallEnd,
                label = "Decline",
                background = Coral,
                onClick = onReject
            )
            CallButton(
                icon = Icons.Rounded.Call,
                label = "Accept",
                background = Mint,
                tint = Night,
                onClick = onAccept
            )
        }
        return
    }
    if (call.isInProgress || preparing) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallButton(
                icon = if (call.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (call.muted) "Unmute" else "Mute",
                background = if (call.muted) Color.White else Color.White.copy(alpha = 0.12f),
                tint = if (call.muted) Night else Color.White,
                enabled = call.isInProgress,
                onClick = onMute
            )
            CallButton(
                icon = Icons.Rounded.CallEnd,
                label = if (call.isInProgress) "End" else "Cancel",
                background = Coral,
                onClick = onEnd
            )
            CallButton(
                icon = if (speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                label = "Speaker",
                background = if (speakerOn) Color.White else Color.White.copy(alpha = 0.12f),
                tint = if (speakerOn) Night else Color.White,
                enabled = call.isInProgress,
                onClick = onSpeaker
            )
        }
        return
    }
    CallButton(
        icon = Icons.Rounded.KeyboardArrowDown,
        label = "Close",
        background = Color.White.copy(alpha = 0.12f),
        onClick = onClose
    )
}

@Composable
private fun CallButton(
    icon: ImageVector,
    label: String,
    background: Color,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(background.copy(alpha = if (enabled) background.alpha else 0.35f))
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun callKind(call: CallStateInfo): String =
    if (call.isVideo) "video call" else "voice call"

private fun initials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words.first().take(1).uppercase()
        else -> (words.first().take(1) + words.last().take(1)).uppercase()
    }
}

private fun formatDuration(seconds: Long): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return "%02d:%02d".format(minutes, remainder)
}
