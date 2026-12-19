package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.ui.theme.Amber
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Lavender
import com.ahamviraj.whatsapp.ui.theme.Night
import com.ahamviraj.whatsapp.ui.theme.NightLine
import com.ahamviraj.whatsapp.ui.theme.Sky

@Composable
internal fun DiagnosticsScreen(
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    onBack: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenRawWeb: () -> Unit
) {
    val active = engineState.storeReady && engineState.state != "stopped"
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Night),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconTile(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.pressScale(pressedScale = 0.9f),
                    container = Color.White.copy(alpha = 0.07f),
                    tint = Color.White,
                    size = 36.dp,
                    corner = 13.dp
                )
                Text(
                    text = "Engine health",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    active = active,
                    label = if (active) "LIVE" else "OFFLINE",
                    dark = true
                )
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .enterAppear(
                        scaleFrom = 0.97f,
                        slideYFrom = 10.dp,
                        durationMillis = 260
                    )
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Green, Color(0xFF0A3E30))
                        )
                    )
                    .padding(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 34.dp, y = (-46).dp)
                        .size(150.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2FCB8A).copy(alpha = 0.16f))
                )
                Column {
                    AnimatedContent(
                        targetState = when {
                            active -> "WhatsApp Web is connected"
                            engineState.state == "stopped" -> "Engine is stopped"
                            else -> "Connecting to WhatsApp Web"
                        },
                        transitionSpec = {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                        },
                        label = "engineHeadline"
                    ) { headline ->
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (active) {
                            "Session stable · last event ${eventAge(engineState.lastEventAt)}"
                        } else {
                            "Start the engine to restore the linked session."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        HealthMetric(formatCount(engineState.chatCount), "Chats")
                        HealthMetric(formatCount(engineState.messageCount), "Messages")
                        HealthMetric(
                            if (engineState.storeReady) "Ready" else "—",
                            "Store"
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                DiagCard(
                    label = "State",
                    value = engineState.state.replaceFirstChar { it.uppercase() },
                    sub = if (engineState.storeReady) "Bridge injected" else "Waiting for store",
                    modifier = Modifier.weight(1f)
                )
                DiagCard(
                    label = "Process",
                    value = engineState.enginePid.takeIf { it > 0 }?.toString() ?: "—",
                    sub = if (engineState.appVisible) "App visible" else "Background",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                DiagCard(
                    label = "Notifications",
                    value = if (notificationsAllowed) "On" else "Off",
                    sub = if (notificationsAllowed) "Alerts enabled" else "Action needed",
                    modifier = Modifier.weight(1f)
                )
                DiagCard(
                    label = "Last error",
                    value = if (engineState.lastError.isBlank()) "None" else "Error",
                    sub = engineState.lastError.ifBlank { "All clear" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                DiagCard(
                    label = "Calls",
                    value = if (engineState.call.available) "Ready" else "Gated",
                    sub = engineState.call.reason.ifBlank {
                        if (engineState.call.available) "Voice enabled" else "Checking support"
                    },
                    modifier = Modifier.weight(1f)
                )
                DiagCard(
                    label = "Last call",
                    value = engineState.call.phase.replaceFirstChar { it.uppercase() },
                    sub = engineState.call.peerName.ifBlank { "No active call" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, NightLine, RoundedCornerShape(20.dp))
                    .padding(13.dp)
            ) {
                SectionLabel(text = "Recent activity", dark = true)
                Spacer(Modifier.height(5.dp))
                DiagActivityRow(
                    color = Color(0xFF2FCB8A),
                    text = "Store ready · ${if (engineState.storeReady) "bridge injected" else "not ready"}",
                    time = eventAge(engineState.lastEventAt)
                )
                DiagActivityRow(
                    color = Sky,
                    text = "Last event · ${engineState.lastEvent.ifBlank { "waiting" }}",
                    time = "now"
                )
                DiagActivityRow(
                    color = Amber,
                    text = "Active chat · ${engineState.activeChatId ?: "none"}",
                    time = "—"
                )
                DiagActivityRow(
                    color = Lavender,
                    text = "QR · ${if (engineState.qr != null) "waiting for scan" else "not required"}",
                    time = "—"
                )
            }
        }

        item {
            Surface(
                onClick = onOpenRawWeb,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(pressedScale = 0.985f),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF16231F),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0xFF2FCB8A).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color(0xFF7BF0C0),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Raw WhatsApp Web",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Open the original web.whatsapp.com interface",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.48f)
                        )
                    }
                    Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7BF0C0),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (!notificationsAllowed) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.04f),
                    border = BorderStroke(1.dp, NightLine)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = Coral,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications are blocked",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "Open system settings to enable message alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.48f)
                            )
                        }
                        TextButton(onClick = onOpenNotificationSettings) {
                            Text("Open", color = Color(0xFF7BF0C0))
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                DarkAction(
                    text = "Sync now",
                    icon = Icons.Rounded.Refresh,
                    primary = true,
                    onClick = onSyncNow,
                    modifier = Modifier.weight(1f)
                )
                DarkAction(
                    text = if (engineState.state == "stopped") "Start" else "Stop",
                    icon = Icons.Rounded.Sync,
                    primary = false,
                    onClick = if (engineState.state == "stopped") onStartEngine else onStopEngine,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HealthMetric(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.52f)
        )
    }
}

@Composable
private fun DiagCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.animateContentSize(animationSpec = tween(200)),
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.055f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.44f)
            )
            Spacer(Modifier.height(4.dp))
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                },
                label = "diagCardValue"
            ) { animatedValue ->
                Text(
                    text = animatedValue,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.42f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DiagActivityRow(color: Color, text: String, time: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.82f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = time,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.38f)
        )
    }
}

@Composable
private fun DarkAction(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .pressScale(pressedScale = 0.96f),
        shape = RoundedCornerShape(14.dp),
        color = if (primary) Color(0xFF2FCB8A) else Color.White.copy(alpha = 0.07f),
        contentColor = if (primary) Color(0xFF06251B) else Color.White,
        border = if (primary) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
