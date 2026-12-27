package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.SearchResult
import com.ahamviraj.whatsapp.core.db.SearchResultKind
import com.ahamviraj.whatsapp.data.ChatRepository
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.PaperDeep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    chats: List<ChatEntity>,
    repository: ChatRepository,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onChatLongClick: (ChatEntity) -> Unit = {}
) {
    var results by remember { mutableStateOf(emptyList<SearchResult>()) }
    var loading by remember { mutableStateOf(false) }
    var kindFilter by rememberSaveable { mutableStateOf("All") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            results = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(250)
        results = try {
            repository.search(trimmed)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            emptyList()
        }
        loading = false
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val filteredResults = remember(results, kindFilter) {
        when (kindFilter) {
            "Chats" -> results.filter { it.kind == SearchResultKind.CHAT }
            "Messages" -> results.filter { it.kind == SearchResultKind.MESSAGE }
            else -> results
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconTile(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                tint = Ink
            )
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            AnimatedVisibility(
                visible = query.isNotBlank(),
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f)
            ) {
                StatusPill(
                    active = true,
                    label = "${filteredResults.size} FOUND"
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(18.dp),
            color = Card,
            border = BorderStroke(1.dp, Line),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Green,
                    modifier = Modifier.size(18.dp)
                )
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = Ink,
                        fontWeight = FontWeight.SemiBold
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(Green),
                    decorationBox = { inner ->
                        if (query.isBlank()) {
                            Text(
                                text = "Search messages, people…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Muted
                            )
                        }
                        inner()
                    }
                )
                AnimatedVisibility(
                    visible = query.isNotBlank(),
                    enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                ) {
                    IconTile(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        onClick = { onQueryChange("") },
                        modifier = Modifier.pressScale(pressedScale = 0.88f),
                        size = 28.dp,
                        corner = 10.dp,
                        container = PaperDeep,
                        tint = Muted,
                        iconSize = 13.dp
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("All", "Chats", "Messages").forEach { filter ->
                BrandChip(
                    label = filter,
                    selected = kindFilter == filter,
                    onClick = { kindFilter = filter },
                    modifier = Modifier.pressScale(pressedScale = 0.94f)
                )
            }
        }

        val contentState = when {
            query.isBlank() -> SearchContentState.Suggestions
            loading && filteredResults.isEmpty() -> SearchContentState.Loading
            filteredResults.isEmpty() -> SearchContentState.Empty
            else -> SearchContentState.Results
        }
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 }) togetherWith
                    (fadeOut(tween(130)) + slideOutVertically(tween(160)) { -it / 28 }) using
                    SizeTransform(clip = false)
            },
            label = "searchContent"
        ) { state ->
            when (state) {
                SearchContentState.Suggestions -> SearchSuggestions(
                    chats = chats,
                    onOpenChat = onOpenChat,
                    onChatLongClick = onChatLongClick
                )
                SearchContentState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Green,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Searching your cache…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                }
                SearchContentState.Empty -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 42.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No matches for \"${query.trim()}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Try a contact name, a group, or a word from a message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center
                    )
                }
                SearchContentState.Results -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredResults,
                        key = {
                            if (it.kind == SearchResultKind.CHAT) {
                                "chat-${it.chatId}"
                            } else {
                                "message-${it.messageId ?: it.chatId}-${it.timestamp}"
                            }
                        }
                    ) { result ->
                        SearchResultCard(
                            result = result,
                            query = query.trim(),
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                fadeOutSpec = tween(150)
                            ),
                            onClick = { onOpenChat(result.chatId) },
                            onLongClick = if (result.kind == SearchResultKind.CHAT) {
                                {
                                    chats.firstOrNull { it.id == result.chatId }
                                        ?.let(onChatLongClick)
                                }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Search runs on your local cache. Nothing leaves this device.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
    }
}

private enum class SearchContentState {
    Suggestions,
    Loading,
    Empty,
    Results
}

@Composable
private fun SearchSuggestions(
    chats: List<ChatEntity>,
    onOpenChat: (String) -> Unit,
    onChatLongClick: (ChatEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)
    ) {
        item {
            SectionLabel(
                text = "Recent chats",
                trailing = if (chats.isNotEmpty()) chats.size.toString() else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
        if (chats.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterAppear(slideYFrom = 8.dp, durationMillis = 220)
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Nothing cached yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink
                    )
                    Text(
                        text = "Link a device and sync to search your chats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(chats.take(6), key = { it.id }) { chat ->
                Box(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(220),
                            placementSpec = spring(
                                dampingRatio = 0.82f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            fadeOutSpec = tween(150)
                        )
                        .pressScale(pressedScale = 0.98f)
                ) {
                    ChatRowCard(
                        chat = chat,
                        pinned = false,
                        onClick = { onOpenChat(chat.id) },
                        onLongClick = { onChatLongClick(chat) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultCard(
    result: SearchResult,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val title = result.chatName.ifBlank { result.chatId }
    val snippet = when {
        result.kind == SearchResultKind.CHAT -> {
            chatPreviewText(result.body).ifBlank { "Open chat" }
        }
        result.body.isNotBlank() -> searchSnippet(chatPreviewText(result.body), query)
        else -> typeLabel(result.type)
    }
    val preview = chatPreviewWithSender(snippet, result.fromMe)
    val shape = RoundedCornerShape(22.dp)
    val clickModifier = if (onLongClick != null) {
        Modifier
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = {})
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f)
            .enterAppear(slideYFrom = 10.dp, durationMillis = 240)
            .then(clickModifier),
        shape = shape,
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                BrandAvatar(
                    name = title,
                    size = 40.dp,
                    isGroup = result.isGroup
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (result.kind == SearchResultKind.CHAT) {
                            if (result.isGroup) "Group chat" else "Chat"
                        } else {
                            if (result.isGroup) "Group message" else "Message"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.kind == SearchResultKind.CHAT) Green else Muted
                    )
                }
                Text(
                    text = relativeTime(result.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Muted.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
            if (result.kind == SearchResultKind.MESSAGE || snippet.isNotBlank()) {
                Spacer(Modifier.height(9.dp))
                Text(
                    text = highlightedText(preview, query),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
