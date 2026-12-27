package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper

/**
 * Bottom-bar dialer for starting a direct chat/call from a phone number or
 * creating a brand new group.
 */
@Composable
internal fun DialerScreen(
    contacts: List<ChatEntity>,
    busy: Boolean,
    statusMessage: String,
    errorMessage: String,
    onStartChat: (phone: String, mode: String) -> Boolean,
    onCreateGroup: (subject: String, memberIds: String) -> Boolean
) {
    var phone by rememberSaveable { mutableStateOf("") }
    var groupName by rememberSaveable { mutableStateOf("") }
    var groupMembers by rememberSaveable { mutableStateOf("") }
    val canStart = !busy && phone.trim().length >= 6
    val canCreate = !busy &&
        groupName.trim().isNotEmpty() &&
        groupMembers.trim().isNotEmpty()
    val quickContacts = remember(contacts) {
        contacts
            .filter { !it.isGroup && !it.isChannel && !it.isCommunity }
            .filter { it.phoneNumber.isNotBlank() || it.id.endsWith("@c.us") }
            .sortedByDescending { it.timestamp }
            .take(24)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        TabHeader(
            title = "Dialer",
            subtitle = "New chat, call, or group",
            icon = Icons.Rounded.Dialpad
        )
        HorizontalDivider(color = Line)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (statusMessage.isNotBlank()) {
                DialerMessageCard(
                    message = statusMessage,
                    container = Mint,
                    tint = Green,
                    busy = true
                )
            }
            if (errorMessage.isNotBlank()) {
                DialerMessageCard(
                    message = errorMessage,
                    container = Color(0xFFFFE3DF),
                    tint = Coral,
                    busy = false
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = BorderStroke(1.dp, Line)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "START A CONVERSATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                        letterSpacing = 1.2.sp
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Phone number") },
                        placeholder = { Text("+91 98765 43210") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryAction(
                            text = "New chat",
                            onClick = { onStartChat(phone.trim(), EngineIpc.START_MODE_CHAT) },
                            enabled = canStart,
                            icon = Icons.Rounded.ChatBubble,
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryAction(
                            text = "Call",
                            onClick = { onStartChat(phone.trim(), EngineIpc.START_MODE_CALL) },
                            enabled = canStart,
                            icon = Icons.Rounded.Call,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = BorderStroke(1.dp, Line)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CREATE A GROUP",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                        letterSpacing = 1.2.sp
                    )
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Group name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = groupMembers,
                        onValueChange = { groupMembers = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Members") },
                        placeholder = { Text("Phone numbers with country code, separated by commas or new lines") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp)
                    )
                    PrimaryAction(
                        text = if (busy) "Working…" else "Create group",
                        onClick = {
                            onCreateGroup(
                                groupName.trim(),
                                normalizeDialerMembers(groupMembers)
                            )
                        },
                        enabled = canCreate,
                        icon = Icons.Rounded.Groups,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (quickContacts.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Card,
                    border = BorderStroke(1.dp, Line)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "QUICK CONTACTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        quickContacts.forEachIndexed { index, contact ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = Line.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                            DialerContactRow(
                                contact = contact,
                                onPick = { phone = dialerPhoneFor(contact) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun dialerPhoneFor(chat: ChatEntity): String {
    if (chat.phoneNumber.isNotBlank()) {
        return chat.phoneNumber.filter { it.isDigit() || it == '+' }
    }
    val id = chat.id
    if (id.endsWith("@c.us")) {
        return "+" + id.substringBefore('@').filter { it.isDigit() }
    }
    return chat.phoneNumber
}

internal fun normalizeDialerMembers(raw: String): String =
    raw.split('\n', ',', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(",")

@Composable
private fun DialerContactRow(
    contact: ChatEntity,
    onPick: () -> Unit
) {
    val name = contact.name.ifBlank { contact.id }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BrandAvatar(
            name = name,
            size = 38.dp,
            avatarUrl = contact.avatarUrl
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val phone = dialerPhoneFor(contact)
            if (phone.isNotBlank()) {
                Text(
                    text = phone,
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Mint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Dialpad,
                contentDescription = "Use number",
                tint = Green,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun DialerMessageCard(
    message: String,
    container: Color,
    tint: Color,
    busy: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = tint
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChatBubble,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tint,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
