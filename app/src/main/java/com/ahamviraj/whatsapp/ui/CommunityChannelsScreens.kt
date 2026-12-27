package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
internal fun CommunityTabScreen(
    groups: List<ChatEntity>,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (ChatEntity) -> Unit,
    onDelete: (ChatEntity) -> Unit,
    onLongClick: (ChatEntity) -> Unit = {}
) {
    val sorted = remember(groups) {
        groups.sortedWith(
            compareByDescending<ChatEntity> { it.unreadCount > 0 }
                .thenByDescending { it.timestamp }
                .thenBy { it.name.lowercase() }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        TabHeader(
            title = "Community",
            subtitle = when (sorted.size) {
                0 -> "Groups and communities from your account"
                1 -> "1 group"
                else -> "${sorted.size} groups"
            },
            icon = Icons.Rounded.Groups
        )
        HorizontalDivider(color = Line)
        if (sorted.isEmpty()) {
            TabEmptyState(
                icon = Icons.Rounded.Groups,
                title = "No groups yet",
                message = "Groups and communities from your linked WhatsApp session will appear here."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "community-label") {
                    SectionLabel(
                        text = "Your groups",
                        trailing = sorted.size.toString(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
                    )
                }
                items(sorted, key = { it.id }) { group ->
                    CommunityCard(
                        group = group,
                        onClick = { onOpenChat(group.id) },
                        onOpenProfile = { onOpenProfile(group) },
                        onDelete = { onDelete(group) },
                        onLongClick = { onLongClick(group) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommunityCard(
    group: ChatEntity,
    onClick: () -> Unit,
    onOpenProfile: () -> Unit,
    onDelete: () -> Unit,
    onLongClick: () -> Unit
) {
    val name = group.name.ifBlank { group.id }
    val preview = remember(group.lastMessageText) {
        chatPreviewText(group.lastMessageText)
    }
    val description = group.about.ifBlank { preview }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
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
                size = 48.dp,
                isGroup = true,
                avatarUrl = group.avatarUrl
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (group.timestamp > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = relativeTime(group.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                    }
                }
                if (description.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (group.isCommunity) "Community" else "Group",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    UnreadBadge(count = group.unreadCount)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconTile(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "View details for $name",
                    onClick = onOpenProfile,
                    container = Mint,
                    tint = Green,
                    size = 32.dp,
                    corner = 11.dp,
                    iconSize = 15.dp
                )
                IconTile(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete $name",
                    onClick = onDelete,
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
internal fun ChannelsTabScreen(
    channels: List<ChatEntity>,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (ChatEntity) -> Unit,
    onDelete: (ChatEntity) -> Unit,
    onLongClick: (ChatEntity) -> Unit = {}
) {
    val sorted = remember(channels) {
        channels.sortedWith(
            compareByDescending<ChatEntity> { it.unreadCount > 0 }
                .thenByDescending { it.timestamp }
                .thenBy { it.name.lowercase() }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        TabHeader(
            title = "Channels",
            subtitle = when (sorted.size) {
                0 -> "Channels you follow"
                1 -> "1 channel"
                else -> "${sorted.size} channels"
            },
            icon = Icons.Rounded.Campaign
        )
        HorizontalDivider(color = Line)
        if (sorted.isEmpty()) {
            TabEmptyState(
                icon = Icons.Rounded.Campaign,
                title = "No channels yet",
                message = "Channels you follow on your linked WhatsApp session will appear here."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "channels-label") {
                    SectionLabel(
                        text = "Following",
                        trailing = sorted.size.toString(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
                    )
                }
                items(sorted, key = { it.id }) { channel ->
                    ChannelCard(
                        channel = channel,
                        onClick = { onOpenChat(channel.id) },
                        onOpenProfile = { onOpenProfile(channel) },
                        onDelete = { onDelete(channel) },
                        onLongClick = { onLongClick(channel) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCard(
    channel: ChatEntity,
    onClick: () -> Unit,
    onOpenProfile: () -> Unit,
    onDelete: () -> Unit,
    onLongClick: () -> Unit
) {
    val name = channel.name.ifBlank { channel.id }
    val preview = remember(channel.lastMessageText) {
        chatPreviewText(channel.lastMessageText)
    }
    val description = channel.about.ifBlank { preview }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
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
                    .size(52.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                BrandAvatar(
                    name = name,
                    size = 48.dp,
                    avatarUrl = channel.avatarUrl
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (channel.timestamp > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = relativeTime(channel.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = description.ifBlank { "Channel updates" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = Green.copy(alpha = 0.75f),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Channel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    UnreadBadge(count = channel.unreadCount)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconTile(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "View details for $name",
                    onClick = onOpenProfile,
                    container = Mint,
                    tint = Green,
                    size = 32.dp,
                    corner = 11.dp,
                    iconSize = 15.dp
                )
                IconTile(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete $name",
                    onClick = onDelete,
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
internal fun TabHeader(
    title: String,
    subtitle: String,
    icon: ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Green),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun TabEmptyState(
    icon: ImageVector,
    title: String,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Green,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Ink
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    if (count <= 0) return
    Box(
        modifier = Modifier
            .heightIn(min = 19.dp)
            .clip(CircleShape)
            .background(Coral)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 9) "9+" else count.toString(),
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
