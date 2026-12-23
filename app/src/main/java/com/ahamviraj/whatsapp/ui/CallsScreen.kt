package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.db.CallEntity
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

@Composable
internal fun CallsTabScreen(
    calls: List<CallEntity>,
    chats: List<ChatEntity>,
    callAvailable: Boolean,
    onOpenChat: (String) -> Unit,
    onStartCall: (String) -> Unit
) {
    val sorted = remember(calls) {
        calls.sortedByDescending { it.timestamp }
    }
    val chatById = remember(chats) { chats.associateBy { it.id } }
    val missedCount = remember(sorted) {
        sorted.count { it.isMissedIncoming() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        TabHeader(
            title = "Calls",
            subtitle = when {
                sorted.isEmpty() -> "Voice and video calls from your account"
                missedCount > 0 -> "${sorted.size} call${if (sorted.size == 1) "" else "s"} · $missedCount missed"
                else -> "${sorted.size} call${if (sorted.size == 1) "" else "s"}"
            },
            icon = Icons.Rounded.Call
        )
        HorizontalDivider(color = Line)
        if (sorted.isEmpty()) {
            TabEmptyState(
                icon = Icons.Rounded.Call,
                title = "No calls yet",
                message = "Voice and video calls from your linked WhatsApp session will appear here."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "calls-label") {
                    SectionLabel(
                        text = "Recent calls",
                        trailing = sorted.size.toString(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
                    )
                }
                items(sorted, key = { it.id }) { call ->
                    CallCard(
                        call = call,
                        chat = chatById[call.chatId],
                        callAvailable = callAvailable,
                        onOpenChat = { onOpenChat(call.chatId) },
                        onStartCall = { onStartCall(call.chatId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CallCard(
    call: CallEntity,
    chat: ChatEntity?,
    callAvailable: Boolean,
    onOpenChat: () -> Unit,
    onStartCall: () -> Unit
) {
    val name = chat?.name?.takeIf { it.isNotBlank() }
        ?: call.chatName.takeIf { it.isNotBlank() }
        ?: call.chatId
    val missed = call.isMissedIncoming()
    val isCompleted = call.outcome.equals("Completed", ignoreCase = true)
    val directionLabel = when {
        missed -> "Missed call"
        call.outcome.equals("Missed", ignoreCase = true) -> "No answer"
        isCompleted -> if (call.outgoing) "Outgoing" else "Incoming"
        call.outcome.equals("AcceptedElsewhere", ignoreCase = true) ->
            "Answered on another device"
        call.outcome.equals("Rejected", ignoreCase = true) ||
            call.outcome.equals("Declined", ignoreCase = true) -> "Declined"
        call.outcome.isNotBlank() -> call.outcome
        else -> if (call.outgoing) "Outgoing" else "Incoming"
    }
    val details = buildList {
        if (call.isVideo) add("Video")
        if (call.isGroup) add("Group")
        if (isCompleted && call.durationSeconds > 0) {
            add(formatCallDuration(call.durationSeconds))
        }
    }.joinToString(" · ")
    val meta = if (details.isNotBlank()) "$directionLabel · $details" else directionLabel
    val accent = if (missed) Coral else Green
    val callable = !call.isGroup && callAvailable && call.chatId.isNotBlank()
    Surface(
        onClick = if (callable) onStartCall else onOpenChat,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandAvatar(
                name = name,
                size = 46.dp,
                isGroup = call.isGroup,
                avatarUrl = chat?.avatarUrl
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (missed) Coral else Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (call.timestamp > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = relativeTime(call.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = when {
                            missed -> Icons.AutoMirrored.Rounded.CallMissed
                            call.outgoing -> Icons.AutoMirrored.Rounded.CallMade
                            else -> Icons.AutoMirrored.Rounded.CallReceived
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (missed) Coral else Muted,
                        fontWeight = if (missed) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (callable) {
                IconTile(
                    imageVector = Icons.Rounded.ChatBubble,
                    contentDescription = "Open chat with $name",
                    onClick = onOpenChat,
                    container = Mint,
                    tint = Green,
                    size = 36.dp,
                    corner = 13.dp,
                    iconSize = 16.dp
                )
            }
        }
    }
}

private fun CallEntity.isMissedIncoming(): Boolean =
    !outgoing && outcome.equals("Missed", ignoreCase = true)

private fun formatCallDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, secs)
    } else {
        "%d:%02d".format(minutes, secs)
    }
}
