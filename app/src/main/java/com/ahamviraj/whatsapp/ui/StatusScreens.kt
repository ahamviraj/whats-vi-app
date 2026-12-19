package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahamviraj.whatsapp.core.db.StatusEntity
import com.ahamviraj.whatsapp.ui.theme.Amber
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.Sky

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
                        androidx.compose.material3.Icon(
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

@Composable
internal fun StatusViewerDialog(
    status: StatusEntity,
    onDismiss: () -> Unit
) {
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
                        StatusItemContent(item = item, displayName = displayName)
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
            }
        }
    }
}

@Composable
private fun StatusItemContent(
    item: StatusItem,
    displayName: String
) {
    val bitmap = remember(item.preview) {
        if (item.preview.isBlank()) null else decodeBase64Bitmap(item.preview)
    }
    val typeLabel = when (item.type) {
        "chat", "text" -> ""
        "image", "video" -> mediaLabel(item.type)
        else -> mediaLabel(item.type)
    }
    val text = item.text.trim().ifBlank { item.caption.trim() }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (bitmap != null) {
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$displayName status ${typeLabel.ifBlank { "update" }}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                )
            }
            if (text.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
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
                    if (typeLabel.isNotBlank()) {
                        Text(
                            text = typeLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.55f),
                            letterSpacing = 1.2.sp
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = text.ifBlank { "Status update" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
