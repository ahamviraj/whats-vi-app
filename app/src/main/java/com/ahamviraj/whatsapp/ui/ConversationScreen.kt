package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.PaperDeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

@Composable
internal fun ConversationScreen(
    chat: ChatEntity,
    repository: ChatRepository,
    sendResults: SharedFlow<SendResult>,
    mediaResults: SharedFlow<MediaResult>,
    onBack: () -> Unit,
    onSyncChat: (String) -> Unit,
    onSendText: (String, String) -> Boolean,
    onDownloadMedia: (String, String) -> Boolean
) {
    val messages by remember(chat.id) {
        repository.observeMessages(chat.id)
    }.collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    var draft by rememberSaveable(chat.id) { mutableStateOf("") }
    var sending by remember(chat.id) { mutableStateOf(false) }
    var sendError by remember(chat.id) { mutableStateOf<String?>(null) }
    var mediaPaths by remember(chat.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var mediaErrors by remember(chat.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var downloadingMedia by remember(chat.id) { mutableStateOf<Set<String>>(emptySet()) }
    var viewerPath by remember { mutableStateOf<String?>(null) }
    var viewerMessageId by remember { mutableStateOf<String?>(null) }
    val viewerMessage = messages.firstOrNull { it.id == viewerMessageId }

    LaunchedEffect(chat.id) {
        onSyncChat(chat.id)
    }
    LaunchedEffect(chat.id, mediaResults) {
        mediaResults.collect { result ->
            if (result.messageId.isBlank()) return@collect
            downloadingMedia = downloadingMedia - result.messageId
            if (result.ok && result.path.isNotBlank()) {
                mediaPaths = mediaPaths + (result.messageId to result.path)
                mediaErrors = mediaErrors - result.messageId
                if (result.mimeType.startsWith("image/")) {
                    viewerPath = result.path
                    viewerMessageId = result.messageId
                }
            } else {
                mediaErrors = mediaErrors + (
                    result.messageId to result.error.ifBlank { "Download failed" }
                    )
            }
        }
    }
    val requestDownload: (MessageEntity) -> Unit = { message ->
        if (!downloadingMedia.contains(message.id) && !mediaPaths.containsKey(message.id)) {
            downloadingMedia = downloadingMedia + message.id
            mediaErrors = mediaErrors - message.id
            if (!onDownloadMedia(chat.id, message.id)) {
                downloadingMedia = downloadingMedia - message.id
                mediaErrors = mediaErrors + (message.id to "Engine is not connected")
            }
        }
    }
    LaunchedEffect(chat.id, sendResults) {
        sendResults.collect { result ->
            if (result.chatId == chat.id) {
                sending = false
                sendError = if (result.ok) null else {
                    result.error.ifBlank { "Send failed" }
                }
            }
        }
    }
    LaunchedEffect(sending) {
        if (sending) {
            delay(SEND_TIMEOUT_MS)
            if (sending) {
                sending = false
                sendError = "No response from engine"
            }
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Paper.copy(alpha = 0.96f))
                .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconTile(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                tint = Ink
            )
            BrandAvatar(
                name = chat.name.ifBlank { chat.id },
                size = 40.dp,
                isGroup = chat.isGroup
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chat.name.ifBlank { chat.id },
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Green.copy(alpha = 0.65f),
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = if (chat.isGroup) "Group · synced cache" else "End-to-end encrypted",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconTile(
                imageVector = Icons.Rounded.Sync,
                contentDescription = "Sync chat",
                onClick = { onSyncChat(chat.id) },
                tint = Green
            )
        }
        HorizontalDivider(color = Line)

        ChatBackdrop(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BrandAvatar(
                        name = chat.name.ifBlank { chat.id },
                        size = 66.dp,
                        isGroup = chat.isGroup
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Loading messages…",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink
                    )
                    Text(
                        text = "The latest messages are synced from your linked session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Card.copy(alpha = 0.76f),
                                border = BorderStroke(1.dp, Line)
                            ) {
                                Text(
                                    text = dayChipLabel(messages.lastOrNull()?.timestamp ?: 0L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Muted,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    items(messages, key = { it.id }) { message ->
                        MessageBubble(
                            message = message,
                            mediaPath = mediaPaths[message.id],
                            downloading = downloadingMedia.contains(message.id),
                            mediaError = mediaErrors[message.id],
                            onOpenMedia = { mediaMessage, path ->
                                viewerMessageId = mediaMessage.id
                                viewerPath = path
                            },
                            onDownload = { requestDownload(message) }
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = Card,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                    maxLines = 4,
                    cursorBrush = SolidColor(Green),
                    decorationBox = { inner ->
                        if (draft.isBlank()) {
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Muted
                            )
                        }
                        inner()
                    }
                )
                if (sending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Green,
                        strokeWidth = 2.dp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            if (draft.isNotBlank() && !sending) Green
                            else PaperDeep
                        )
                        .clickable(enabled = draft.isNotBlank() && !sending) {
                            val text = draft.trim()
                            if (text.isEmpty()) return@clickable
                            sendError = null
                            if (onSendText(chat.id, text)) {
                                sending = true
                                draft = ""
                            } else {
                                sendError = "Engine is not connected"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = if (draft.isNotBlank() && !sending) Color.White else Muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        sendError?.let { error ->
            Text(
                text = error,
                color = Coral,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
        }
    }

    viewerPath?.let { path ->
        MediaViewerDialog(
            path = path,
            chatName = chat.name.ifBlank { chat.id },
            message = viewerMessage,
            onDismiss = {
                viewerPath = null
                viewerMessageId = null
            }
        )
    }
}

@Composable
private fun MessageBubble(
    message: MessageEntity,
    mediaPath: String?,
    downloading: Boolean,
    mediaError: String?,
    onOpenMedia: (MessageEntity, String) -> Unit,
    onDownload: () -> Unit
) {
    val isMedia = isMediaMessage(message.type)
    val thumbnail by produceState<ImageBitmap?>(
        initialValue = null,
        message.id,
        message.thumbnail
    ) {
        value = if (message.thumbnail.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) { decodeBase64Bitmap(message.thumbnail) }
        }
    }
    val fullImage by produceState<ImageBitmap?>(initialValue = null, mediaPath) {
        value = mediaPath?.takeIf { it.isNotBlank() }?.let { path ->
            withContext(Dispatchers.Default) { decodeFileBitmap(path) }
        }
    }
    val image = fullImage ?: thumbnail
    val canOpenImage = mediaPath != null && isImageMessage(message.type)
    val canDownloadImage = isDownloadableImage(message.type)
    val mediaAspect = if (message.mediaWidth > 0 && message.mediaHeight > 0) {
        message.mediaWidth.toFloat() / message.mediaHeight
    } else {
        1f
    }
    val maxWidth = if (message.type == "sticker") 150f else 258f
    val maxHeight = if (message.type == "sticker") 150f else 300f
    val imageWidth: Dp
    val imageHeight: Dp
    if (mediaAspect >= 1f) {
        imageWidth = maxWidth.dp
        imageHeight = (maxWidth / mediaAspect).coerceAtMost(maxHeight).dp
    } else {
        imageHeight = maxHeight.dp
        imageWidth = (maxHeight * mediaAspect).coerceAtMost(maxWidth).dp
    }
    val shape = if (message.fromMe) {
        RoundedCornerShape(topStart = 19.dp, topEnd = 19.dp, bottomStart = 19.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 19.dp, topEnd = 19.dp, bottomStart = 6.dp, bottomEnd = 19.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.fromMe) Mint else Card,
            shape = shape,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .widthIn(max = 290.dp)
            ) {
                when {
                    image != null -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(15.dp))
                                .clickable(
                                    enabled = canOpenImage ||
                                        (canDownloadImage && !downloading)
                                ) {
                                    if (canOpenImage) {
                                        onOpenMedia(message, mediaPath.orEmpty())
                                    } else {
                                        onDownload()
                                    }
                                }
                        ) {
                            Image(
                                bitmap = image,
                                contentDescription = mediaLabel(message.type),
                                modifier = Modifier
                                    .width(imageWidth)
                                    .height(imageHeight),
                                contentScale = ContentScale.Crop
                            )
                            if (isVideoLike(message.type)) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.52f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            if (downloading) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.58f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(7.dp)
                                ) {
                                    Text(
                                        text = "Downloading…",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    isMedia -> MediaPlaceholder(
                        message = message,
                        downloading = downloading,
                        canDownload = canDownloadImage,
                        onDownload = onDownload
                    )
                    else -> Text(
                        text = messageBody(message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                }
                val caption = message.body.trim()
                if (isMedia && caption.isNotBlank() && !caption.startsWith("/9j/")) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                }
                mediaError?.let { error ->
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = error,
                        color = Coral,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = messageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                    if (message.ack > 0) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = Green,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPlaceholder(
    message: MessageEntity,
    downloading: Boolean,
    canDownload: Boolean,
    onDownload: () -> Unit
) {
    val details = buildList {
        if (message.mediaDuration > 0) add(formatDuration(message.mediaDuration))
        if (message.fileName.isNotBlank()) add(message.fileName)
        if (message.mediaSize > 0) add(formatFileSize(message.mediaSize))
    }.joinToString(" · ")
    val icon = when (message.type) {
        "video", "ptv" -> Icons.Rounded.PlayArrow
        "ptt", "audio" -> Icons.Rounded.Mic
        "document" -> Icons.Rounded.Description
        else -> Icons.Rounded.AttachFile
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .clickable(enabled = canDownload && !downloading, onClick = onDownload),
        shape = RoundedCornerShape(15.dp),
        color = if (message.fromMe) Color.White.copy(alpha = 0.58f) else PaperDeep
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Green),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaLabel(message.type),
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink
                )
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when {
                    downloading -> Text(
                        text = "Downloading…",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                    canDownload -> Text(
                        text = "Tap to download",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green
                    )
                }
            }
            if (canDownload && !downloading) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Green,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
