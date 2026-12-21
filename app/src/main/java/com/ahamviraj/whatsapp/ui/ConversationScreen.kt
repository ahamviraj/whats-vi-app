package com.ahamviraj.whatsapp.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.emoji2.emojipicker.EmojiPickerView
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.MessageActionResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.theme.Amber
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.PaperDeep
import com.ahamviraj.whatsapp.ui.theme.Sky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun ConversationScreen(
    chat: ChatEntity,
    repository: ChatRepository,
    sendResults: SharedFlow<SendResult>,
    mediaResults: SharedFlow<MediaResult>,
    messageActionResults: SharedFlow<MessageActionResult>,
    callAvailable: Boolean,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onSyncChat: (String) -> Unit,
    onSendText: (String, String, String?) -> String?,
    onForwardMessage: (String, String, String) -> Boolean,
    onReactMessage: (String, String, String) -> Boolean,
    onDeleteMessage: (String, String, Boolean) -> Boolean,
    onSendMedia: (
        String,
        String,
        String,
        String,
        String,
        Boolean,
        Boolean
    ) -> String?,
    onDownloadMedia: (String, String) -> String?,
    onStartCall: (String) -> Unit
) {
    val messages by remember(chat.id) {
        repository.observeMessages(chat.id)
    }.collectAsState(initial = emptyList())
    val forwardChats by remember {
        repository.observeChats()
    }.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var draft by rememberSaveable(chat.id) { mutableStateOf("") }
    var sending by remember(chat.id) { mutableStateOf(false) }
    var pendingTextRequestId by remember(chat.id) { mutableStateOf<String?>(null) }
    var sendError by remember(chat.id) { mutableStateOf<String?>(null) }
    var mediaPaths by remember(chat.id) {
        mutableStateOf(DownloadedMediaStore.load(context))
    }
    var mediaErrors by remember(chat.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var downloadingMedia by remember(chat.id) { mutableStateOf<Set<String>>(emptySet()) }
    var downloadRequests by remember(chat.id) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var viewerPath by remember { mutableStateOf<String?>(null) }
    var viewerMessageId by remember { mutableStateOf<String?>(null) }
    var mediaSending by remember(chat.id) { mutableStateOf(false) }
    var pendingMediaRequestId by remember(chat.id) { mutableStateOf<String?>(null) }
    var mediaSendError by remember(chat.id) { mutableStateOf<String?>(null) }
    var showEmojiPicker by rememberSaveable(chat.id) { mutableStateOf(false) }
    var showAttachMenu by rememberSaveable(chat.id) { mutableStateOf(false) }
    var actionMessage by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var replyTo by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var forwardingMessage by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var deletingMessage by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var actionError by remember(chat.id) { mutableStateOf<String?>(null) }
    var actionNotice by remember(chat.id) { mutableStateOf<String?>(null) }
    var recorder by remember(chat.id) { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember(chat.id) { mutableStateOf<File?>(null) }
    var recordingSeconds by remember(chat.id) { mutableStateOf(0) }
    val viewerMessage = messages.firstOrNull { it.id == viewerMessageId }
    val scope = rememberCoroutineScope()
    val haptics = rememberMotionHaptics()

    LaunchedEffect(chat.id) {
        onSyncChat(chat.id)
    }
    LaunchedEffect(chat.id, mediaResults) {
        mediaResults.collect { result ->
            if (result.messageId.isBlank()) return@collect
            val requestId = result.requestId
            if (requestId.isBlank()) return@collect
            val messageId = downloadRequests[requestId] ?: return@collect
            downloadRequests = downloadRequests - requestId
            downloadingMedia = downloadingMedia - messageId
            if (result.ok && result.path.isNotBlank()) {
                mediaPaths = mediaPaths + (messageId to result.path)
                DownloadedMediaStore.save(context, messageId, result.path)
                mediaErrors = mediaErrors - messageId
                if (result.mimeType.startsWith("image/")) {
                    viewerPath = result.path
                    viewerMessageId = messageId
                }
            } else {
                mediaErrors = mediaErrors + (
                    messageId to result.error.ifBlank { "Download failed" }
                    )
            }
        }
    }
    val requestDownload: (MessageEntity) -> Unit = { message ->
        if (!downloadingMedia.contains(message.id) && !mediaPaths.containsKey(message.id)) {
            downloadingMedia = downloadingMedia + message.id
            mediaErrors = mediaErrors - message.id
            val requestId = onDownloadMedia(chat.id, message.id)
            if (requestId == null) {
                downloadingMedia = downloadingMedia - message.id
                mediaErrors = mediaErrors + (message.id to "Engine is not connected")
            } else {
                downloadRequests = downloadRequests + (requestId to message.id)
            }
        }
    }
    val sendPickedMedia: (Uri?, Boolean, Boolean) -> Unit = { uri, asVoice, asDocument ->
        if (uri == null || mediaSending) {
            Unit
        } else {
            scope.launch {
                mediaSending = true
                mediaSendError = null
                val media = prepareOutgoingMedia(context, uri)
                if (media == null) {
                    mediaSending = false
                    mediaSendError = "Could not read the selected file"
                } else {
                    val caption = if (asVoice) "" else draft.trim()
                    val requestId = onSendMedia(
                        chat.id,
                        media.file.absolutePath,
                        media.mimeType,
                        media.fileName,
                        caption,
                        asVoice,
                        asDocument
                    )
                    if (requestId != null) {
                        pendingMediaRequestId = requestId
                        draft = ""
                    } else {
                        mediaSending = false
                        mediaSendError = "Engine is not connected"
                    }
                }
            }
        }
    }

    val startVoiceRecording: () -> Unit = {
        if (recorder != null || mediaSending) {
            Unit
        } else {
            val file = newVoiceRecordingFile(context)
            val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            try {
                newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                newRecorder.setAudioEncodingBitRate(64_000)
                newRecorder.setAudioSamplingRate(44_100)
                newRecorder.setOutputFile(file.absolutePath)
                newRecorder.prepare()
                newRecorder.start()
                recordingFile = file
                recordingSeconds = 0
                recorder = newRecorder
                mediaSendError = null
            } catch (t: Throwable) {
                newRecorder.release()
                file.delete()
                mediaSendError = "Could not start recording"
            }
        }
    }

    val stopVoiceRecording: () -> Unit = {
        val current = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        if (current != null && file != null) {
            try {
                current.stop()
            } catch (t: Throwable) {
                file.delete()
                mediaSendError = "Recording was too short"
            } finally {
                current.release()
            }
            if (file.isFile && file.length() > 0L) {
                mediaSending = true
                mediaSendError = null
                val requestId = onSendMedia(
                    chat.id,
                    file.absolutePath,
                    "audio/mp4",
                    file.name,
                    "",
                    true,
                    false
                )
                if (requestId != null) {
                    pendingMediaRequestId = requestId
                } else {
                    mediaSending = false
                    mediaSendError = "Engine is not connected"
                }
            }
        }
    }

    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            mediaSendError = "Microphone permission is required"
        }
    }
    val requestVoiceRecording: () -> Unit = {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            startVoiceRecording()
        } else {
            recordPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> sendPickedMedia(uri, false, false) }
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> sendPickedMedia(uri, false, true) }
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> sendPickedMedia(uri, false, false) }

    DisposableEffect(chat.id) {
        onDispose {
            recorder?.let { current ->
                try {
                    current.stop()
                } catch (_: Throwable) {
                }
                current.release()
            }
            recorder = null
            recordingFile?.delete()
            recordingFile = null
        }
    }

    LaunchedEffect(recorder) {
        if (recorder == null) return@LaunchedEffect
        while (recorder != null) {
            delay(1000L)
            recordingSeconds += 1
        }
    }

    LaunchedEffect(chat.id, messageActionResults) {
        messageActionResults.collect { result ->
            if (result.chatId != chat.id) return@collect
            if (result.ok) {
                actionError = null
                actionNotice = when (result.action) {
                    "forward" -> "Message forwarded"
                    "react" -> "Reaction sent"
                    "delete" -> "Message deleted"
                    else -> null
                }
            } else {
                actionNotice = null
                actionError = result.error.ifBlank { "Action failed" }
            }
        }
    }
    LaunchedEffect(actionNotice) {
        if (actionNotice != null) {
            delay(2200L)
            actionNotice = null
        }
    }
    LaunchedEffect(chat.id, sendResults) {
        sendResults.collect { result ->
            if (result.chatId != chat.id) return@collect
            val requestId = result.requestId
            if (requestId.isBlank()) return@collect
            if (requestId == pendingTextRequestId) {
                pendingTextRequestId = null
                sending = false
                sendError = if (result.ok) null else {
                    result.error.ifBlank { "Send failed" }
                }
            } else if (requestId == pendingMediaRequestId) {
                pendingMediaRequestId = null
                mediaSending = false
                mediaSendError = if (result.ok) null else {
                    result.error.ifBlank { "Media send failed" }
                }
            }
        }
    }
    LaunchedEffect(pendingTextRequestId) {
        val requestId = pendingTextRequestId ?: return@LaunchedEffect
        delay(SEND_TIMEOUT_MS)
        if (pendingTextRequestId == requestId) {
            pendingTextRequestId = null
            sending = false
            sendError = "No response from engine"
        }
    }
    LaunchedEffect(pendingMediaRequestId) {
        val requestId = pendingMediaRequestId ?: return@LaunchedEffect
        delay(MEDIA_SEND_TIMEOUT_MS)
        if (pendingMediaRequestId == requestId) {
            pendingMediaRequestId = null
            mediaSending = false
            mediaSendError = "No response from engine"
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
                tint = Ink,
                modifier = Modifier.pressScale(pressedScale = 0.92f)
            )
            BrandAvatar(
                name = chat.name.ifBlank { chat.id },
                size = 40.dp,
                isGroup = chat.isGroup,
                avatarUrl = chat.avatarUrl,
                modifier = Modifier
                    .pressScale(pressedScale = 0.94f)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenProfile)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .pressScale(pressedScale = 0.98f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenProfile)
            ) {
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
                        imageVector = if (chat.isChannel) {
                            Icons.Rounded.Campaign
                        } else {
                            Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = Green.copy(alpha = 0.65f),
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = when {
                            chat.isChannel -> "Channel · synced cache"
                            chat.isGroup -> "Group · synced cache"
                            else -> "End-to-end encrypted"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!chat.isGroup && !chat.isChannel) {
                IconTile(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Voice call",
                    onClick = { onStartCall(chat.id) },
                    tint = if (callAvailable) Green else Muted,
                    modifier = Modifier.pressScale(pressedScale = 0.92f)
                )
            }
            IconTile(
                imageVector = Icons.Rounded.Sync,
                contentDescription = "Sync chat",
                onClick = { onSyncChat(chat.id) },
                tint = Green,
                modifier = Modifier.pressScale(pressedScale = 0.92f)
            )
        }
        HorizontalDivider(color = Line)

        ChatBackdrop(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = messages.isEmpty(),
                transitionSpec = {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140))
                },
                label = "messagesState"
            ) { empty ->
                if (empty) {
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
                            isGroup = chat.isGroup,
                            avatarUrl = chat.avatarUrl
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
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    fadeOutSpec = tween(160)
                                ),
                                message = message,
                                mediaPath = mediaPaths[message.id],
                                downloading = downloadingMedia.contains(message.id),
                                mediaError = mediaErrors[message.id],
                                onOpenMedia = { mediaMessage, path ->
                                    viewerMessageId = mediaMessage.id
                                    viewerPath = path
                                },
                                onDownload = { requestDownload(message) },
                                onLongPress = {
                                    actionMessage = message
                                    showEmojiPicker = false
                                    showAttachMenu = false
                                    actionError = null
                                },
                                onReply = {
                                    replyTo = message
                                    actionMessage = null
                                    showEmojiPicker = false
                                    showAttachMenu = false
                                    actionError = null
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showEmojiPicker,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                expandFrom = Alignment.Bottom
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Bottom
            ) + fadeOut(tween(120))
        ) {
            EmojiPickerPanel(
                onPick = { emoji -> draft += emoji },
                onClose = { showEmojiPicker = false }
            )
        }
        AnimatedVisibility(
            visible = showAttachMenu,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                expandFrom = Alignment.Bottom
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Bottom
            ) + fadeOut(tween(120))
        ) {
            AttachmentMenu(
                onPhoto = {
                    showAttachMenu = false
                    imagePicker.launch("image/*")
                },
                onDocument = {
                    showAttachMenu = false
                    documentPicker.launch(arrayOf("*/*"))
                },
                onAudio = {
                    showAttachMenu = false
                    audioPicker.launch(arrayOf("audio/*"))
                }
            )
        }
        AnimatedContent(
            targetState = actionMessage,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200))) togetherWith
                    (fadeOut(tween(130)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)))
            },
            label = "messageActions"
        ) { selected ->
            if (selected != null) {
                MessageActionsSheet(
                    message = selected,
                    onReply = {
                        replyTo = selected
                        actionMessage = null
                    },
                    onReact = { reaction ->
                        actionMessage = null
                        actionError = null
                        if (!onReactMessage(chat.id, selected.id, reaction)) {
                            actionError = "Engine is not connected"
                        }
                    },
                    onCopy = {
                        val copyText = messageCopyableText(selected)
                        actionMessage = null
                        if (copyText == null) {
                            actionNotice = null
                            actionError = "Nothing to copy"
                        } else {
                            try {
                                val clipboard = context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                                ) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("Whats Vi message", copyText)
                                )
                                actionError = null
                                actionNotice = "Copied to clipboard"
                            } catch (_: Throwable) {
                                actionNotice = null
                                actionError = "Could not copy message"
                            }
                        }
                    },
                    onForward = {
                        actionMessage = null
                        forwardingMessage = selected
                        actionError = null
                    },
                    onDelete = {
                        actionMessage = null
                        deletingMessage = selected
                        actionError = null
                    },
                    onDismiss = { actionMessage = null }
                )
            }
        }
        if (chat.isChannel) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = BorderStroke(1.dp, Line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = Green,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Channel updates are read-only",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }
            }
        } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = Card,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            ) {
                AnimatedContent(
                    targetState = replyTo,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 2 }) togetherWith
                            (fadeOut(tween(120)) + slideOutVertically(tween(140)) { -it / 3 })
                    },
                    label = "replyPreview"
                ) { replied ->
                    if (replied != null) {
                        ReplyPreview(
                            message = replied,
                            onCancel = { replyTo = null }
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    IconTile(
                        imageVector = Icons.Rounded.EmojiEmotions,
                        contentDescription = "Emoji",
                        onClick = {
                            showEmojiPicker = !showEmojiPicker
                            showAttachMenu = false
                        },
                        modifier = Modifier.pressScale(pressedScale = 0.92f),
                        size = 34.dp,
                        corner = 12.dp,
                        container = if (showEmojiPicker) Mint else Color.Transparent,
                        tint = if (showEmojiPicker) Green else Muted,
                        iconSize = 18.dp
                    )
                    IconTile(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Attach",
                        onClick = {
                            showAttachMenu = !showAttachMenu
                            showEmojiPicker = false
                        },
                        modifier = Modifier.pressScale(pressedScale = 0.92f),
                        size = 34.dp,
                        corner = 12.dp,
                        container = if (showAttachMenu) Mint else Color.Transparent,
                        tint = if (showAttachMenu) Green else Muted,
                        iconSize = 18.dp
                    )
                    AnimatedContent(
                        targetState = recorder != null,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            (fadeIn(tween(170)) + slideInVertically(tween(190)) { it / 4 }) togetherWith
                                (fadeOut(tween(110)) + slideOutVertically(tween(130)) { -it / 4 })
                        },
                        label = "inputMode"
                    ) { recording ->
                        if (recording) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecordingPulseDot()
                                Text(
                                    text = "Recording ${formatDuration(recordingSeconds)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Ink
                                )
                                Text(
                                    text = "Tap stop to send",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Muted
                                )
                            }
                        } else {
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                modifier = Modifier.fillMaxWidth(),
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
                        }
                    }
                    AnimatedVisibility(
                        visible = sending || mediaSending,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Green,
                            strokeWidth = 2.dp
                        )
                    }
                    AnimatedContent(
                        targetState = draft.isNotBlank() && recorder == null,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "sendOrMic"
                    ) { showSend ->
                        if (showSend) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .pressScale(
                                        enabled = !sending && !mediaSending,
                                        pressedScale = 0.9f
                                    )
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(if (!sending && !mediaSending) Green else PaperDeep)
                                    .clickable(enabled = !sending && !mediaSending) {
                                        val text = draft.trim()
                                        if (text.isEmpty()) return@clickable
                                        sendError = null
                                        mediaSendError = null
                                        val requestId = onSendText(chat.id, text, replyTo?.id)
                                        if (requestId != null) {
                                            pendingTextRequestId = requestId
                                            sending = true
                                            draft = ""
                                            replyTo = null
                                        } else {
                                            sendError = "Engine is not connected"
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = if (!sending && !mediaSending) Color.White else Muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .pressScale(
                                        enabled = !sending && !mediaSending,
                                        pressedScale = 0.9f
                                    )
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(if (recorder != null) Coral else PaperDeep)
                                    .clickable(enabled = !sending && !mediaSending) {
                                        if (recorder != null) {
                                            stopVoiceRecording()
                                        } else {
                                            requestVoiceRecording()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (recorder != null) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (recorder != null) "Stop recording" else "Record voice note",
                                    tint = if (recorder != null) Color.White else Muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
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
        mediaSendError?.let { error ->
            Text(
                text = error,
                color = Coral,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
        }
        actionError?.let { error ->
            Text(
                text = error,
                color = Coral,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
        }
        actionNotice?.let { notice ->
            Text(
                text = notice,
                color = Green,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
        }
    }

    forwardingMessage?.let { message ->
        ForwardPickerDialog(
            chats = forwardChats,
            currentChatId = chat.id,
            onPick = { target ->
                forwardingMessage = null
                actionError = null
                if (!onForwardMessage(chat.id, message.id, target.id)) {
                    actionError = "Engine is not connected"
                }
            },
            onDismiss = { forwardingMessage = null }
        )
    }

    deletingMessage?.let { message ->
        DeleteMessageDialog(
            message = message,
            onDeleteForMe = {
                deletingMessage = null
                actionError = null
                if (!onDeleteMessage(chat.id, message.id, false)) {
                    actionError = "Engine is not connected"
                }
            },
            onDeleteForEveryone = {
                deletingMessage = null
                actionError = null
                if (!onDeleteMessage(chat.id, message.id, true)) {
                    actionError = "Engine is not connected"
                }
            },
            onDismiss = { deletingMessage = null }
        )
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

private val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

private fun messageCopyableText(message: MessageEntity): String? {
    val raw = message.body.trim()
    if (raw.isNotEmpty() && !raw.startsWith("/9j/") && !raw.startsWith("data:image/")) {
        return raw
    }
    val caption = message.caption.trim()
    if (caption.isNotEmpty()) return caption
    return null
}

@Composable
private fun ReplyPreview(
    message: MessageEntity,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Green)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (message.fromMe) "Replying to your message" else "Replying to message",
                style = MaterialTheme.typography.labelSmall,
                color = Green
            )
            Text(
                text = messageBody(message).ifBlank { mediaLabel(message.type) },
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconTile(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cancel reply",
            onClick = onCancel,
            modifier = Modifier.pressScale(pressedScale = 0.9f),
            size = 28.dp,
            corner = 9.dp,
            container = Color.Transparent,
            tint = Muted,
            iconSize = 15.dp
        )
    }
}

@Composable
private fun RecordingPulseDot() {
    val transition = rememberInfiniteTransition(label = "recordingPulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recordingDotAlpha"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .graphicsLayer { alpha = pulse }
            .clip(CircleShape)
            .background(Coral)
    )
}

@Composable
private fun MessageActionsSheet(
    message: MessageEntity,
    onReply: () -> Unit,
    onReact: (String) -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val canCopy = messageCopyableText(message) != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Message actions",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink
                    )
                    Text(
                        text = messageBody(message).ifBlank { mediaLabel(message.type) },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconTile(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close actions",
                    onClick = onDismiss,
                    modifier = Modifier.pressScale(pressedScale = 0.9f),
                    size = 30.dp,
                    corner = 10.dp,
                    container = Color.Transparent,
                    tint = Muted,
                    iconSize = 16.dp
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickReactions.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pressScale(pressedScale = 0.82f)
                            .clip(CircleShape)
                            .clickable { onReact(emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 21.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.92f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onReact("") }
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                }
            }
            HorizontalDivider(color = Line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentChoice(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = "Reply",
                    color = Green,
                    onClick = onReply
                )
                if (canCopy) {
                    AttachmentChoice(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy",
                        color = Sky,
                        onClick = onCopy
                    )
                }
                AttachmentChoice(
                    icon = Icons.Rounded.Share,
                    label = "Forward",
                    color = Amber,
                    onClick = onForward
                )
                AttachmentChoice(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    color = Coral,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun ForwardPickerDialog(
    chats: List<ChatEntity>,
    currentChatId: String,
    onPick: (ChatEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.enterAppear(
                scaleFrom = 0.92f,
                slideYFrom = 12.dp,
                durationMillis = 220
            ),
            shape = RoundedCornerShape(24.dp),
            color = Paper,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Forward to",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
                Spacer(Modifier.height(10.dp))
                if (chats.isEmpty()) {
                    Text(
                        text = "No chats available",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(chats, key = { it.id }) { target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(pressedScale = 0.98f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPick(target) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BrandAvatar(
                                    name = target.name.ifBlank { target.id },
                                    size = 40.dp,
                                    isGroup = target.isGroup,
                                    avatarUrl = target.avatarUrl
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.name.ifBlank { target.id },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (target.isGroup) "Group" else "Chat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Muted
                                    )
                                }
                                if (target.id == currentChatId) {
                                    Text(
                                        text = "Current",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Green
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(pressedScale = 0.97f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = Muted
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteMessageDialog(
    message: MessageEntity,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.enterAppear(
                scaleFrom = 0.92f,
                slideYFrom = 12.dp,
                durationMillis = 220
            ),
            shape = RoundedCornerShape(24.dp),
            color = Paper,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Delete message?",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (message.fromMe) {
                        "Delete this message for everyone, or only from this device."
                    } else {
                        "Delete this message from this device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(12.dp))
                if (message.fromMe) {
                    DialogAction(
                        label = "Delete for everyone",
                        color = Coral,
                        onClick = onDeleteForEveryone
                    )
                }
                DialogAction(
                    label = "Delete for me",
                    color = Ink,
                    onClick = onDeleteForMe
                )
                DialogAction(
                    label = "Cancel",
                    color = Muted,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun DialogAction(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

@Composable
private fun EmojiPickerPanel(
    onPick: (String) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 8.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Emoji",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    modifier = Modifier.weight(1f)
                )
                IconTile(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close emoji picker",
                    onClick = onClose,
                    modifier = Modifier.pressScale(pressedScale = 0.9f),
                    size = 30.dp,
                    corner = 10.dp,
                    container = Color.Transparent,
                    tint = Muted,
                    iconSize = 16.dp
                )
            }
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(252.dp),
                factory = { context ->
                    EmojiPickerView(context).apply {
                        emojiGridColumns = 8
                    }
                },
                update = { view ->
                    view.setOnEmojiPickedListener { item -> onPick(item.emoji) }
                }
            )
        }
    }
}

@Composable
private fun AttachmentMenu(
    onPhoto: () -> Unit,
    onDocument: () -> Unit,
    onAudio: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AttachmentChoice(
                icon = Icons.Rounded.Photo,
                label = "Photo",
                color = Green,
                onClick = onPhoto
            )
            AttachmentChoice(
                icon = Icons.Rounded.InsertDriveFile,
                label = "Document",
                color = Coral,
                onClick = onDocument
            )
            AttachmentChoice(
                icon = Icons.Rounded.Audiotrack,
                label = "Audio",
                color = Amber,
                onClick = onAudio
            )
        }
    }
}

@Composable
private fun AttachmentChoice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .pressScale(pressedScale = 0.92f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Ink
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: MessageEntity,
    mediaPath: String?,
    downloading: Boolean,
    mediaError: String?,
    onOpenMedia: (MessageEntity, String) -> Unit,
    onDownload: () -> Unit,
    onLongPress: () -> Unit,
    onReply: () -> Unit,
    modifier: Modifier = Modifier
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
    val swipeState = rememberSwipeToReplyState()
    val haptics = rememberMotionHaptics()
    val swipeDirection = if (message.fromMe) -1f else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .enterAppear(
                scaleFrom = 0.98f,
                slideYFrom = 10.dp,
                durationMillis = 220
            )
    ) {
        Box(
            modifier = Modifier
                .align(if (message.fromMe) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (message.fromMe) 0.dp else 8.dp,
                    end = if (message.fromMe) 8.dp else 0.dp
                )
                .size(30.dp)
                .graphicsLayer {
                    val p = swipeState.progress
                    alpha = p
                    val s = 0.6f + 0.4f * p
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(Green.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = "Reply",
                tint = Green,
                modifier = Modifier.size(16.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .swipeToReply(
                    state = swipeState,
                    direction = swipeDirection,
                    onReply = onReply
                ),
            horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start
        ) {
        Surface(
            modifier = Modifier
                .pressScale(pressedScale = 0.985f)
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptics.press()
                        onLongPress()
                    }
                ),
            color = if (message.fromMe) Mint else Card,
            shape = shape,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .widthIn(max = 290.dp)
            ) {
                when {
                    message.type == "ptt" || message.type == "audio" -> AudioBubble(
                        message = message,
                        mediaPath = mediaPath,
                        downloading = downloading,
                        onDownload = onDownload,
                        onLongPress = onLongPress
                    )
                    image != null -> {
                        Box(
                            modifier = Modifier
                                .pressScale(pressedScale = 0.97f)
                                .clip(RoundedCornerShape(15.dp))
                                .combinedClickable(
                                    enabled = true,
                                    onClick = {
                                        if (canOpenImage) {
                                            onOpenMedia(message, mediaPath.orEmpty())
                                        } else if (canDownloadImage && !downloading) {
                                            onDownload()
                                        }
                                    },
                                    onLongClick = {
                                        haptics.press()
                                        onLongPress()
                                    }
                                )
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
                        mediaPath = mediaPath,
                        downloading = downloading,
                        canDownload = canDownloadImage,
                        onDownload = onDownload,
                        onLongPress = onLongPress
                    )
                    else -> LinkifiedText(
                        text = messageBody(message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                }
                val caption = message.body.trim()
                if (isMedia && caption.isNotBlank() && !caption.startsWith("/9j/")) {
                    Spacer(Modifier.height(5.dp))
                    LinkifiedText(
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
                if (message.reactions.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    MessageReactionBadges(
                        message = message,
                        modifier = Modifier.align(Alignment.Start)
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioBubble(
    message: MessageEntity,
    mediaPath: String?,
    downloading: Boolean,
    onDownload: () -> Unit,
    onLongPress: () -> Unit
) {
    val path = mediaPath.orEmpty()
    val ready = path.isNotBlank()
    var playing by remember(message.id) { mutableStateOf(false) }
    var player by remember(message.id) { mutableStateOf<MediaPlayer?>(null) }
    val haptics = rememberMotionHaptics()

    fun stop() {
        player?.let {
            try {
                it.stop()
            } catch (_: Throwable) {
            }
            it.release()
        }
        player = null
        playing = false
    }

    DisposableEffect(message.id, mediaPath) {
        onDispose { stop() }
    }

    val details = buildList {
        if (message.mediaDuration > 0) add(formatDuration(message.mediaDuration))
        if (message.mediaSize > 0) add(formatFileSize(message.mediaSize))
    }.joinToString(" · ")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f)
            .clip(RoundedCornerShape(15.dp))
            .combinedClickable(
                enabled = true,
                onClick = {
                    if (!ready) {
                        if (!downloading) {
                            onDownload()
                        }
                        return@combinedClickable
                    }
                    if (playing) {
                        stop()
                        return@combinedClickable
                    }
                    try {
                        val mp = MediaPlayer()
                        mp.setDataSource(path)
                        mp.prepare()
                        mp.setOnCompletionListener {
                            playing = false
                            it.release()
                            if (player === it) player = null
                        }
                        mp.start()
                        player = mp
                        playing = true
                    } catch (t: Throwable) {
                        stop()
                    }
                },
                onLongClick = {
                    haptics.press()
                    onLongPress()
                }
            ),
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
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Green),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Stop audio" else "Play audio",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (message.type == "ptt") "Voice note" else "Audio",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink
                )
                Text(
                    text = when {
                        downloading -> "Downloading…"
                        ready -> details.ifBlank { "Tap to play" }
                        else -> "Tap to download"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            if (ready) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = Green,
                    modifier = Modifier.size(17.dp)
                )
            } else if (!downloading) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Green,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaPlaceholder(
    message: MessageEntity,
    mediaPath: String?,
    downloading: Boolean,
    canDownload: Boolean,
    onDownload: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberMotionHaptics()
    val downloaded = !mediaPath.isNullOrBlank()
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
            .pressScale(pressedScale = 0.98f)
            .clip(RoundedCornerShape(15.dp))
            .combinedClickable(
                enabled = true,
                onClick = {
                    if (downloaded) {
                        openLocalFile(context, mediaPath.orEmpty(), message.mimeType)
                    } else if (canDownload && !downloading) {
                        onDownload()
                    }
                },
                onLongClick = {
                    haptics.press()
                    onLongPress()
                }
            ),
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
                    downloaded -> Text(
                        text = "Saved · tap to open",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green
                    )
                    canDownload -> Text(
                        text = "Tap to download",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green
                    )
                }
            }
            if (downloaded) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = Green,
                    modifier = Modifier.size(18.dp)
                )
            } else if (canDownload && !downloading) {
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
