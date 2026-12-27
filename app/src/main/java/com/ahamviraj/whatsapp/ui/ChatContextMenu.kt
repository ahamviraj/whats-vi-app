package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

/**
 * Long-press context menu shared by chat, contact, group, community, and
 * channel rows/cards.
 */
@Composable
internal fun ChatContextMenu(
    chat: ChatEntity,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenInfo: () -> Unit,
    onDelete: () -> Unit,
    onCall: (() -> Unit)? = null
) {
    val name = chat.name.ifBlank { chat.id }
    val kindLabel = when {
        chat.isCommunity -> "Community"
        chat.isChannel -> "Channel"
        chat.isGroup -> "Group"
        else -> "Chat"
    }
    val infoLabel = when {
        chat.isCommunity -> "Community info & groups"
        chat.isChannel -> "Channel info"
        chat.isGroup -> "Group info & members"
        else -> "Contact info"
    }
    val deleteLabel = when {
        chat.isCommunity -> "Delete community"
        chat.isChannel -> "Delete channel chat"
        chat.isGroup -> "Delete group"
        else -> "Delete chat"
    }
    val canCall = onCall != null && !chat.isGroup && !chat.isChannel &&
        !chat.isCommunity && (chat.phoneNumber.isNotBlank() || chat.id.endsWith("@c.us"))

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Paper,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandAvatar(
                        name = name,
                        size = 44.dp,
                        isGroup = chat.isGroup || chat.isCommunity,
                        avatarUrl = chat.avatarUrl
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (chat.isGroup && chat.isCommunity) {
                                "Community group"
                            } else {
                                kindLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Line.copy(alpha = 0.7f))
                Spacer(Modifier.height(4.dp))
                ContextMenuRow(
                    icon = Icons.Rounded.ChatBubble,
                    label = if (chat.isChannel) "Open channel" else "Open chat",
                    tint = Green,
                    onClick = {
                        onDismiss()
                        onOpenChat()
                    }
                )
                ContextMenuRow(
                    icon = Icons.Rounded.Info,
                    label = infoLabel,
                    tint = Green,
                    onClick = {
                        onDismiss()
                        onOpenInfo()
                    }
                )
                if (canCall && onCall != null) {
                    ContextMenuRow(
                        icon = Icons.Rounded.Call,
                        label = "Call",
                        tint = Green,
                        onClick = {
                            onDismiss()
                            onCall()
                        }
                    )
                }
                ContextMenuRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = deleteLabel,
                    tint = Coral,
                    container = Color(0xFFFFE3DF),
                    onClick = {
                        onDismiss()
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    container: Color = Mint
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (tint == Coral) Coral else Ink,
            fontWeight = FontWeight.Medium
        )
    }
}
