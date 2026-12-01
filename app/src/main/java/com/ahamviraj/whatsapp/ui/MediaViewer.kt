package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.ui.theme.Night
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun MediaViewerDialog(
    path: String,
    chatName: String,
    message: MessageEntity?,
    onDismiss: () -> Unit
) {
    var loaded by remember(path) { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.Default) { decodeFileBitmap(path) }
        loaded = true
    }
    val image = bitmap
    val fileSize = remember(path) { File(path).length() }
    val timeLabel = if (message != null) messageTime(message.timestamp) else ""
    val caption = message?.caption?.trim()?.takeIf { it.isNotBlank() }
        ?: message?.body?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("/9j/") }
        ?: "Shared photo"

    ConfigureStatusBars(useDarkIcons = false)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Night
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconTile(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        container = Color.White.copy(alpha = 0.08f),
                        tint = Color.White,
                        size = 36.dp,
                        corner = 13.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chatName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(
                                message?.let { mediaLabel(it.type) },
                                timeLabel.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { "Media" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        image != null -> Image(
                            bitmap = image,
                            contentDescription = "Media",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp)),
                            contentScale = ContentScale.Fit
                        )
                        loaded -> Text(
                            text = "Could not load media",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        else -> CircularProgressIndicator(
                            color = Color(0xFF2FCB8A),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Saved to media")
                            if (fileSize > 0) {
                                append(" · ")
                                append(formatFileSize(fileSize))
                            }
                            if (message != null && message.mediaWidth > 0 && message.mediaHeight > 0) {
                                append(" · ")
                                append(message.mediaWidth)
                                append(" × ")
                                append(message.mediaHeight)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.54f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        ViewerChip(Icons.Rounded.Download, "Downloaded")
                        ViewerChip(Icons.Rounded.Shield, "Encrypted")
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerChip(icon: ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
