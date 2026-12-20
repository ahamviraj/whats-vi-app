package com.ahamviraj.whatsapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

@Composable
internal fun ContactProfileDialog(
    chat: ChatEntity,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit
) {
    val phone = formatPhoneNumber(
        chat.phoneNumber.ifBlank {
            if (!chat.isGroup && chat.id.endsWith("@c.us")) chat.id else ""
        }
    )
    val about = chat.about.trim()
    val dismissState = rememberSwipeDismissState()
    var expanded by remember { mutableStateOf(false) }

    BackHandler(enabled = expanded) {
        expanded = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 0.dp else 24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (expanded) {
                ExpandedProfilePicture(
                    chat = chat,
                    onCollapse = { expanded = false }
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterAppear(
                            scaleFrom = 0.92f,
                            slideYFrom = 16.dp,
                            durationMillis = 240
                        )
                        .swipeDownToDismiss(
                            state = dismissState,
                            threshold = 96.dp,
                            dismissAlpha = 0.25f,
                            dismissScale = 0.9f,
                            onDismiss = onDismiss
                        ),
                    shape = RoundedCornerShape(28.dp),
                    color = Paper,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    shadowElevation = 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Profile",
                                style = MaterialTheme.typography.labelMedium,
                                color = Muted,
                                letterSpacing = 1.2.sp
                            )
                            IconTile(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close profile",
                                onClick = onDismiss,
                                modifier = Modifier.pressScale(pressedScale = 0.9f),
                                container = Card,
                                tint = Ink
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        BrandAvatar(
                            name = chat.name.ifBlank { chat.id },
                            size = 88.dp,
                            isGroup = chat.isGroup,
                            avatarUrl = chat.avatarUrl,
                            modifier = Modifier
                                .pressScale(pressedScale = 0.94f)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .clickable { expanded = true }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap picture to expand",
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = chat.name.ifBlank { chat.id },
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (chat.isGroup) "WhatsApp group" else "WhatsApp contact",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                        Spacer(Modifier.height(18.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = Card,
                            border = BorderStroke(1.dp, Line)
                        ) {
                            Column(modifier = Modifier.padding(4.dp)) {
                                if (!chat.isGroup) {
                                    ProfileInfoRow(
                                        icon = Icons.Rounded.Call,
                                        label = "Phone",
                                        value = phone.ifBlank { "Not available" }
                                    )
                                    HorizontalDivider(
                                        color = Line.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                                ProfileInfoRow(
                                    icon = Icons.Rounded.Info,
                                    label = if (chat.isGroup) "Description" else "About",
                                    value = if (about.isBlank()) {
                                        if (chat.isGroup) "No description" else "No about info"
                                    } else {
                                        about
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        PrimaryAction(
                            text = if (chat.isGroup) "Open group" else "Open chat",
                            onClick = onOpenChat,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(pressedScale = 0.97f),
                            icon = Icons.Rounded.ChatBubble
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedProfilePicture(
    chat: ChatEntity,
    onCollapse: () -> Unit
) {
    val name = chat.name.ifBlank { chat.id }
    val fullAvatarUrl = chat.avatarFullUrl.ifBlank { chat.avatarUrl }
    val gradient = listOf(Green, Color(0xFF2FCB8A))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.86f))
            .clickable(onClick = onCollapse),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(Brush.linearGradient(gradient)),
                contentAlignment = Alignment.Center
            ) {
                if (fullAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = fullAvatarUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = initialsFor(name),
                        color = Color.White,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap anywhere to collapse",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Green,
                modifier = Modifier.size(17.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                letterSpacing = 0.8.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
