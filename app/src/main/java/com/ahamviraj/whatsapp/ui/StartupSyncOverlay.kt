package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

internal const val STARTUP_SYNC_DELAY_MS = 1_200L
internal const val STARTUP_SYNC_TIMEOUT_MS = 30_000L
internal const val STARTUP_OFFLINE_DISMISS_MS = 2_500L

@Composable
internal fun StartupSyncOverlay(
    online: Boolean,
    storeReady: Boolean,
    elapsedMs: Long,
    onSkip: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (entered) 0.38f else 0f,
        animationSpec = tween(240),
        label = "startupScrim"
    )
    LaunchedEffect(Unit) {
        entered = true
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .enterAppear(
                    scaleFrom = 0.92f,
                    slideYFrom = 16.dp,
                    durationMillis = 260
                ),
            shape = RoundedCornerShape(28.dp),
            color = Paper,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BrandMark(size = 64.dp)
                    if (!online) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .background(Paper, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = Muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                AnimatedContent(
                    targetState = online,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                    },
                    label = "startupTitle"
                ) { isOnline ->
                    Text(
                        text = if (isOnline) "Syncing WhatsApp" else "You're offline",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(7.dp))
                AnimatedContent(
                    targetState = statusText(online, storeReady, elapsedMs),
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                    },
                    label = "startupStatus"
                ) { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedContent(
                        targetState = online && !storeReady,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "startupIndicator"
                    ) { syncing ->
                        if (syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Green,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Green,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = when {
                            !online -> "Cached chats are available."
                            storeReady -> "Connected securely."
                            elapsedMs < 8_000L -> "Loading your chats…"
                            else -> "Still syncing your chats…"
                        },
                        transitionSpec = {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                        },
                        label = "startupDetail"
                    ) { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Card,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line)
                ) {
                    Text(
                        text = "This usually takes 15–30 seconds.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.pressScale(pressedScale = 0.94f)
                ) {
                    Text(
                        text = if (online && !storeReady) "Skip for now" else "Continue",
                        color = Green,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun statusText(online: Boolean, storeReady: Boolean, elapsedMs: Long): String = when {
    !online -> "No internet connection. Showing cached chats while you reconnect."
    storeReady -> "Your latest messages are ready."
    elapsedMs < 4_000L -> "Opening the secure WhatsApp Web session."
    elapsedMs < 12_000L -> "Fetching chats and recent messages."
    elapsedMs < 22_000L -> "Almost there — finishing the sync."
    else -> "Taking longer than usual. You can continue with cached chats."
}
