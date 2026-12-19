package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.GreenSoft
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

@Composable
internal fun LinkDeviceScreen(
    qrBitmap: ImageBitmap?,
    engineState: EngineUiState,
    onStopEngine: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Mint.copy(alpha = 0.82f),
                        Paper,
                        Color(0xFFFFE1D9).copy(alpha = 0.7f)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 34.dp)
            Spacer(Modifier.width(9.dp))
            Text(
                text = "Whats Vi",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                active = engineState.state != "stopped",
                label = if (engineState.state == "stopped") "OFFLINE" else "CONNECTING"
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(Green),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(13.dp))
            Text(
                text = "Link your phone",
                style = MaterialTheme.typography.displaySmall,
                color = Ink,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Scan the code with WhatsApp on your phone to bring your chats into Whats Vi.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp)
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .enterAppear(
                    scaleFrom = 0.96f,
                    slideYFrom = 14.dp,
                    durationMillis = 280
                ),
            shape = RoundedCornerShape(28.dp),
            color = Card.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.9f)),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White
                ) {
                    Box(
                        modifier = Modifier.padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = qrBitmap,
                            transitionSpec = {
                                (fadeIn(tween(260)) + scaleIn(initialScale = 0.94f)) togetherWith
                                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.96f))
                            },
                            label = "qrCode"
                        ) { qr ->
                            if (qr != null) {
                                Image(
                                    bitmap = qr,
                                    contentDescription = "WhatsApp login QR code",
                                    modifier = Modifier.size(210.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(210.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Green,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Green,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "The code refreshes automatically",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LinkStep(1, "Open WhatsApp on your phone.")
            LinkStep(2, "Tap Menu or Settings and choose Linked devices.")
            LinkStep(3, "Tap Link a device, then point your phone at this screen.")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .enterAppear(
                    slideYFrom = 8.dp,
                    durationMillis = 260,
                    delayMillis = 220
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Green.copy(alpha = 0.07f))
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Green,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "End-to-end encrypted. Your messages stay on your devices.",
                style = MaterialTheme.typography.bodySmall,
                color = Green,
                modifier = Modifier.weight(1f)
            )
        }

        TextButton(
            onClick = onStopEngine,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 22.dp)
        ) {
            Text("Cancel linking", color = Muted)
        }
    }
}

@Composable
private fun LinkStep(number: Int, text: String) {
    Row(
        modifier = Modifier.enterAppear(
            scaleFrom = 0.98f,
            slideYFrom = 8.dp,
            durationMillis = 240,
            delayMillis = (number - 1) * 70
        ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                color = Green,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun WelcomeScreen(
    engineState: EngineUiState,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Mint.copy(alpha = 0.56f), Paper, Paper)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Whats Vi",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
                Text(
                    text = "Native WhatsApp Web shell",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 30.dp)
                .enterAppear(
                    scaleFrom = 0.96f,
                    slideYFrom = 16.dp,
                    durationMillis = 300
                )
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Green, GreenSoft, Color(0xFF2FCB8A))
                    )
                )
                .padding(24.dp)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubble,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "A calmer way into WhatsApp Web.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Link once, keep the session alive, and read your chats in a native, private shell.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.74f)
                )
                Spacer(Modifier.height(18.dp))
                StatusPill(
                    active = engineState.state != "stopped",
                    label = statusLabel(
                        state = engineState.state,
                        hasQr = false,
                        linked = engineState.storeReady
                    ).uppercase(),
                    dark = true
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .enterAppear(slideYFrom = 10.dp, durationMillis = 260, delayMillis = 90)
            ) {
                StatCard(
                    value = formatCount(engineState.chatCount),
                    label = "Chats",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .enterAppear(slideYFrom = 10.dp, durationMillis = 260, delayMillis = 150)
            ) {
                StatCard(
                    value = formatCount(engineState.messageCount),
                    label = "Messages",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .enterAppear(slideYFrom = 10.dp, durationMillis = 260, delayMillis = 210)
            ) {
                StatCard(
                    value = if (engineState.storeReady) "Ready" else "—",
                    label = "Store",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        PrimaryAction(
            text = if (engineState.state == "starting") "Starting engine…" else "Start engine",
            onClick = onStartEngine,
            enabled = engineState.state != "starting",
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(pressedScale = 0.97f)
        )
        Spacer(Modifier.height(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            SecondaryAction(
                text = "Stop",
                onClick = onStopEngine,
                modifier = Modifier
                    .weight(1f)
                    .pressScale(pressedScale = 0.97f)
            )
            SecondaryAction(
                text = "Sync now",
                onClick = onSyncNow,
                modifier = Modifier
                    .weight(1f)
                    .pressScale(pressedScale = 0.97f)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "The QR code will appear automatically once WhatsApp Web loads.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun LinkedEmptyScreen(engineState: EngineUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Mint.copy(alpha = 0.58f), Paper)
                )
            )
            .enterAppear(
                scaleFrom = 0.96f,
                slideYFrom = 10.dp,
                durationMillis = 300
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = Green,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "WhatsApp Web is linked",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Waiting for chats to sync…",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatCard(value = formatCount(engineState.chatCount), label = "Chats")
            StatCard(value = formatCount(engineState.messageCount), label = "Messages")
        }
    }
}

@Composable
internal fun OpeningChatScreen(chatId: String, onSyncChat: (String) -> Unit) {
    LaunchedEffect(chatId) { onSyncChat(chatId) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .enterAppear(
                scaleFrom = 0.96f,
                slideYFrom = 8.dp,
                durationMillis = 240
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = Green,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(30.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Opening chat…",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted
        )
    }
}
