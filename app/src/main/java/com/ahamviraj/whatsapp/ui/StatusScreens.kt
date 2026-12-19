package com.ahamviraj.whatsapp.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahamviraj.whatsapp.core.db.StatusEntity
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.MessageActionResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Night
import com.ahamviraj.whatsapp.ui.theme.Amber
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.Sky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

internal const val MY_STATUS_ID = "__me__"

@Composable
internal fun StatusSection(
    statuses: List<StatusEntity>,
    onOpenStatus: (StatusEntity) -> Unit
) {
    val me = statuses.firstOrNull { it.id == MY_STATUS_ID }
    val others = statuses.filterNot { it.id == MY_STATUS_ID }
    if (me == null && others.isEmpty()) return
    val updateCount = others.count { it.latestTimestamp > 0L }
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(
            text = "Status",
            trailing = when {
                updateCount > 0 -> "$updateCount update${if (updateCount == 1) "" else "s"}"
                else -> "Share an update"
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (me != null) {
                StatusAvatarItem(
                    status = me,
                    isMe = true,
                    onClick = { onOpenStatus(me) }
                )
            }
            others.forEach { status ->
                StatusAvatarItem(
                    status = status,
                    isMe = false,
                    onClick = { onOpenStatus(status) }
                )
            }
        }
    }
}

@Composable
private fun StatusAvatarItem(
    status: StatusEntity,
    isMe: Boolean,
    onClick: () -> Unit
) {
    val hasItems = status.latestTimestamp > 0L
    val displayName = if (isMe) "My status" else status.name.ifBlank { status.id.substringBefore('@') }
    val ringBrush = if (status.unviewedCount > 0) {
        Brush.sweepGradient(listOf(Coral, Amber, Color(0xFF2FCB8A), Sky, Coral))
    } else {
        SolidColor(if (hasItems) Line else Green.copy(alpha = 0.32f))
    }
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .border(width = 2.dp, brush = ringBrush, shape = CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            BrandAvatar(
                name = status.name.ifBlank { displayName },
                size = 50.dp,
                avatarUrl = status.avatarUrl
            )
            when {
                isMe && !hasItems -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Green)
                            .border(2.dp, Paper, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "My status",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                status.unviewedCount > 0 -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Coral)
                            .border(2.dp, Paper, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (status.unviewedCount > 9) "9+" else status.unviewedCount.toString(),
                            color = Color.White,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodySmall,
            color = if (status.unviewedCount > 0) Ink else Muted,
            fontWeight = if (status.unviewedCount > 0) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val QuickStatusReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

@Composable
internal fun StatusTabScreen(
    statuses: List<StatusEntity>,
    mediaResults: SharedFlow<MediaResult>,
    sendResults: SharedFlow<SendResult>,
    messageActionResults: SharedFlow<MessageActionResult>,
    onDownloadMedia: (String, String) -> String?,
    onSendText: (String, String, String?) -> String?,
    onReactMessage: (String, String, String) -> Boolean
) {
    val me = statuses.firstOrNull { it.id == MY_STATUS_ID }
    val others = remember(statuses) {
        statuses.filterNot { it.id == MY_STATUS_ID }
            .sortedByDescending { it.latestTimestamp }
    }
    var viewerStatusId by rememberSaveable { mutableStateOf<String?>(null) }
    val viewingStatus = statuses.firstOrNull { it.id == viewerStatusId }
    val updateCount = others.count { it.latestTimestamp > 0L }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 42.dp)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
                Text(
                    text = when {
                        updateCount > 0 -> "$updateCount recent update${if (updateCount == 1) "" else "s"}"
                        me != null -> "Share and view status updates"
                        else -> "Updates from your chats"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = Line)
        if (statuses.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BrandAvatar(
                    name = "Status",
                    size = 74.dp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "No status updates yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Status updates from your linked WhatsApp session will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (me != null) {
                    item(key = MY_STATUS_ID) {
                        StatusTabCard(
                            status = me,
                            isMe = true,
                            onClick = { viewerStatusId = me.id }
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    item(key = "others-label") {
                        SectionLabel(
                            text = "Recent updates",
                            trailing = if (updateCount > 0) "$updateCount" else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, top = 6.dp)
                        )
                    }
                    items(others, key = { it.id }) { status ->
                        StatusTabCard(
                            status = status,
                            isMe = false,
                            onClick = { viewerStatusId = status.id }
                        )
                    }
                }
            }
        }
    }

    if (viewingStatus != null) {
        StatusViewerDialog(
            status = viewingStatus,
            mediaResults = mediaResults,
            sendResults = sendResults,
            messageActionResults = messageActionResults,
            onDownloadMedia = onDownloadMedia,
            onSendText = onSendText,
            onReactMessage = onReactMessage,
            onDismiss = { viewerStatusId = null }
        )
    }
}

@Composable
private fun StatusTabCard(
    status: StatusEntity,
    isMe: Boolean,
    onClick: () -> Unit
) {
    val items = remember(status.itemsJson) { parseStatusItems(status.itemsJson) }
    val displayName = if (isMe) "My status" else status.name.ifBlank { status.id.substringBefore('@') }
    val subtitle = when {
        items.isNotEmpty() -> {
            val count = items.size
            val newestType = items.lastOrNull()?.type.orEmpty()
            val label = when {
                isStatusImage(newestType) -> "Photo"
                isStatusVideo(newestType) -> "Video"
                isStatusAudio(newestType) -> "Voice"
                else -> "Text"
            }
            "$label · $count update${if (count == 1) "" else "s"}"
        }
        isMe -> status.about.ifBlank { "No active status" }
        else -> "No active status"
    }
    val time = if (status.latestTimestamp > 0L) relativeTime(status.latestTimestamp) else ""
    val ringBrush = if (status.unviewedCount > 0 && !isMe) {
        Brush.sweepGradient(listOf(Coral, Amber, Color(0xFF2FCB8A), Sky, Coral))
    } else {
        SolidColor(if (items.isNotEmpty()) Green.copy(alpha = 0.6f) else Line)
    }
    Surface(
        onClick = onClick,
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
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .border(width = 2.dp, brush = ringBrush, shape = CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                BrandAvatar(
                    name = status.name.ifBlank { displayName },
                    size = 48.dp,
                    avatarUrl = status.avatarUrl
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(subtitle, time)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (status.unviewedCount > 0 && !isMe) {
                Surface(
                    shape = CircleShape,
                    color = Coral
                ) {
                    Text(
                        text = if (status.unviewedCount > 9) "9+" else status.unviewedCount.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatusViewerDialog(
    status: StatusEntity,
    mediaResults: SharedFlow<MediaResult>,
    sendResults: SharedFlow<SendResult>,
    messageActionResults: SharedFlow<MessageActionResult>,
    onDownloadMedia: (String, String) -> String?,
    onSendText: (String, String, String?) -> String?,
    onReactMessage: (String, String, String) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val items = remember(status.itemsJson) { parseStatusItems(status.itemsJson) }
    var index by remember(status.id) { mutableStateOf(0) }
    val safeIndex = if (items.isEmpty()) 0 else index.coerceIn(0, items.lastIndex)
    val item = items.getOrNull(safeIndex)
    val isMe = status.id == MY_STATUS_ID
    val displayName = if (isMe) "My status" else status.name.ifBlank { status.id.substringBefore('@') }
    val subtitle = when {
        status.latestTimestamp > 0L -> relativeTime(status.latestTimestamp)
        isMe -> status.about.ifBlank { "No active status" }
        else -> formatPhoneNumber(status.phoneNumber)
    }
    var mediaPaths by remember(status.id) { mutableStateOf(DownloadedMediaStore.load(context)) }
    var mediaErrors by remember(status.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var downloading by remember(status.id) { mutableStateOf<Set<String>>(emptySet()) }
    var downloadRequests by remember(status.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var replyText by rememberSaveable(status.id) { mutableStateOf("") }
    var replySending by remember(status.id) { mutableStateOf(false) }
    var pendingReply by remember(status.id) { mutableStateOf<Pair<String, String>?>(null) }
    var reactionSending by remember(status.id) { mutableStateOf(false) }
    var pendingReactionId by remember(status.id) { mutableStateOf<String?>(null) }
    var composerNotice by remember(status.id) { mutableStateOf<String?>(null) }
    var composerError by remember(status.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(status.id, mediaResults) {
        mediaResults.collect { result ->
            if (result.requestId.isBlank()) return@collect
            val itemId = downloadRequests[result.requestId] ?: return@collect
            downloadRequests = downloadRequests - result.requestId
            downloading = downloading - itemId
            if (result.ok && result.path.isNotBlank()) {
                mediaPaths = mediaPaths + (itemId to result.path)
                DownloadedMediaStore.save(context, itemId, result.path)
                mediaErrors = mediaErrors - itemId
            } else {
                mediaErrors = mediaErrors + (
                    itemId to result.error.ifBlank { "Download failed" }
                    )
            }
        }
    }

    LaunchedEffect(status.id, sendResults) {
        sendResults.collect { result ->
            val pending = pendingReply ?: return@collect
            if (result.requestId != pending.first) return@collect
            pendingReply = null
            replySending = false
            if (result.ok) {
                replyText = ""
                composerError = null
                composerNotice = "Reply sent"
            } else {
                composerNotice = null
                composerError = result.error.ifBlank { "Reply failed" }
            }
        }
    }

    LaunchedEffect(status.id, messageActionResults) {
        messageActionResults.collect { result ->
            if (result.action != "react") return@collect
            val pendingId = pendingReactionId ?: return@collect
            if (result.messageId.isNotBlank() && result.messageId != pendingId) {
                return@collect
            }
            pendingReactionId = null
            reactionSending = false
            if (result.ok) {
                composerError = null
                composerNotice = "Reaction sent"
            } else {
                composerNotice = null
                composerError = result.error.ifBlank { "Reaction failed" }
            }
        }
    }

    LaunchedEffect(pendingReply) {
        val pending = pendingReply ?: return@LaunchedEffect
        delay(SEND_TIMEOUT_MS)
        if (pendingReply == pending) {
            pendingReply = null
            replySending = false
            composerError = "No response from engine"
        }
    }
    LaunchedEffect(reactionSending) {
        if (!reactionSending) return@LaunchedEffect
        delay(12_000L)
        if (reactionSending) {
            reactionSending = false
            pendingReactionId = null
            composerError = "No response from engine"
        }
    }
    LaunchedEffect(composerNotice) {
        if (composerNotice != null) {
            delay(2200L)
            composerNotice = null
        }
    }
    LaunchedEffect(safeIndex) {
        composerError = null
        composerNotice = null
        replyText = ""
        reactionSending = false
        pendingReactionId = null
    }

    val replyChatId = remember(item?.id, item?.senderId, status.id) {
        val sender = item?.senderId.orEmpty()
        when {
            sender.isNotBlank() &&
                sender != STATUS_BROADCAST_CHAT_ID &&
                sender != MY_STATUS_ID -> sender
            status.id.isNotBlank() &&
                status.id != MY_STATUS_ID &&
                status.id != STATUS_BROADCAST_CHAT_ID -> status.id
            else -> sender
        }
    }
    val sendReaction: (String) -> Unit = { emoji ->
        val current = item
        if (current != null && !reactionSending) {
            composerNotice = null
            composerError = null
            reactionSending = true
            pendingReactionId = current.id
            val chatId = current.chatId.ifBlank { STATUS_BROADCAST_CHAT_ID }
            if (!onReactMessage(chatId, current.id, emoji)) {
                reactionSending = false
                pendingReactionId = null
                composerError = "Engine is not connected"
            }
        }
    }
    val sendReply: () -> Unit = {
        val current = item
        val text = replyText.trim()
        if (current != null && text.isNotEmpty() && !replySending) {
            composerNotice = null
            composerError = null
            if (replyChatId.isBlank()) {
                composerError = "Cannot reply to this status"
            } else {
                val requestId = onSendText(replyChatId, text, current.id)
                if (requestId == null) {
                    composerError = "Engine is not connected"
                } else {
                    pendingReply = requestId to current.id
                    replySending = true
                }
            }
        }
    }

    val requestDownload: (StatusItem) -> Unit = { target ->
        if (target.id.isNotBlank() &&
            !downloading.contains(target.id) &&
            !mediaPaths.containsKey(target.id)
        ) {
            val chatId = target.chatId.ifBlank { STATUS_BROADCAST_CHAT_ID }
            downloading = downloading + target.id
            mediaErrors = mediaErrors - target.id
            val requestId = onDownloadMedia(chatId, target.id)
            if (requestId == null) {
                downloading = downloading - target.id
                mediaErrors = mediaErrors + (target.id to "Engine is not connected")
            } else {
                downloadRequests = downloadRequests + (requestId to target.id)
            }
        }
    }

    LaunchedEffect(item?.id, item?.type) {
        val current = item ?: return@LaunchedEffect
        if (current.id.isBlank()) return@LaunchedEffect
        if (isStatusVideo(current.type) || isStatusAudio(current.type) || isStatusImage(current.type)) {
            if (!downloading.contains(current.id) && !mediaPaths.containsKey(current.id)) {
                requestDownload(current)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF20A1210))
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (items.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items.forEachIndexed { i, _ ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i <= safeIndex) Color.White
                                        else Color.White.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(3.dp))
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrandAvatar(
                        name = status.name.ifBlank { displayName },
                        size = 42.dp,
                        avatarUrl = status.avatarUrl
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconTile(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close status",
                        onClick = onDismiss,
                        container = Color.White.copy(alpha = 0.12f),
                        tint = Color.White
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (item == null) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BrandAvatar(
                                name = status.name.ifBlank { displayName },
                                size = 86.dp,
                                avatarUrl = status.avatarUrl
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = if (isMe) "No status updates yet" else "No active status",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isMe) {
                                    "Status updates you share from WhatsApp Web will appear here."
                                } else {
                                    "This contact has not posted a status recently."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.64f),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        key(item.id) {
                            StatusItemContent(
                                item = item,
                                displayName = displayName,
                                mediaPath = mediaPaths[item.id],
                                downloading = downloading.contains(item.id),
                                error = mediaErrors[item.id],
                                onDownload = { requestDownload(item) }
                            )
                        }
                    }
                }
                if (items.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { index = (safeIndex - 1).coerceAtLeast(0) },
                            enabled = safeIndex > 0
                        ) {
                            Text(
                                text = "Previous",
                                color = if (safeIndex > 0) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }
                        Text(
                            text = "${safeIndex + 1} / ${items.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        TextButton(
                            onClick = { index = (safeIndex + 1).coerceAtMost(items.lastIndex) },
                            enabled = safeIndex < items.lastIndex
                        ) {
                            Text(
                                text = "Next",
                                color = if (safeIndex < items.lastIndex) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                }
                if (item != null && !isMe) {
                    StatusComposer(
                        replyText = replyText,
                        onReplyTextChange = { replyText = it },
                        replySending = replySending,
                        reactionSending = reactionSending,
                        notice = composerNotice,
                        error = composerError,
                        onReact = sendReaction,
                        onSendReply = sendReply
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusComposer(
    replyText: String,
    onReplyTextChange: (String) -> Unit,
    replySending: Boolean,
    reactionSending: Boolean,
    notice: String?,
    error: String?,
    onReact: (String) -> Unit,
    onSendReply: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickStatusReactions.forEach { emoji ->
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !reactionSending) { onReact(emoji) }
                ) {
                    Text(
                        text = emoji,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
            if (reactionSending) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = replyText,
                    onValueChange = onReplyTextChange,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    maxLines = 3,
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            focusManager.clearFocus()
                            onSendReply()
                        }
                    ),
                    decorationBox = { inner ->
                        if (replyText.isBlank()) {
                            Text(
                                text = "Reply to status…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                        }
                        inner()
                    }
                )
                val canSend = replyText.isNotBlank() && !replySending
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (canSend) Green else Color.White.copy(alpha = 0.12f))
                        .clickable(enabled = canSend) {
                            focusManager.clearFocus()
                            onSendReply()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (replySending) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send reply",
                            tint = if (canSend) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
        notice?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = Mint,
                modifier = Modifier.padding(start = 8.dp, top = 6.dp)
            )
        }
        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = Coral,
                modifier = Modifier.padding(start = 8.dp, top = 6.dp)
            )
        }
    }
}

@Composable
private fun StatusItemContent(
    item: StatusItem,
    displayName: String,
    mediaPath: String?,
    downloading: Boolean,
    error: String?,
    onDownload: () -> Unit
) {
    val imageType = isStatusImage(item.type)
    val videoType = isStatusVideo(item.type)
    val audioType = isStatusAudio(item.type)
    val poster by produceState<ImageBitmap?>(
        initialValue = null,
        item.id,
        item.preview,
        mediaPath.takeIf { imageType }
    ) {
        value = withContext(Dispatchers.Default) {
            when {
                imageType && !mediaPath.isNullOrBlank() ->
                    loadStatusBitmap(item.preview, mediaPath)
                item.preview.isNotBlank() -> decodePreviewImage(item.preview)
                else -> null
            }
        }
    }
    val posterBitmap = poster
    val typeLabel = when (item.type) {
        "chat", "text" -> ""
        else -> mediaLabel(item.type)
    }
    val text = item.text.trim().ifBlank { item.caption.trim() }
    val mediaDetails = buildList {
        if (item.mediaDuration > 0) add(formatDuration(item.mediaDuration))
        if (item.mediaSize > 0) add(formatFileSize(item.mediaSize))
    }.joinToString(" · ")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (typeLabel.isNotBlank()) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Text(
                    text = typeLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        when {
            videoType && !mediaPath.isNullOrBlank() -> {
                StatusVideoPlayer(
                    path = mediaPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                )
            }
            videoType -> {
                StatusVideoPlaceholder(
                    poster = posterBitmap,
                    downloading = downloading,
                    error = error,
                    details = mediaDetails,
                    onClick = onDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
            audioType && !mediaPath.isNullOrBlank() -> {
                StatusAudioPlayer(
                    path = mediaPath,
                    durationSeconds = item.mediaDuration,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.8f)
                )
            }
            audioType -> {
                StatusAudioPlaceholder(
                    downloading = downloading,
                    error = error,
                    details = mediaDetails,
                    onClick = onDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.8f)
                )
            }
            imageType || posterBitmap != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            enabled = imageType &&
                                mediaPath == null &&
                                !downloading &&
                                posterBitmap == null,
                            onClick = onDownload
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (posterBitmap != null) {
                        ZoomableImage(
                            bitmap = posterBitmap,
                            contentDescription = "$displayName status ${typeLabel.ifBlank { "update" }}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                            onTap = {
                                if (imageType && mediaPath == null && !downloading) {
                                    onDownload()
                                }
                            }
                        )
                    } else if (downloading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = error ?: if (imageType) "Image unavailable" else "Status update",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center
                            )
                            if (imageType && mediaPath == null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (error != null) "Tap to retry" else "Tap to load image",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    if (imageType && posterBitmap != null) {
                        if (downloading) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Loading full image",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (error != null && mediaPath == null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp)
                                    .clickable(onClick = onDownload)
                            ) {
                                Text(
                                    text = "$error · Tap to retry",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinkifiedText(
                            text = text.ifBlank { "Status update" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        if (text.isNotBlank() && text != "Status update" && (videoType || audioType || imageType)) {
            Spacer(Modifier.height(12.dp))
            LinkifiedText(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatusVideoPlaceholder(
    poster: ImageBitmap?,
    downloading: Boolean,
    error: String?,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(enabled = !downloading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (poster != null) {
            Image(
                bitmap = poster,
                contentDescription = "Video status preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.52f)),
            contentAlignment = Alignment.Center
        ) {
            if (downloading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when {
                    downloading -> "Downloading video…"
                    error != null -> "$error · Tap to retry"
                    else -> listOf("Tap to load video", details)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusAudioPlaceholder(
    downloading: Boolean,
    error: String?,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = !downloading, onClick = onClick)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Green),
                contentAlignment = Alignment.Center
            ) {
                if (downloading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Audio status",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = when {
                    downloading -> "Downloading audio…"
                    error != null -> "$error · Tap to retry"
                    else -> "Tap to load audio"
                },
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (details.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.68f)
                )
            }
        }
    }
}

@Composable
private fun StatusVideoPlayer(
    path: String,
    modifier: Modifier = Modifier
) {
    var prepared by remember(path) { mutableStateOf(false) }
    var playing by remember(path) { mutableStateOf(false) }
    var failed by remember(path) { mutableStateOf(false) }
    var duration by remember(path) { mutableStateOf(0) }
    var position by remember(path) { mutableStateOf(0) }
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    var surface by remember(path) { mutableStateOf<Surface?>(null) }

    fun releasePlayer() {
        val mp = player
        player = null
        if (mp != null) {
            try {
                mp.setSurface(null)
            } catch (_: Throwable) {
            }
            try {
                mp.reset()
            } catch (_: Throwable) {
            }
            try {
                mp.release()
            } catch (_: Throwable) {
            }
        }
        surface?.let { s ->
            try {
                s.release()
            } catch (_: Throwable) {
            }
        }
        surface = null
        playing = false
        prepared = false
    }

    DisposableEffect(path) {
        onDispose { releasePlayer() }
    }

    LaunchedEffect(playing, prepared, path) {
        if (!playing || !prepared) return@LaunchedEffect
        while (true) {
            val mp = player ?: break
            position = try {
                mp.currentPosition
            } catch (_: Throwable) {
                0
            }
            val reported = try {
                mp.duration
            } catch (_: Throwable) {
                0
            }
            if (reported > 0) duration = reported
            delay(200L)
        }
    }

    val togglePlayback: () -> Unit = {
        val mp = player
        if (mp != null && prepared && !failed) {
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    playing = false
                } else {
                    mp.start()
                    playing = true
                }
            } catch (_: Throwable) {
                failed = true
                playing = false
            }
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val view = TextureView(ctx)
                view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        st: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        if (player != null) return
                        val newSurface = Surface(st)
                        surface = newSurface
                        val mp = MediaPlayer()
                        player = mp
                        try {
                            mp.setDataSource(path)
                            mp.setSurface(newSurface)
                            mp.setOnVideoSizeChangedListener { _, videoWidth, videoHeight ->
                                applyVideoFit(view, videoWidth, videoHeight)
                            }
                            mp.setOnPreparedListener { preparedPlayer ->
                                preparedPlayer.isLooping = true
                                duration = preparedPlayer.duration.coerceAtLeast(0)
                                prepared = true
                                applyVideoFit(
                                    view,
                                    preparedPlayer.videoWidth,
                                    preparedPlayer.videoHeight
                                )
                                try {
                                    preparedPlayer.start()
                                    playing = true
                                } catch (_: Throwable) {
                                    failed = true
                                }
                            }
                            mp.setOnCompletionListener { completed ->
                                try {
                                    completed.seekTo(0)
                                    completed.start()
                                    playing = true
                                } catch (_: Throwable) {
                                    playing = false
                                }
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                failed = true
                                playing = false
                                true
                            }
                            mp.prepareAsync()
                        } catch (_: Throwable) {
                            failed = true
                            releasePlayer()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        st: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val mp = player
                        if (mp != null) {
                            applyVideoFit(view, mp.videoWidth, mp.videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releasePlayer()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
                view
            },
            onRelease = { releasePlayer() }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = prepared && !failed, onClick = togglePlayback)
        )
        if (failed) {
            Text(
                text = "Could not play video",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(
                                enabled = prepared,
                                onClick = togglePlayback
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!prepared) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause
                                else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) "Pause video" else "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "${formatDuration(position / 1000)} / " +
                            formatDuration((duration / 1000).coerceAtLeast(0)),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = {
                        if (duration > 0) {
                            (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.24f)
                )
            }
        }
    }
}

private fun applyVideoFit(view: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewWidth = view.width.toFloat()
    val viewHeight = view.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return
    val viewAspect = viewWidth / viewHeight
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
    val scaleX = if (videoAspect > viewAspect) 1f else videoAspect / viewAspect
    val scaleY = if (videoAspect > viewAspect) viewAspect / videoAspect else 1f
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    view.setTransform(matrix)
}

@Composable
private fun StatusAudioPlayer(
    path: String,
    durationSeconds: Int,
    modifier: Modifier = Modifier
) {
    var playing by remember(path) { mutableStateOf(false) }
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    var position by remember(path) { mutableStateOf(0) }
    var duration by remember(path) { mutableStateOf(durationSeconds * 1000) }
    var failed by remember(path) { mutableStateOf(false) }

    fun releasePlayer() {
        player?.let { mp ->
            try {
                mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.release()
            } catch (_: Throwable) {
            }
        }
        player = null
        playing = false
        position = 0
    }

    DisposableEffect(path) {
        onDispose { releasePlayer() }
    }

    LaunchedEffect(playing, player) {
        val mp = player
        if (!playing || mp == null) return@LaunchedEffect
        while (playing && player === mp) {
            position = try {
                mp.currentPosition
            } catch (_: Throwable) {
                0
            }
            val reported = try {
                mp.duration
            } catch (_: Throwable) {
                0
            }
            if (reported > 0) duration = reported
            delay(200L)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Green)
                    .clickable {
                        if (failed) return@clickable
                        if (playing) {
                            try {
                                player?.pause()
                            } catch (_: Throwable) {
                            }
                            playing = false
                        } else {
                            val existing = player
                            if (existing != null) {
                                try {
                                    existing.start()
                                    playing = true
                                } catch (_: Throwable) {
                                    releasePlayer()
                                    failed = true
                                }
                            } else {
                                try {
                                    val mp = MediaPlayer()
                                    mp.setDataSource(path)
                                    mp.prepare()
                                    mp.setOnCompletionListener {
                                        playing = false
                                        position = 0
                                        try {
                                            it.seekTo(0)
                                        } catch (_: Throwable) {
                                        }
                                    }
                                    val reported = mp.duration
                                    if (reported > 0) duration = reported
                                    mp.start()
                                    player = mp
                                    playing = true
                                } catch (_: Throwable) {
                                    releasePlayer()
                                    failed = true
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause audio" else "Play audio",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (failed) "Could not play audio" else "Voice status",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatDuration(position / 1000)} / " +
                    formatDuration((duration / 1000).coerceAtLeast(0)),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = {
                    if (duration > 0) {
                        (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }
    }
}
