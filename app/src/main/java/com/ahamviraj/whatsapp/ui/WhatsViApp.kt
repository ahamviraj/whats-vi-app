package com.ahamviraj.whatsapp.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.SearchResult
import com.ahamviraj.whatsapp.core.db.SearchResultKind
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.data.ChatRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsViApp(
    engineState: EngineUiState,
    chatRepository: ChatRepository,
    sendResults: SharedFlow<SendResult>,
    notificationsAllowed: Boolean,
    openChatId: String?,
    onOpenChatConsumed: () -> Unit,
    onActiveChatChanged: (String?) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit,
    onSyncChat: (String) -> Unit,
    onSendText: (String, String) -> Boolean
) {
    var selectedChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val chats by chatRepository.observeChats().collectAsState(initial = emptyList())
    val selectedChat = chats.firstOrNull { it.id == selectedChatId }
    val qrText = engineState.qr
    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, qrText) {
        value = if (qrText.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) { QrCode.generate(qrText, QR_SIZE_PX) }
        }
    }

    LaunchedEffect(openChatId) {
        val id = openChatId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        selectedChatId = id
        showDiagnostics = false
        onOpenChatConsumed()
    }
    LaunchedEffect(selectedChatId) {
        onActiveChatChanged(selectedChatId)
    }

    val title = when {
        showDiagnostics -> "Diagnostics"
        qrText != null -> "Link device"
        selectedChat != null -> selectedChat.name.ifBlank { "Chat" }
        chats.isNotEmpty() -> "Chats"
        else -> "Whats Vi App"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    when {
                        showDiagnostics -> TextButton(onClick = { showDiagnostics = false }) {
                            Text("Back")
                        }
                        selectedChat != null -> TextButton(onClick = { selectedChatId = null }) {
                            Text("Back")
                        }
                    }
                },
                actions = {
                    if (!showDiagnostics && selectedChat == null) {
                        TextButton(onClick = onSyncNow) { Text("Sync") }
                        if (engineState.state == "stopped") {
                            TextButton(onClick = onStartEngine) { Text("Start") }
                        } else {
                            TextButton(onClick = onStopEngine) { Text("Stop") }
                        }
                        TextButton(onClick = { showDiagnostics = true }) { Text("Diag") }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                showDiagnostics -> DiagnosticsScreen(
                    engineState = engineState,
                    notificationsAllowed = notificationsAllowed,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onStartEngine = onStartEngine,
                    onStopEngine = onStopEngine,
                    onSyncNow = onSyncNow
                )
                qrText != null -> QrContent(qrBitmap)
                selectedChat != null -> ConversationScreen(
                    chat = selectedChat,
                    repository = chatRepository,
                    sendResults = sendResults,
                    onSyncChat = onSyncChat,
                    onSendText = onSendText
                )
                selectedChatId != null -> OpeningChatScreen(
                    chatId = selectedChatId.orEmpty(),
                    onSyncChat = onSyncChat
                )
                chats.isNotEmpty() -> ChatListScreen(
                    chats = chats,
                    engineState = engineState,
                    notificationsAllowed = notificationsAllowed,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    repository = chatRepository,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onOpenChat = { selectedChatId = it }
                )
                engineState.storeReady -> LinkedEmptyScreen(engineState)
                else -> IdleScreen(
                    engineState = engineState,
                    onStartEngine = onStartEngine,
                    onStopEngine = onStopEngine,
                    onSyncNow = onSyncNow
                )
            }
        }
    }
}

@Composable
private fun QrContent(bitmap: ImageBitmap?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "WhatsApp login QR code",
                modifier = Modifier.size(280.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Scan this QR code from WhatsApp on your phone",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "WhatsApp → Linked devices → Link a device",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                text = "Generating QR code…",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun IdleScreen(
    engineState: EngineUiState,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Unofficial WhatsApp Web client",
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Engine: ${statusLabel(engineState.state, hasQr = false, linked = false)}",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = statsLine(engineState),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onStartEngine) { Text("Start engine") }
            OutlinedButton(onClick = onStopEngine) { Text("Stop") }
            OutlinedButton(onClick = onSyncNow) { Text("Sync") }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "The QR code will appear here once WhatsApp Web loads.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun LinkedEmptyScreen(engineState: EngineUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "WhatsApp Web is linked",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Waiting for chats to sync…",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = statsLine(engineState),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun ChatListScreen(
    chats: List<ChatEntity>,
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    repository: ChatRepository,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit
) {
    var searchResults by remember { mutableStateOf(emptyList<SearchResult>()) }
    var searchLoading by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            searchResults = emptyList()
            searchLoading = false
            return@LaunchedEffect
        }
        searchLoading = true
        delay(250)
        searchResults = try {
            repository.search(query)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            emptyList()
        }
        searchLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!notificationsAllowed) {
            NotificationBanner(onOpenNotificationSettings)
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = "Engine: ${
                    statusLabel(
                        state = engineState.state,
                        hasQr = false,
                        linked = engineState.storeReady
                    )
                } · ${chats.size} chats · ${engineState.messageCount} messages",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search chats and messages") },
            singleLine = true,
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    TextButton(onClick = { onSearchQueryChange("") }) {
                        Text("Clear")
                    }
                }
            }
        )
        if (searchQuery.isBlank()) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(chats, key = { it.id }) { chat ->
                    ChatRow(chat = chat, onClick = { onOpenChat(chat.id) })
                    HorizontalDivider()
                }
            }
        } else {
            SearchResultsList(
                query = searchQuery.trim(),
                results = searchResults,
                loading = searchLoading,
                onOpenChat = onOpenChat
            )
        }
    }
}

@Composable
private fun SearchResultsList(
    query: String,
    results: List<SearchResult>,
    loading: Boolean,
    onOpenChat: (String) -> Unit
) {
    when {
        loading && results.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Searching…", style = MaterialTheme.typography.bodyMedium)
        }
        results.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No matches for \"$query\"",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(
                items = results,
                key = {
                    if (it.kind == SearchResultKind.CHAT) {
                        "chat-${it.chatId}"
                    } else {
                        "message-${it.messageId ?: it.chatId}-${it.timestamp}"
                    }
                }
            ) { result ->
                SearchResultRow(
                    result = result,
                    query = query,
                    onClick = { onOpenChat(result.chatId) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SearchResultRow(result: SearchResult, query: String, onClick: () -> Unit) {
    val title = result.chatName.ifBlank { result.chatId }
    val snippet = when {
        result.kind == SearchResultKind.CHAT -> {
            chatPreviewText(result.body).ifBlank { "Open chat" }
        }
        result.body.isNotBlank() -> searchSnippet(chatPreviewText(result.body), query)
        else -> typeLabel(result.type)
    }
    val preview = if (result.fromMe) "You: $snippet" else snippet
    ListItem(
        leadingContent = { InitialAvatar(title) },
        headlineContent = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Column {
                Text(
                    text = if (result.kind == SearchResultKind.CHAT) {
                        "Chat"
                    } else {
                        "Message"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = preview,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailingContent = {
            Text(
                text = relativeTime(result.timestamp),
                style = MaterialTheme.typography.labelSmall
            )
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun InitialAvatar(name: String, size: Dp = 40.dp) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = name.trim().take(1).uppercase().ifBlank { "?" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ChatRow(chat: ChatEntity, onClick: () -> Unit) {
    val time = remember(chat.timestamp) { relativeTime(chat.timestamp) }
    val previewBody = chatPreviewText(chat.lastMessageText)
    val preview = when {
        previewBody.isNotBlank() && chat.lastMessageFromMe -> "You: $previewBody"
        previewBody.isNotBlank() -> previewBody
        chat.unreadCount > 0 -> "New messages"
        else -> "No messages yet"
    }
    ListItem(
        leadingContent = { InitialAvatar(chat.name) },
        headlineContent = {
            Text(
                text = chat.name.ifBlank { chat.id },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (chat.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        supportingContent = {
            Text(
                text = preview,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(text = time, style = MaterialTheme.typography.labelSmall)
                if (chat.unreadCount > 0) {
                    Spacer(Modifier.height(4.dp))
                    Badge { Text(chat.unreadCount.toString()) }
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun NotificationBanner(onOpenNotificationSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notifications are off",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Enable them to get new message alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            TextButton(onClick = onOpenNotificationSettings) {
                Text("Enable")
            }
        }
    }
}

@Composable
private fun OpeningChatScreen(chatId: String, onSyncChat: (String) -> Unit) {
    LaunchedEffect(chatId) { onSyncChat(chatId) }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Opening chat…",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun DiagnosticsScreen(
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DiagnosticCard(title = "Engine") {
                DiagnosticRow("State", engineState.state)
                DiagnosticRow(
                    "Store",
                    if (engineState.storeReady) "ready" else "not ready"
                )
                DiagnosticRow("Chats", engineState.chatCount.toString())
                DiagnosticRow("Messages", engineState.messageCount.toString())
                DiagnosticRow(
                    "Process",
                    engineState.enginePid.takeIf { it > 0 }?.toString() ?: "—"
                )
                DiagnosticRow("App visible", if (engineState.appVisible) "yes" else "no")
                DiagnosticRow("Active chat", engineState.activeChatId ?: "—")
                DiagnosticRow(
                    "QR",
                    if (engineState.qr != null) "waiting for scan" else "—"
                )
            }
        }
        item {
            DiagnosticCard(title = "Last event") {
                DiagnosticRow("Type", engineState.lastEvent.ifBlank { "—" })
                DiagnosticRow("When", eventAge(engineState.lastEventAt))
                DiagnosticRow("Last error", engineState.lastError.ifBlank { "None" })
            }
        }
        item {
            DiagnosticCard(title = "Notifications") {
                DiagnosticRow(
                    "Permission",
                    if (notificationsAllowed) "enabled" else "blocked"
                )
                if (!notificationsAllowed) {
                    TextButton(onClick = onOpenNotificationSettings) {
                        Text("Open notification settings")
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSyncNow) { Text("Sync now") }
                if (engineState.state == "stopped") {
                    Button(onClick = onStartEngine) { Text("Start") }
                } else {
                    OutlinedButton(onClick = onStopEngine) { Text("Stop") }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ConversationScreen(
    chat: ChatEntity,
    repository: ChatRepository,
    sendResults: SharedFlow<SendResult>,
    onSyncChat: (String) -> Unit,
    onSendText: (String, String) -> Boolean
) {
    val messages by remember(chat.id) {
        repository.observeMessages(chat.id)
    }.collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    var draft by rememberSaveable(chat.id) { mutableStateOf("") }
    var sending by remember(chat.id) { mutableStateOf(false) }
    var sendError by remember(chat.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(chat.id) {
        onSyncChat(chat.id)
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
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading messages…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(messages, key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                }
            }
        }

        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message") },
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val text = draft.trim()
                        if (text.isEmpty() || sending) return@Button
                        sendError = null
                        if (onSendText(chat.id, text)) {
                            sending = true
                            draft = ""
                        } else {
                            sendError = "Engine is not connected"
                        }
                    },
                    enabled = draft.isNotBlank() && !sending
                ) {
                    Text(if (sending) "Sending…" else "Send")
                }
            }
            sendError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: MessageEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.fromMe) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(12.dp),
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .widthIn(max = 300.dp)
            ) {
                Text(
                    text = message.body.ifBlank { typeLabel(message.type) },
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = messageTime(message.timestamp, message.ack),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun messageTime(timestamp: Long, ack: Int): String {
    val context = LocalContext.current
    return remember(timestamp, ack) {
        if (timestamp <= 0) {
            ""
        } else {
            val time = DateFormat.getTimeFormat(context).format(Date(timestamp * 1000))
            if (ack > 0) "✓ $time" else time
        }
    }
}

private fun eventAge(timestampMs: Long): String {
    if (timestampMs <= 0L) return "—"
    return DateUtils.getRelativeTimeSpanString(
        timestampMs,
        System.currentTimeMillis(),
        DateUtils.SECOND_IN_MILLIS
    ).toString()
}

private fun relativeTime(timestamp: Long): String {
    if (timestamp <= 0) return ""
    return DateUtils.getRelativeTimeSpanString(
        timestamp * 1000,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
}

private fun chatPreviewText(raw: String): String {
    if (raw.length < 3 || !raw.startsWith("[") || !raw.endsWith("]")) return raw
    return typeLabel(raw.substring(1, raw.length - 1))
}

private fun searchSnippet(body: String, query: String, maxLength: Int = 90): String {
    val text = body.replace(Regex("\\s+"), " ").trim()
    if (text.length <= maxLength) return text
    val index = text.indexOf(query, ignoreCase = true)
    if (index < 0) return text.take(maxLength).trimEnd() + "…"
    val start = (index - maxLength / 3).coerceAtLeast(0)
    val end = (start + maxLength).coerceAtMost(text.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < text.length) "…" else ""
    return prefix + text.substring(start, end).trim() + suffix
}

private fun typeLabel(type: String): String = when (type) {
    "chat" -> "[Message]"
    "image" -> "[Photo]"
    "video" -> "[Video]"
    "ptt" -> "[Voice message]"
    "audio" -> "[Audio]"
    "document" -> "[Document]"
    "sticker" -> "[Sticker]"
    "location" -> "[Location]"
    "vcard" -> "[Contact]"
    "call_log" -> "[Call]"
    "gp2" -> "[Group update]"
    "e2e_notification" -> "[Security notice]"
    "notification" -> "[Notification]"
    else -> "[$type]"
}

private fun statsLine(engineState: EngineUiState): String = buildString {
    append("Store: ")
    append(if (engineState.storeReady) "ready" else "not ready")
    append(" · Chats: ")
    append(engineState.chatCount)
    append(" · Messages: ")
    append(engineState.messageCount)
}

private fun statusLabel(state: String, hasQr: Boolean, linked: Boolean): String = when {
    hasQr -> "waiting for QR scan"
    state == "stopped" -> "stopped"
    state == "starting" -> "starting…"
    linked -> "linked"
    state == "loading" -> "loading WhatsApp Web…"
    state == "page-started" -> "loading WhatsApp Web…"
    state.startsWith("loaded") -> "WhatsApp Web loaded"
    else -> state
}

private const val QR_SIZE_PX = 768
private const val SEND_TIMEOUT_MS = 15_000L
