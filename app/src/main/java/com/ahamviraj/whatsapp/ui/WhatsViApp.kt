package com.ahamviraj.whatsapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity
import com.ahamviraj.whatsapp.core.db.StatusEntity
import com.ahamviraj.whatsapp.core.ipc.ChatActionResult
import com.ahamviraj.whatsapp.core.ipc.ChatDetail
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.core.ipc.LogoutResult
import com.ahamviraj.whatsapp.core.ipc.MediaResult
import com.ahamviraj.whatsapp.core.ipc.MessageActionResult
import com.ahamviraj.whatsapp.core.ipc.ProfileUpdateResult
import com.ahamviraj.whatsapp.core.ipc.SendResult
import com.ahamviraj.whatsapp.core.ipc.StartChatResult
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.WaviTheme
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

@Composable
fun WhatsViApp(
    engineState: EngineUiState,
    chatRepository: ChatRepository,
    sendResults: SharedFlow<SendResult>,
    mediaResults: SharedFlow<MediaResult>,
    messageActionResults: SharedFlow<MessageActionResult>,
    profileUpdateResults: SharedFlow<ProfileUpdateResult>,
    logoutResults: SharedFlow<LogoutResult>,
    chatDetails: SharedFlow<ChatDetail>,
    chatActionResults: SharedFlow<ChatActionResult>,
    startChatResults: SharedFlow<StartChatResult>,
    onRequestChatDetail: (String) -> Boolean,
    onChatAction: (String, String, String, String, String) -> Boolean,
    onStartChat: (String, String) -> Boolean,
    onCreateGroup: (String, String) -> Boolean,
    onPickGroupPhoto: (String) -> Unit,
    onRequestChatLists: () -> Unit,
    theme: WaviTheme,
    notificationsAllowed: Boolean,
    online: Boolean,
    openChatId: String?,
    onOpenChatConsumed: () -> Unit,
    onActiveChatChanged: (String?) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSetNotificationPrefs: (Boolean, Boolean) -> Unit,
    onRequestProfile: () -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onUpdateProfileAbout: (String, String) -> Unit,
    onPickProfilePhoto: () -> Unit,
    onDeleteProfilePhoto: () -> Unit,
    onSelectTheme: (WaviTheme) -> Unit,
    onLogout: () -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenRawWeb: () -> Unit,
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
    var selectedChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var profileChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var chatDetail by remember { mutableStateOf<ChatDetail?>(null) }
    var chatDetailLoading by remember { mutableStateOf(false) }
    var chatDetailError by remember { mutableStateOf("") }
    var chatDetailRequestNonce by remember { mutableStateOf(0) }
    var profileActionInProgress by remember { mutableStateOf<String?>(null) }
    var profileActionChatId by remember { mutableStateOf<String?>(null) }
    var profileActionError by remember { mutableStateOf("") }
    var pendingDeleteChatId by remember { mutableStateOf<String?>(null) }
    var deleteActionInProgress by remember { mutableStateOf(false) }
    var deleteActionError by remember { mutableStateOf("") }
    var contextChatId by remember { mutableStateOf<String?>(null) }
    var dialerBusy by remember { mutableStateOf(false) }
    var dialerStatus by remember { mutableStateOf("") }
    var dialerError by remember { mutableStateOf("") }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var tabName by rememberSaveable { mutableStateOf(MainTab.CHATS.name) }
    val mainTab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.CHATS
    val selectTab: (MainTab) -> Unit = { tab ->
        searchQuery = ""
        searchOpen = false
        contextChatId = null
        tabName = tab.name
    }
    val chats by chatRepository.observeChats().collectAsState(initial = emptyList())
    val chatLists by chatRepository.observeChatLists().collectAsState(initial = emptyList())
    val statuses by chatRepository.observeStatuses().collectAsState(initial = emptyList())
    val calls by chatRepository.observeCalls().collectAsState(initial = emptyList())
    val selectedChat = chats.firstOrNull { it.id == selectedChatId }
    val profileChat = chats.firstOrNull { it.id == profileChatId }
    val unreadTotal = remember(chats) {
        chats.sumOf { if (it.isChannel || it.isGroup) 0 else it.unreadCount }
    }
    val communityUnread = remember(chats) {
        chats.sumOf { if (it.isGroup) it.unreadCount else 0 }
    }
    val channelUnread = remember(chats) {
        chats.sumOf { if (it.isChannel) it.unreadCount else 0 }
    }
    val qrText = engineState.qr
    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, qrText) {
        value = if (qrText.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) { QrCode.generate(qrText, QR_SIZE_PX) }
        }
    }
    var startupVisible by rememberSaveable { mutableStateOf(true) }
    var startupElapsedMs by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        if (startupVisible) {
            onStartEngine()
            delay(STARTUP_SYNC_DELAY_MS)
            if (startupVisible) onSyncNow()
        }
    }
    LaunchedEffect(startupVisible) {
        if (!startupVisible) return@LaunchedEffect
        while (startupVisible && startupElapsedMs < STARTUP_SYNC_TIMEOUT_MS) {
            delay(1000L)
            startupElapsedMs += 1000L
        }
        if (startupVisible) startupVisible = false
    }
    LaunchedEffect(engineState.storeReady, engineState.qr, startupVisible) {
        if (!startupVisible) return@LaunchedEffect
        if (engineState.qr != null) {
            startupVisible = false
            return@LaunchedEffect
        }
        if (engineState.storeReady) {
            delay(1_200L)
            startupVisible = false
        }
    }
    LaunchedEffect(online, startupVisible) {
        if (!startupVisible || online) return@LaunchedEffect
        delay(STARTUP_OFFLINE_DISMISS_MS)
        if (!online) startupVisible = false
    }

    ConfigureStatusBars(useDarkIcons = !theme.palette.dark)
    BackHandler(
        enabled = profileChatId != null ||
            showDiagnostics ||
            selectedChatId != null ||
            searchOpen ||
            mainTab != MainTab.CHATS
    ) {
        when {
            profileChatId != null -> profileChatId = null
            showDiagnostics -> showDiagnostics = false
            selectedChatId != null -> selectedChatId = null
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            else -> selectTab(MainTab.CHATS)
        }
    }
    BackHandler(enabled = startupVisible) {
        startupVisible = false
    }

    LaunchedEffect(openChatId) {
        val id = openChatId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        selectedChatId = id
        showDiagnostics = false
        selectTab(MainTab.CHATS)
        onOpenChatConsumed()
    }
    LaunchedEffect(mainTab, engineState.storeReady) {
        if (mainTab == MainTab.CHATS && engineState.storeReady) {
            onRequestChatLists()
        }
    }
    LaunchedEffect(selectedChatId) {
        onActiveChatChanged(selectedChatId)
    }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        logoutResults.collect { result ->
            if (result.ok) {
                showDiagnostics = false
                selectedChatId = null
                profileChatId = null
                contextChatId = null
                dialerBusy = false
                dialerStatus = ""
                dialerError = ""
                searchOpen = false
                searchQuery = ""
                tabName = MainTab.CHATS.name
                Toast.makeText(context, "Logged out", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    result.error.ifBlank { "Logout failed" },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val currentProfileId by rememberUpdatedState(profileChatId)
    LaunchedEffect(profileChatId, chatDetailRequestNonce) {
        val id = profileChatId
        if (id == null) {
            chatDetail = null
            chatDetailLoading = false
            chatDetailError = ""
            profileActionInProgress = null
            profileActionChatId = null
            profileActionError = ""
            return@LaunchedEffect
        }
        if (chatDetail?.chatId != id) {
            chatDetail = null
        }
        chatDetailLoading = true
        chatDetailError = ""
        profileActionInProgress = null
        profileActionChatId = null
        profileActionError = ""
        val accepted = onRequestChatDetail(id)
        if (!accepted) {
            chatDetailLoading = false
            chatDetailError = "Engine unavailable"
            return@LaunchedEffect
        }
        delay(DETAIL_REQUEST_TIMEOUT_MS)
        if (profileChatId == id && chatDetailLoading) {
            chatDetailLoading = false
            if (chatDetailError.isBlank()) {
                chatDetailError = "Could not load latest details"
            }
        }
    }
    LaunchedEffect(chatDetails) {
        chatDetails.collect { detail ->
            if (detail.chatId == currentProfileId) {
                if (detail.ok) {
                    chatDetail = detail
                    chatDetailLoading = false
                    chatDetailError = ""
                } else {
                    chatDetailLoading = false
                    chatDetailError = detail.error.ifBlank { "Could not load details" }
                }
            }
        }
    }
    LaunchedEffect(chatActionResults) {
        chatActionResults.collect { result ->
            val fromProfile = result.chatId == profileActionChatId ||
                result.chatId == currentProfileId
            val fromDeleteDialog = result.chatId == pendingDeleteChatId
            val isCreateGroup = result.action == EngineIpc.CHAT_ACTION_CREATE_GROUP
            if (result.ok) {
                Toast.makeText(
                    context,
                    actionSuccessMessage(result.action),
                    Toast.LENGTH_SHORT
                ).show()
                when {
                    isCreateGroup -> {
                        dialerBusy = false
                        dialerStatus = ""
                        dialerError = ""
                        if (result.resultChatId.isNotBlank()) {
                            tabName = MainTab.CHATS.name
                            selectedChatId = result.resultChatId
                        }
                    }
                    isDeleteAction(result.action) -> {
                        if (profileChatId == result.chatId) profileChatId = null
                        if (profileActionChatId == result.chatId) {
                            profileActionInProgress = null
                            profileActionChatId = null
                            profileActionError = ""
                        }
                        if (selectedChatId == result.chatId) selectedChatId = null
                        if (pendingDeleteChatId == result.chatId) {
                            pendingDeleteChatId = null
                            deleteActionInProgress = false
                            deleteActionError = ""
                        }
                    }
                    else -> {
                        if (fromProfile) {
                            profileActionInProgress = null
                            profileActionChatId = null
                            profileActionError = ""
                            chatDetailRequestNonce++
                        }
                        if (fromDeleteDialog) {
                            deleteActionInProgress = false
                            deleteActionError = ""
                            pendingDeleteChatId = null
                        }
                    }
                }
            } else {
                val message = result.error.ifBlank { "Action failed" }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                if (isCreateGroup) {
                    dialerBusy = false
                    dialerStatus = ""
                    dialerError = message
                }
                if (fromProfile) {
                    profileActionInProgress = null
                    profileActionChatId = null
                    profileActionError = message
                }
                if (fromDeleteDialog) {
                    deleteActionInProgress = false
                    deleteActionError = message
                }
            }
        }
    }
    LaunchedEffect(startChatResults) {
        startChatResults.collect { result ->
            dialerBusy = false
            if (result.ok && result.chatId.isNotBlank()) {
                dialerStatus = ""
                dialerError = ""
                tabName = MainTab.CHATS.name
                if (result.mode == EngineIpc.START_MODE_CALL) {
                    Toast.makeText(context, "Starting call…", Toast.LENGTH_SHORT).show()
                    onStartCall(result.chatId)
                } else {
                    selectedChatId = result.chatId
                }
            } else {
                val message = result.error.ifBlank { "Could not start chat" }
                dialerStatus = ""
                dialerError = message
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val showBottomBar = !showDiagnostics &&
        qrText == null &&
        selectedChat == null &&
        selectedChatId == null &&
        !searchOpen &&
        (chats.isNotEmpty() || statuses.isNotEmpty() ||
            (engineState.storeReady && qrText == null))
    val tabSwipeModifier = if (showBottomBar) {
        Modifier.tabSwipe(
            onSwipeLeft = {
                val index = MainTab.entries.indexOf(mainTab)
                MainTab.entries.getOrNull(index + 1)?.let(selectTab)
            },
            onSwipeRight = {
                val index = MainTab.entries.indexOf(mainTab)
                MainTab.entries.getOrNull(index - 1)?.let(selectTab)
            }
        )
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Paper,
            bottomBar = {
                if (showBottomBar) {
                    AppBottomBar(
                        activeTab = mainTab,
                        unreadCount = unreadTotal,
                        communityUnread = communityUnread,
                        channelUnread = channelUnread,
                        onSelectTab = selectTab
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .then(tabSwipeModifier)
            ) {
            when {
                showDiagnostics -> DiagnosticsScreen(
                    engineState = engineState,
                    notificationsAllowed = notificationsAllowed,
                    profileUpdateResults = profileUpdateResults,
                    logoutResults = logoutResults,
                    onBack = { showDiagnostics = false },
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onSetNotificationPrefs = onSetNotificationPrefs,
                    onRequestProfile = onRequestProfile,
                    onUpdateProfileName = onUpdateProfileName,
                    onUpdateProfileAbout = onUpdateProfileAbout,
                    onPickProfilePhoto = onPickProfilePhoto,
                    onDeleteProfilePhoto = onDeleteProfilePhoto,
                    onSelectTheme = onSelectTheme,
                    onLogout = onLogout,
                    onStartEngine = onStartEngine,
                    onStopEngine = onStopEngine,
                    onSyncNow = onSyncNow,
                    onOpenRawWeb = onOpenRawWeb
                )
                qrText != null -> LinkDeviceScreen(
                    qrBitmap = qrBitmap,
                    engineState = engineState,
                    onStopEngine = onStopEngine
                )
                selectedChat != null -> ConversationScreen(
                    chat = selectedChat,
                    repository = chatRepository,
                    sendResults = sendResults,
                    mediaResults = mediaResults,
                    messageActionResults = messageActionResults,
                    callAvailable = engineState.call.available,
                    onBack = { selectedChatId = null },
                    onOpenProfile = { profileChatId = selectedChat.id },
                    onSyncChat = onSyncChat,
                    onSendText = onSendText,
                    onForwardMessage = onForwardMessage,
                    onReactMessage = onReactMessage,
                    onDeleteMessage = onDeleteMessage,
                    onSendMedia = onSendMedia,
                    onDownloadMedia = onDownloadMedia,
                    onStartCall = onStartCall
                )
                selectedChatId != null -> OpeningChatScreen(
                    chatId = selectedChatId.orEmpty(),
                    onSyncChat = onSyncChat
                )
                else -> when (mainTab) {
                    MainTab.CALLS -> CallsTabScreen(
                        calls = calls,
                        chats = chats,
                        callAvailable = engineState.call.available,
                        onOpenChat = { selectedChatId = it },
                        onStartCall = onStartCall
                    )
                    MainTab.COMMUNITY -> CommunityTabScreen(
                        groups = chats.filter { it.isGroup },
                        onOpenChat = { selectedChatId = it },
                        onOpenProfile = { profileChatId = it.id },
                        onDelete = {
                            pendingDeleteChatId = it.id
                            deleteActionInProgress = false
                            deleteActionError = ""
                        },
                        onLongClick = { contextChatId = it.id }
                    )
                    MainTab.CHANNELS -> ChannelsTabScreen(
                        channels = chats.filter { it.isChannel },
                        onOpenChat = { selectedChatId = it },
                        onOpenProfile = { profileChatId = it.id },
                        onDelete = {
                            pendingDeleteChatId = it.id
                            deleteActionInProgress = false
                            deleteActionError = ""
                        },
                        onLongClick = { contextChatId = it.id }
                    )
                    MainTab.DIALER -> DialerScreen(
                        contacts = chats,
                        busy = dialerBusy,
                        statusMessage = dialerStatus,
                        errorMessage = dialerError,
                        onStartChat = { phone, mode ->
                            if (onStartChat(phone, mode)) {
                                dialerBusy = true
                                dialerError = ""
                                dialerStatus = if (mode == EngineIpc.START_MODE_CALL) {
                                    "Looking up $phone…"
                                } else {
                                    "Opening chat with $phone…"
                                }
                                true
                            } else {
                                dialerError = "Engine unavailable"
                                false
                            }
                        },
                        onCreateGroup = { subject, memberIds ->
                            if (onCreateGroup(subject, memberIds)) {
                                dialerBusy = true
                                dialerError = ""
                                dialerStatus = "Creating group…"
                                true
                            } else {
                                dialerError = "Engine unavailable"
                                false
                            }
                        }
                    )
                    MainTab.CHATS -> {
                        if (searchOpen) {
                            SearchScreen(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                chats = chats,
                                repository = chatRepository,
                                onBack = {
                                    searchOpen = false
                                    searchQuery = ""
                                },
                                onOpenChat = { id ->
                                    selectedChatId = id
                                    searchOpen = false
                                    searchQuery = ""
                                },
                                onChatLongClick = { contextChatId = it.id }
                            )
                        } else if (chats.any { !it.isChannel && !it.isGroup }) {
                            ChatListScreen(
                                chats = chats,
                                chatLists = chatLists,
                                statuses = statuses,
                                engineState = engineState,
                                mediaResults = mediaResults,
                                sendResults = sendResults,
                                messageActionResults = messageActionResults,
                                notificationsAllowed = notificationsAllowed,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onOpenSearch = { searchOpen = true },
                                onOpenChat = { selectedChatId = it },
                                onOpenProfile = { profileChatId = it.id },
                                onDeleteChat = {
                                    pendingDeleteChatId = it.id
                                    deleteActionInProgress = false
                                    deleteActionError = ""
                                },
                                onLongClick = { contextChatId = it.id },
                                onOpenDiagnostics = { showDiagnostics = true },
                                onDownloadMedia = onDownloadMedia,
                                onSendText = onSendText,
                                onReactMessage = onReactMessage
                            )
                        } else if (engineState.storeReady) {
                            LinkedEmptyScreen(engineState)
                        } else {
                            WelcomeScreen(
                                engineState = engineState,
                                onStartEngine = onStartEngine,
                                onStopEngine = onStopEngine,
                                onSyncNow = onSyncNow
                            )
                        }
                    }
                }
            }
            }
        }
        if (startupVisible) {
            StartupSyncOverlay(
                online = online,
                storeReady = engineState.storeReady,
                elapsedMs = startupElapsedMs,
                onSkip = { startupVisible = false }
            )
        }
        if (profileChat != null) {
            ContactProfileDialog(
                chat = profileChat,
                detail = chatDetail?.takeIf { it.chatId == profileChat.id },
                loading = chatDetailLoading,
                error = chatDetailError,
                actionInProgress = profileActionInProgress,
                actionError = profileActionError,
                onRetry = { chatDetailRequestNonce++ },
                onDismiss = { profileChatId = null },
                onOpenChat = {
                    profileChatId = null
                    selectedChatId = profileChat.id
                    searchOpen = false
                    searchQuery = ""
                },
                onAction = { action ->
                    if (onChatAction(profileChat.id, action, "", "", "")) {
                        profileActionInProgress = action
                        profileActionChatId = profileChat.id
                        profileActionError = ""
                    } else {
                        profileActionError = "Engine unavailable"
                    }
                },
                onGroupAction = { action, memberIds, subject, description ->
                    if (onChatAction(profileChat.id, action, memberIds, subject, description)) {
                        profileActionInProgress = action
                        profileActionChatId = profileChat.id
                        profileActionError = ""
                    } else {
                        profileActionError = "Engine unavailable"
                    }
                },
                onPickGroupPhoto = {
                    onPickGroupPhoto(profileChat.id)
                }
            )
        }
        val pendingDelete = pendingDeleteChatId?.let { id ->
            chats.firstOrNull { it.id == id }
        }
        if (pendingDelete != null && profileChat == null) {
            AlertDialog(
                onDismissRequest = {
                    if (!deleteActionInProgress) pendingDeleteChatId = null
                },
                containerColor = Paper,
                titleContentColor = Ink,
                textContentColor = Muted,
                title = {
                    Text(
                        text = deleteConfirmationTitle(pendingDelete),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = deleteConfirmationMessage(pendingDelete),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (deleteActionError.isNotBlank()) {
                            Text(
                                text = deleteActionError,
                                style = MaterialTheme.typography.bodySmall,
                                color = Coral
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !deleteActionInProgress,
                        onClick = {
                            val action = chatActionFor(pendingDelete)
                            if (onChatAction(pendingDelete.id, action, "", "", "")) {
                                deleteActionInProgress = true
                                deleteActionError = ""
                            } else {
                                deleteActionError = "Engine unavailable"
                            }
                        }
                    ) {
                        Text(
                            text = if (deleteActionInProgress) "Deleting..." else "Delete",
                            color = Coral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !deleteActionInProgress,
                        onClick = { pendingDeleteChatId = null }
                    ) {
                        Text(text = "Cancel", color = Muted)
                    }
                }
            )
        }
        val contextChat = contextChatId?.let { id -> chats.firstOrNull { it.id == id } }
        if (contextChat != null && profileChat == null) {
            ChatContextMenu(
                chat = contextChat,
                onDismiss = { contextChatId = null },
                onOpenChat = {
                    contextChatId = null
                    selectedChatId = contextChat.id
                    searchOpen = false
                    searchQuery = ""
                },
                onOpenInfo = {
                    contextChatId = null
                    profileChatId = contextChat.id
                },
                onDelete = {
                    contextChatId = null
                    pendingDeleteChatId = contextChat.id
                    deleteActionInProgress = false
                    deleteActionError = ""
                },
                onCall = {
                    contextChatId = null
                    onStartCall(contextChat.id)
                }
            )
        }
    }
}

private const val DETAIL_REQUEST_TIMEOUT_MS = 12_000L

@Composable
private fun AppBottomBar(
    activeTab: MainTab,
    unreadCount: Int,
    communityUnread: Int,
    channelUnread: Int,
    onSelectTab: (MainTab) -> Unit
) {
    Surface(
        color = Paper.copy(alpha = 0.97f),
        shadowElevation = 18.dp
    ) {
        Column {
            HorizontalDivider(color = Line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomBarItem(
                    icon = Icons.Rounded.ChatBubble,
                    label = "Chats",
                    active = activeTab == MainTab.CHATS,
                    badge = unreadCount,
                    onClick = { onSelectTab(MainTab.CHATS) },
                    modifier = Modifier.weight(1f)
                )
                BottomBarItem(
                    icon = Icons.Rounded.Call,
                    label = "Calls",
                    active = activeTab == MainTab.CALLS,
                    onClick = { onSelectTab(MainTab.CALLS) },
                    modifier = Modifier.weight(1f)
                )
                BottomBarItem(
                    icon = Icons.Rounded.Groups,
                    label = "Community",
                    active = activeTab == MainTab.COMMUNITY,
                    badge = communityUnread,
                    onClick = { onSelectTab(MainTab.COMMUNITY) },
                    modifier = Modifier.weight(1f)
                )
                BottomBarItem(
                    icon = Icons.Rounded.Campaign,
                    label = "Channels",
                    active = activeTab == MainTab.CHANNELS,
                    badge = channelUnread,
                    onClick = { onSelectTab(MainTab.CHANNELS) },
                    modifier = Modifier.weight(1f)
                )
                BottomBarItem(
                    icon = Icons.Rounded.Dialpad,
                    label = "Dialer",
                    active = activeTab == MainTab.DIALER,
                    onClick = { onSelectTab(MainTab.DIALER) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private enum class MainTab {
    CHATS,
    CALLS,
    COMMUNITY,
    CHANNELS,
    DIALER
}

@Composable
private fun BottomBarItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Mint else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Green else Muted,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Coral)
                        .border(2.dp, Paper, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badge > 9) "9+" else badge.toString(),
                        color = Color.White,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Green else Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChatListScreen(
    chats: List<ChatEntity>,
    chatLists: List<ChatListEntity>,
    statuses: List<StatusEntity>,
    engineState: EngineUiState,
    mediaResults: SharedFlow<MediaResult>,
    sendResults: SharedFlow<SendResult>,
    messageActionResults: SharedFlow<MessageActionResult>,
    notificationsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (ChatEntity) -> Unit,
    onDeleteChat: (ChatEntity) -> Unit,
    onLongClick: (ChatEntity) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onDownloadMedia: (String, String) -> String?,
    onSendText: (String, String, String?) -> String?,
    onReactMessage: (String, String, String) -> Boolean
) {
    val filters = remember(chatLists, chats) { buildChatListFilters(chatLists, chats) }
    var filterKey by rememberSaveable { mutableStateOf(FILTER_ALL) }
    val activeFilter = filters.firstOrNull { it.key == filterKey } ?: filters.first()
    val filter = activeFilter.label
    var viewerStatusId by rememberSaveable { mutableStateOf<String?>(null) }
    val viewingStatus = statuses.firstOrNull { it.id == viewerStatusId }
    val visibleChats = remember(chats, chatLists, activeFilter.key) {
        filterChatsForFilter(chats, chatLists, activeFilter.key)
    }
    val unreadCount = remember(visibleChats) { visibleChats.sumOf { it.unreadCount } }
    val pinned = visibleChats.filter { it.pinned }
    val recent = visibleChats.filterNot { it.pinned }
    val allChatCount = remember(chats) { chats.count { !it.isChannel && !it.isGroup } }
    val connectionActive = engineState.storeReady && engineState.state != "stopped"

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
                    text = "Whats Vi",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusDot(active = connectionActive)
                    Text(
                        text = when {
                            connectionActive -> "Connected · ${chats.size} chats"
                            engineState.state == "stopped" -> "Offline · cached chats"
                            else -> statusLabel(
                                state = engineState.state,
                                hasQr = false,
                                linked = engineState.storeReady
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconTile(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                onClick = onOpenDiagnostics,
                container = Card.copy(alpha = 0.72f),
                tint = Green
            )
        }

        if (!notificationsAllowed) {
            NotificationBanner(onOpenNotificationSettings)
            Spacer(Modifier.height(8.dp))
        }

        Surface(
            onClick = onOpenSearch,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(16.dp),
            color = Card,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Search messages, people…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (statuses.isNotEmpty()) {
            StatusSection(
                statuses = statuses,
                onOpenStatus = { viewerStatusId = it.id }
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            filters.forEach { item ->
                val count = when (item.key) {
                    FILTER_ALL -> allChatCount
                    else -> item.count
                }
                BrandChip(
                    label = item.label,
                    selected = item.key == activeFilter.key,
                    onClick = { filterKey = item.key },
                    trailing = count.takeIf { it > 0 }?.let(::formatCount)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp)
        ) {
            if (pinned.isNotEmpty()) {
                item {
                    SectionLabel(
                        text = "Pinned",
                        trailing = pinned.size.toString(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                items(pinned, key = { "pinned-${it.id}" }) { chat ->
                    ChatRowCard(
                        chat = chat,
                        pinned = true,
                        onClick = { onOpenChat(chat.id) },
                        onLongClick = { onLongClick(chat) },
                        onAvatarClick = { onOpenProfile(chat) },
                        onDeleteClick = { onDeleteChat(chat) }
                    )
                }
            }
            if (recent.isNotEmpty()) {
                item {
                    SectionLabel(
                        text = if (activeFilter.key == FILTER_ALL) "Recent" else filter,
                        trailing = if (unreadCount > 0) "$unreadCount unread" else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                items(recent, key = { it.id }) { chat ->
                    ChatRowCard(
                        chat = chat,
                        pinned = false,
                        onClick = { onOpenChat(chat.id) },
                        onLongClick = { onLongClick(chat) },
                        onAvatarClick = { onOpenProfile(chat) },
                        onDeleteClick = { onDeleteChat(chat) }
                    )
                }
            }
            if (visibleChats.isEmpty()) {
                item {
                    EmptyChatFilter(
                        key = activeFilter.key,
                        label = filter
                    )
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatRowCard(
    chat: ChatEntity,
    pinned: Boolean,
    onClick: () -> Unit,
    onAvatarClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val previewBody = chatPreviewText(chat.lastMessageText)
    val preview = when {
        previewBody.isNotBlank() -> chatPreviewWithSender(previewBody, chat.lastMessageFromMe)
        chat.unreadCount > 0 -> "New messages"
        else -> "No messages yet"
    }
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onLongClick?.invoke() }
            ),
        shape = shape,
        color = if (pinned) Card.copy(alpha = 0.76f) else Color.Transparent,
        border = if (pinned) BorderStroke(1.dp, Color.White.copy(alpha = 0.82f)) else null,
        shadowElevation = if (pinned) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandAvatar(
                name = chat.name.ifBlank { chat.id },
                size = 46.dp,
                isGroup = chat.isGroup,
                avatarUrl = chat.avatarUrl,
                modifier = if (onAvatarClick != null) {
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onAvatarClick)
                } else {
                    Modifier
                }
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chat.name.ifBlank { chat.id },
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = relativeTime(chat.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (chat.lastMessageFromMe) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = Green,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (pinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = Green.copy(alpha = 0.65f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    if (chat.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 19.dp)
                                .clip(CircleShape)
                                .background(Coral)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatCount(chat.unreadCount),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            if (onDeleteClick != null) {
                IconTile(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete chat with ${chat.name.ifBlank { chat.id }}",
                    onClick = onDeleteClick,
                    container = Color(0xFFFFE3DF),
                    tint = Coral,
                    size = 32.dp,
                    corner = 11.dp,
                    iconSize = 15.dp
                )
            }
        }
    }
}

@Composable
private fun EmptyChatFilter(key: String, label: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChatBubble,
                contentDescription = null,
                tint = Green,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = chatListFilterEmptyMessage(key, label),
            style = MaterialTheme.typography.titleMedium,
            color = Ink
        )
        Text(
            text = "New conversations will appear here after the next sync.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NotificationBanner(onOpenNotificationSettings: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFFFE3DF),
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Coral.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = Coral,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notifications are off",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink
                )
                Text(
                    text = "Enable them to get new message alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            TextButton(onClick = onOpenNotificationSettings) {
                Text("Enable", color = Green)
            }
        }
    }
}
