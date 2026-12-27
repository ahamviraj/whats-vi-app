package com.ahamviraj.whatsapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.ipc.ChatDetail
import com.ahamviraj.whatsapp.core.ipc.ChatDetailParticipant
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ContactProfileDialog(
    chat: ChatEntity,
    detail: ChatDetail?,
    loading: Boolean,
    error: String,
    actionInProgress: String?,
    actionError: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit,
    onAction: (String) -> Unit,
    onGroupAction: (action: String, memberIds: String, subject: String, description: String) -> Unit = { action, _, _, _ ->
        onAction(action)
    },
    onPickGroupPhoto: (() -> Unit)? = null
) {
    val fresh = detail?.takeIf { it.ok && it.chatId == chat.id }
    val kind = when {
        fresh != null && fresh.kind.isNotBlank() -> fresh.kind
        chat.isCommunity -> "community"
        chat.isChannel -> "channel"
        chat.isGroup -> "group"
        else -> "contact"
    }
    val name = fresh?.name?.takeIf { it.isNotBlank() }
        ?: chat.name.ifBlank { chat.id }
    val avatarUrl = fresh?.avatarUrl?.takeIf { it.isNotBlank() }
        ?: chat.avatarUrl
    val fullAvatarUrl = fresh?.avatarFullUrl?.takeIf { it.isNotBlank() }
        ?: chat.avatarFullUrl.ifBlank { avatarUrl }
    val isContact = kind == "contact"
    val phone = formatPhoneNumber(
        fresh?.phone?.takeIf { it.isNotBlank() }
            ?: chat.phoneNumber.ifBlank {
                if (isContact && chat.id.endsWith("@c.us")) chat.id else ""
            }
    )
    val username = fresh?.username.orEmpty().trim().removePrefix("@")
    val about = (fresh?.about?.takeIf { it.isNotBlank() } ?: chat.about).trim()
    val description = (fresh?.description?.takeIf { it.isNotBlank() } ?: chat.about).trim()
    val typeLabel = when (kind) {
        "community" -> "WhatsApp community"
        "channel" -> "WhatsApp channel"
        "group" -> "WhatsApp group"
        else -> "WhatsApp contact"
    }
    val openLabel = when (kind) {
        "community" -> "Open community"
        "channel" -> "Open channel"
        "group" -> "Open group"
        else -> "Open chat"
    }
    val dismissState = rememberSwipeDismissState()
    var expanded by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    val canManageGroup = kind == "group" && fresh != null &&
        fresh.isMember && !fresh.isReadOnly
    val isGroupAdmin = fresh?.isAdmin == true || fresh?.isSuperAdmin == true
    var groupDialog by remember { mutableStateOf<String?>(null) }
    var groupText by remember { mutableStateOf("") }
    var addMembersText by remember { mutableStateOf("") }
    var memberToRemove by remember { mutableStateOf<ChatDetailParticipant?>(null) }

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
                .padding(horizontal = if (expanded) 0.dp else 20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (expanded) {
                ExpandedProfilePicture(
                    name = name,
                    fullAvatarUrl = fullAvatarUrl,
                    onCollapse = { expanded = false }
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val maxDialogHeight = maxHeight * 0.92f
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxDialogHeight)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = when (kind) {
                                        "community" -> "COMMUNITY INFO"
                                        "group" -> "GROUP INFO"
                                        "channel" -> "CHANNEL INFO"
                                        else -> "PROFILE"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Muted,
                                    letterSpacing = 1.2.sp
                                )
                                IconTile(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close details",
                                    onClick = onDismiss,
                                    modifier = Modifier.pressScale(pressedScale = 0.9f),
                                    container = Card,
                                    tint = Ink
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            BrandAvatar(
                                name = name,
                                size = 84.dp,
                                isGroup = !isContact,
                                avatarUrl = avatarUrl,
                                modifier = Modifier
                                    .pressScale(pressedScale = 0.94f)
                                    .clip(CircleShape)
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
                                text = name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Ink,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = typeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted
                            )
                            if (loading) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Green
                                    )
                                    Text(
                                        text = "Loading latest details...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Muted
                                    )
                                }
                            }
                            if (error.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                ProfileMessageCard(
                                    message = error,
                                    actionLabel = "Retry",
                                    onAction = onRetry,
                                    container = Color(0xFFFFE3DF),
                                    tint = Coral
                                )
                            }
                            if (actionError.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                ProfileMessageCard(
                                    message = actionError,
                                    container = Color(0xFFFFE3DF),
                                    tint = Coral
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            ProfileInfoCard(
                                rows = buildInfoRows(
                                    kind = kind,
                                    chat = chat,
                                    fresh = fresh,
                                    phone = phone,
                                    username = username,
                                    about = about,
                                    description = description
                                )
                            )
                            if (canManageGroup) {
                                Spacer(Modifier.height(16.dp))
                                SectionLabel(
                                    text = "Group settings",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = Card,
                                    border = BorderStroke(1.dp, Line)
                                ) {
                                    Column(modifier = Modifier.padding(4.dp)) {
                                        GroupSettingRow(
                                            icon = Icons.Rounded.PhotoCamera,
                                            label = "Change group photo",
                                            enabled = actionInProgress == null,
                                            onClick = { onPickGroupPhoto?.invoke() }
                                        )
                                        if (avatarUrl.isNotBlank() && onPickGroupPhoto != null) {
                                            HorizontalDivider(
                                                color = Line.copy(alpha = 0.7f),
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                            GroupSettingRow(
                                                icon = Icons.Rounded.DeleteOutline,
                                                label = "Remove group photo",
                                                container = Color(0xFFFFE3DF),
                                                tint = Coral,
                                                enabled = actionInProgress == null,
                                                onClick = {
                                                    onGroupAction(
                                                        EngineIpc.CHAT_ACTION_DELETE_GROUP_PHOTO,
                                                        "",
                                                        "",
                                                        ""
                                                    )
                                                }
                                            )
                                        }
                                        HorizontalDivider(
                                            color = Line.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        GroupSettingRow(
                                            icon = Icons.Rounded.Edit,
                                            label = "Change group name",
                                            enabled = actionInProgress == null,
                                            onClick = {
                                                groupText = name
                                                groupDialog = "name"
                                            }
                                        )
                                        HorizontalDivider(
                                            color = Line.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        GroupSettingRow(
                                            icon = Icons.Rounded.Description,
                                            label = "Change group description",
                                            enabled = actionInProgress == null,
                                            onClick = {
                                                groupText = description
                                                groupDialog = "description"
                                            }
                                        )
                                        HorizontalDivider(
                                            color = Line.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        GroupSettingRow(
                                            icon = Icons.Rounded.PersonAdd,
                                            label = "Add members",
                                            enabled = actionInProgress == null,
                                            onClick = {
                                                addMembersText = ""
                                                groupDialog = "add_members"
                                            }
                                        )
                                    }
                                }
                            }
                            if (!isContact) {
                                val subgroups = fresh?.subgroups.orEmpty()
                                if (subgroups.isNotEmpty()) {
                                    Spacer(Modifier.height(16.dp))
                                    SectionLabel(
                                        text = "Subgroups",
                                        trailing = (fresh?.subgroupCount
                                            ?: subgroups.size).toString(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = Card,
                                        border = BorderStroke(1.dp, Line)
                                    ) {
                                        Column(modifier = Modifier.padding(4.dp)) {
                                            subgroups.take(12).forEachIndexed { index, subgroup ->
                                                if (index > 0) {
                                                    HorizontalDivider(
                                                        color = Line.copy(alpha = 0.7f),
                                                        modifier = Modifier.padding(horizontal = 12.dp)
                                                    )
                                                }
                                                SubgroupRow(subgroup)
                                            }
                                            if (subgroups.size > 12) {
                                                Text(
                                                    text = "+${subgroups.size - 12} more subgroups",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Muted,
                                                    modifier = Modifier.padding(
                                                        horizontal = 12.dp,
                                                        vertical = 8.dp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                                val participants = fresh?.participants.orEmpty()
                                if (participants.isNotEmpty()) {
                                    Spacer(Modifier.height(16.dp))
                                    SectionLabel(
                                        text = "Members",
                                        trailing = (fresh?.memberCount
                                            ?.takeIf { it > 0 }
                                            ?: participants.size).toString(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = Card,
                                        border = BorderStroke(1.dp, Line)
                                    ) {
                                        Column(modifier = Modifier.padding(4.dp)) {
                                            participants.take(24).forEachIndexed { index, participant ->
                                                if (index > 0) {
                                                    HorizontalDivider(
                                                        color = Line.copy(alpha = 0.7f),
                                                        modifier = Modifier.padding(horizontal = 12.dp)
                                                    )
                                                }
                                                ParticipantRow(
                                                    participant = participant,
                                                    canManage = kind == "group" &&
                                                        isGroupAdmin &&
                                                        !participant.isMe,
                                                    busy = actionInProgress != null,
                                                    onPromote = {
                                                        onGroupAction(
                                                            EngineIpc.CHAT_ACTION_PROMOTE_MEMBER,
                                                            participant.id,
                                                            "",
                                                            ""
                                                        )
                                                    },
                                                    onDemote = {
                                                        onGroupAction(
                                                            EngineIpc.CHAT_ACTION_DEMOTE_MEMBER,
                                                            participant.id,
                                                            "",
                                                            ""
                                                        )
                                                    },
                                                    onRemove = { memberToRemove = participant }
                                                )
                                            }
                                            if (participants.size > 24) {
                                                Text(
                                                    text = "+${participants.size - 24} more members",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Muted,
                                                    modifier = Modifier.padding(
                                                        horizontal = 12.dp,
                                                        vertical = 8.dp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            PrimaryAction(
                                text = openLabel,
                                onClick = onOpenChat,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(pressedScale = 0.97f),
                                icon = Icons.Rounded.ChatBubble
                            )
                            val actions = buildActions(kind, fresh)
                            if (actions.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                actions.forEach { action ->
                                    DangerAction(
                                        action = action.first,
                                        label = action.second,
                                        icon = actionIcon(action.first),
                                        enabled = actionInProgress == null,
                                        busy = actionInProgress == action.first,
                                        onClick = {
                                            confirmAction = action.first
                                        }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            if (actionInProgress != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Coral
                                    )
                                    Text(
                                        text = actionInProgressLabel(actionInProgress),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Muted
                                    )
                                }
                            }
                        }
                    }
                    val pending = confirmAction
                    if (pending != null) {
                        val spec = actionSpec(pending, name)
                        AlertDialog(
                            onDismissRequest = {
                                if (actionInProgress == null) confirmAction = null
                            },
                            containerColor = Paper,
                            titleContentColor = Ink,
                            textContentColor = Muted,
                            title = {
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = spec.message,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = actionInProgress == null,
                                    onClick = {
                                        confirmAction = null
                                        onAction(pending)
                                    }
                                ) {
                                    Text(
                                        text = spec.confirmLabel,
                                        color = Coral,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = actionInProgress == null,
                                    onClick = { confirmAction = null }
                                ) {
                                    Text(text = "Cancel", color = Muted)
                                }
                            }
                        )
                    }
                    val openGroupDialog = groupDialog
                    if (openGroupDialog != null && canManageGroup) {
                        AlertDialog(
                            onDismissRequest = {
                                if (actionInProgress == null) groupDialog = null
                            },
                            containerColor = Paper,
                            titleContentColor = Ink,
                            textContentColor = Muted,
                            title = {
                                Text(
                                    text = when (openGroupDialog) {
                                        "name" -> "Change group name"
                                        "description" -> "Change group description"
                                        else -> "Add members"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    when (openGroupDialog) {
                                        "name" -> OutlinedTextField(
                                            value = groupText,
                                            onValueChange = { groupText = it },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("Group name") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        "description" -> OutlinedTextField(
                                            value = groupText,
                                            onValueChange = { groupText = it },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("Description") },
                                            placeholder = { Text("Leave empty to remove") },
                                            minLines = 3,
                                            maxLines = 6,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        else -> OutlinedTextField(
                                            value = addMembersText,
                                            onValueChange = { addMembersText = it },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("Phone numbers") },
                                            placeholder = {
                                                Text("With country code, separated by commas or new lines")
                                            },
                                            minLines = 2,
                                            maxLines = 5,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                val valid = when (openGroupDialog) {
                                    "name" -> groupText.trim().isNotEmpty()
                                    "description" -> groupText.trim() != description.trim()
                                    else -> normalizeDialerMembers(addMembersText).isNotEmpty()
                                }
                                TextButton(
                                    enabled = actionInProgress == null && valid,
                                    onClick = {
                                        when (openGroupDialog) {
                                            "name" -> onGroupAction(
                                                EngineIpc.CHAT_ACTION_SET_SUBJECT,
                                                "",
                                                groupText.trim(),
                                                ""
                                            )
                                            "description" -> onGroupAction(
                                                EngineIpc.CHAT_ACTION_SET_DESCRIPTION,
                                                "",
                                                "",
                                                groupText.trim()
                                            )
                                            else -> onGroupAction(
                                                EngineIpc.CHAT_ACTION_ADD_MEMBERS,
                                                normalizeDialerMembers(addMembersText),
                                                "",
                                                ""
                                            )
                                        }
                                        groupDialog = null
                                    }
                                ) {
                                    Text(
                                        text = if (openGroupDialog == "add_members") {
                                            "Add"
                                        } else {
                                            "Save"
                                        },
                                        color = Green,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = actionInProgress == null,
                                    onClick = { groupDialog = null }
                                ) {
                                    Text(text = "Cancel", color = Muted)
                                }
                            }
                        )
                    }
                    val removeTarget = memberToRemove
                    if (removeTarget != null) {
                        val removeName = removeTarget.name.ifBlank { removeTarget.id }
                        AlertDialog(
                            onDismissRequest = {
                                if (actionInProgress == null) memberToRemove = null
                            },
                            containerColor = Paper,
                            titleContentColor = Ink,
                            textContentColor = Muted,
                            title = {
                                Text(
                                    text = "Remove member?",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = "Remove $removeName from $name?",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = actionInProgress == null,
                                    onClick = {
                                        onGroupAction(
                                            EngineIpc.CHAT_ACTION_REMOVE_MEMBER,
                                            removeTarget.id,
                                            "",
                                            ""
                                        )
                                        memberToRemove = null
                                    }
                                ) {
                                    Text(
                                        text = "Remove",
                                        color = Coral,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = actionInProgress == null,
                                    onClick = { memberToRemove = null }
                                ) {
                                    Text(text = "Cancel", color = Muted)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class InfoRow(
    val icon: ImageVector,
    val label: String,
    val value: String
)

private fun buildInfoRows(
    kind: String,
    chat: ChatEntity,
    fresh: ChatDetail?,
    phone: String,
    username: String,
    about: String,
    description: String
): List<InfoRow> {
    val rows = mutableListOf<InfoRow>()
    if (kind == "contact") {
        rows += InfoRow(Icons.Rounded.Call, "Phone", phone.ifBlank { "Not available" })
        rows += InfoRow(Icons.Rounded.Info, "About", about.ifBlank { "No about info" })
        if (username.isNotBlank()) {
            rows += InfoRow(Icons.Rounded.Info, "Username", "@$username")
        }
        val accountTypes = buildList {
            if (fresh?.isBusiness == true) add("Business")
            if (fresh?.isEnterprise == true) add("Enterprise")
        }
        if (accountTypes.isNotEmpty()) {
            rows += InfoRow(
                Icons.Rounded.Description,
                "Account",
                accountTypes.joinToString(" / ")
            )
        }
        if (fresh != null) {
            if (fresh.isBlocked) {
                rows += InfoRow(Icons.Rounded.Shield, "Status", "Blocked")
            }
            rows += InfoRow(
                Icons.Rounded.Groups,
                "Address book",
                if (fresh.isMyContact) "Saved contact" else "Not saved in contacts"
            )
        }
    } else if (kind == "channel") {
        rows += InfoRow(
            Icons.Rounded.Info,
            "Description",
            description.ifBlank { "No description" }
        )
        if ((fresh?.followers ?: 0) > 0) {
            rows += InfoRow(
                Icons.Rounded.Groups,
                "Followers",
                formatCount(fresh?.followers ?: 0)
            )
        }
        if (fresh?.isVerified == true) {
            rows += InfoRow(Icons.Rounded.Shield, "Status", "Verified channel")
        }
        if ((fresh?.createdAt ?: 0L) > 0L) {
            rows += InfoRow(
                Icons.Rounded.Info,
                "Created",
                formatDetailDate(fresh?.createdAt ?: 0L)
            )
        }
    } else {
        rows += InfoRow(
            Icons.Rounded.Info,
            "Description",
            description.ifBlank { "No description" }
        )
        val memberCount = fresh?.memberCount ?: 0
        if (memberCount > 0) {
            val adminCount = fresh?.adminCount ?: 0
            val value = if (adminCount > 0) {
                "${formatCount(memberCount)} members - ${formatCount(adminCount)} admin" +
                    if (adminCount == 1) "" else "s"
            } else {
                "${formatCount(memberCount)} members"
            }
            rows += InfoRow(Icons.Rounded.Groups, "Members", value)
        }
        val owner = fresh?.owner.orEmpty().trim()
        if (owner.isNotBlank()) {
            rows += InfoRow(Icons.Rounded.Info, "Owner", owner)
        }
        if ((fresh?.createdAt ?: 0L) > 0L) {
            rows += InfoRow(
                Icons.Rounded.Info,
                "Created",
                formatDetailDate(fresh?.createdAt ?: 0L)
            )
        }
        if (fresh?.isAnnounce == true) {
            rows += InfoRow(
                Icons.Rounded.Lock,
                "Messaging",
                "Only admins can send messages"
            )
        }
        if (fresh?.isRestrict == true) {
            rows += InfoRow(
                Icons.Rounded.Shield,
                "Group info",
                "Only admins can edit group info"
            )
        }
        if (fresh?.membershipApproval == true) {
            rows += InfoRow(
                Icons.Rounded.Shield,
                "Approval",
                "Admins must approve new members"
            )
        }
        val ephemeral = fresh?.ephemeralSeconds ?: 0
        if (ephemeral > 0) {
            rows += InfoRow(
                Icons.Rounded.Info,
                "Disappearing messages",
                formatEphemeralDuration(ephemeral)
            )
        }
        val parentName = fresh?.parentCommunityName.orEmpty().trim()
        val parentId = fresh?.parentCommunityId.orEmpty().trim()
        if (parentName.isNotBlank() || parentId.isNotBlank()) {
            rows += InfoRow(
                Icons.Rounded.Groups,
                "Community",
                parentName.ifBlank { parentId }
            )
        }
        if (fresh?.isAdmin == true || fresh?.isSuperAdmin == true) {
            rows += InfoRow(
                Icons.Rounded.Shield,
                "Your role",
                if (fresh?.isSuperAdmin == true) "Owner" else "Admin"
            )
        }
        if (fresh?.isReadOnly == true || fresh?.isMember == false) {
            rows += InfoRow(
                Icons.Rounded.Info,
                "Membership",
                "You are no longer an active member"
            )
        }
        if (fresh?.isSuspended == true) {
            rows += InfoRow(Icons.Rounded.Info, "Status", "Suspended")
        }
        if (fresh?.isTerminated == true) {
            rows += InfoRow(Icons.Rounded.Info, "Status", "Terminated")
        }
        if (kind == "group" && chat.isCommunity) {
            rows += InfoRow(Icons.Rounded.Groups, "Type", "Community")
        }
    }
    return rows
}

private fun buildActions(
    kind: String,
    fresh: ChatDetail?
): List<Pair<String, String>> {
    val actions = mutableListOf<Pair<String, String>>()
    when (kind) {
        "contact" -> {
            actions += EngineIpc.CHAT_ACTION_DELETE_CHAT to "Delete chat"
            if (fresh?.isMyContact == true) {
                actions += EngineIpc.CHAT_ACTION_DELETE_CONTACT to "Delete contact"
            }
        }
        "group" -> {
            val active = fresh == null ||
                (fresh.isMember && !fresh.isReadOnly)
            if (active) {
                actions += EngineIpc.CHAT_ACTION_EXIT_GROUP to "Exit group"
            }
            actions += EngineIpc.CHAT_ACTION_DELETE_GROUP to "Delete group"
        }
        "community" -> {
            val active = fresh == null || !fresh.isReadOnly
            if (active) {
                actions += EngineIpc.CHAT_ACTION_EXIT_COMMUNITY to "Exit community"
            }
            actions += EngineIpc.CHAT_ACTION_DELETE_COMMUNITY to "Delete community"
        }
        "channel" -> {
            actions += EngineIpc.CHAT_ACTION_DELETE_CHAT to "Delete chat"
        }
    }
    return actions
}

private fun actionIcon(action: String): ImageVector = when (action) {
    EngineIpc.CHAT_ACTION_EXIT_GROUP,
    EngineIpc.CHAT_ACTION_EXIT_COMMUNITY -> Icons.Rounded.Logout
    else -> Icons.Rounded.DeleteOutline
}

private fun actionInProgressLabel(action: String): String = when (action) {
    EngineIpc.CHAT_ACTION_DELETE_CHAT -> "Deleting chat..."
    EngineIpc.CHAT_ACTION_DELETE_CONTACT -> "Deleting contact..."
    EngineIpc.CHAT_ACTION_EXIT_GROUP -> "Exiting group..."
    EngineIpc.CHAT_ACTION_DELETE_GROUP -> "Deleting group..."
    EngineIpc.CHAT_ACTION_EXIT_COMMUNITY -> "Exiting community..."
    EngineIpc.CHAT_ACTION_DELETE_COMMUNITY -> "Deleting community..."
    EngineIpc.CHAT_ACTION_ADD_MEMBERS -> "Adding members..."
    EngineIpc.CHAT_ACTION_REMOVE_MEMBER -> "Removing member..."
    EngineIpc.CHAT_ACTION_PROMOTE_MEMBER -> "Making admin..."
    EngineIpc.CHAT_ACTION_DEMOTE_MEMBER -> "Dismissing admin..."
    EngineIpc.CHAT_ACTION_SET_SUBJECT -> "Updating group name..."
    EngineIpc.CHAT_ACTION_SET_DESCRIPTION -> "Updating description..."
    EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO -> "Updating group photo..."
    EngineIpc.CHAT_ACTION_DELETE_GROUP_PHOTO -> "Removing group photo..."
    else -> "Working..."
}

internal fun actionSuccessMessage(action: String): String = when (action) {
    EngineIpc.CHAT_ACTION_DELETE_CHAT -> "Chat deleted"
    EngineIpc.CHAT_ACTION_DELETE_CONTACT -> "Contact deleted"
    EngineIpc.CHAT_ACTION_EXIT_GROUP -> "Exited group"
    EngineIpc.CHAT_ACTION_DELETE_GROUP -> "Group deleted"
    EngineIpc.CHAT_ACTION_EXIT_COMMUNITY -> "Exited community"
    EngineIpc.CHAT_ACTION_DELETE_COMMUNITY -> "Community deleted"
    EngineIpc.CHAT_ACTION_CREATE_GROUP -> "Group created"
    EngineIpc.CHAT_ACTION_ADD_MEMBERS -> "Members added"
    EngineIpc.CHAT_ACTION_REMOVE_MEMBER -> "Member removed"
    EngineIpc.CHAT_ACTION_PROMOTE_MEMBER -> "Member promoted to admin"
    EngineIpc.CHAT_ACTION_DEMOTE_MEMBER -> "Admin dismissed"
    EngineIpc.CHAT_ACTION_SET_SUBJECT -> "Group name updated"
    EngineIpc.CHAT_ACTION_SET_DESCRIPTION -> "Group description updated"
    EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO -> "Group photo updated"
    EngineIpc.CHAT_ACTION_DELETE_GROUP_PHOTO -> "Group photo removed"
    else -> "Done"
}

internal fun isGroupManagementAction(action: String): Boolean = when (action) {
    EngineIpc.CHAT_ACTION_CREATE_GROUP,
    EngineIpc.CHAT_ACTION_ADD_MEMBERS,
    EngineIpc.CHAT_ACTION_REMOVE_MEMBER,
    EngineIpc.CHAT_ACTION_PROMOTE_MEMBER,
    EngineIpc.CHAT_ACTION_DEMOTE_MEMBER,
    EngineIpc.CHAT_ACTION_SET_SUBJECT,
    EngineIpc.CHAT_ACTION_SET_DESCRIPTION,
    EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO,
    EngineIpc.CHAT_ACTION_DELETE_GROUP_PHOTO -> true
    else -> false
}

internal fun isDeleteAction(action: String): Boolean = when (action) {
    EngineIpc.CHAT_ACTION_DELETE_CHAT,
    EngineIpc.CHAT_ACTION_DELETE_GROUP,
    EngineIpc.CHAT_ACTION_DELETE_COMMUNITY -> true
    else -> false
}

internal fun chatActionFor(chat: ChatEntity): String = when {
    chat.isCommunity -> EngineIpc.CHAT_ACTION_DELETE_COMMUNITY
    chat.isGroup -> EngineIpc.CHAT_ACTION_DELETE_GROUP
    else -> EngineIpc.CHAT_ACTION_DELETE_CHAT
}

internal fun deleteConfirmationTitle(chat: ChatEntity): String = when {
    chat.isCommunity -> "Delete community?"
    chat.isGroup -> "Delete group?"
    chat.isChannel -> "Delete channel chat?"
    else -> "Delete chat?"
}

internal fun deleteConfirmationMessage(chat: ChatEntity): String = when {
    chat.isCommunity ->
        "You will exit this community, leave its groups, and delete them from your account. This cannot be undone."
    chat.isGroup ->
        "You will exit this group and delete its chat from your account. This cannot be undone."
    chat.isChannel ->
        "This removes the channel chat from this device and your WhatsApp account."
    else ->
        "This removes the chat from this device and your WhatsApp account. Messages in this chat will be deleted."
}

private data class ActionSpec(
    val title: String,
    val message: String,
    val confirmLabel: String
)

private fun actionSpec(action: String, name: String): ActionSpec = when (action) {
    EngineIpc.CHAT_ACTION_DELETE_CHAT -> ActionSpec(
        "Delete chat?",
        "This removes the chat with $name from this device and your WhatsApp account. Messages in this chat will be deleted.",
        "Delete chat"
    )
    EngineIpc.CHAT_ACTION_DELETE_CONTACT -> ActionSpec(
        "Delete contact?",
        "This removes $name from your address book. Your chat history remains on WhatsApp.",
        "Delete contact"
    )
    EngineIpc.CHAT_ACTION_EXIT_GROUP -> ActionSpec(
        "Exit group?",
        "You will leave $name and stop receiving its messages. The chat stays visible as read-only.",
        "Exit group"
    )
    EngineIpc.CHAT_ACTION_DELETE_GROUP -> ActionSpec(
        "Delete group?",
        "You will exit $name and delete its chat from your account. This cannot be undone.",
        "Delete group"
    )
    EngineIpc.CHAT_ACTION_EXIT_COMMUNITY -> ActionSpec(
        "Exit community?",
        "You will leave $name and stop receiving community announcements.",
        "Exit community"
    )
    EngineIpc.CHAT_ACTION_DELETE_COMMUNITY -> ActionSpec(
        "Delete community?",
        "You will exit $name, leave its groups, and delete them from your account. This cannot be undone.",
        "Delete community"
    )
    else -> ActionSpec("Are you sure?", "This action cannot be undone.", "Confirm")
}

@Composable
private fun ProfileInfoCard(rows: List<InfoRow>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Card,
        border = BorderStroke(1.dp, Line)
    ) {
        Column(modifier = Modifier.padding(4.dp)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        color = Line.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                ProfileInfoRow(
                    icon = row.icon,
                    label = row.label,
                    value = row.value
                )
            }
        }
    }
}

@Composable
private fun ProfileMessageCard(
    message: String,
    container: Color,
    tint: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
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
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tint,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(text = actionLabel, color = tint, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DangerAction(
    action: String,
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.32f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Coral,
            disabledContentColor = Muted
        )
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = Coral
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SubgroupRow(subgroup: com.ahamviraj.whatsapp.core.ipc.ChatDetailSubgroup) {
    val name = subgroup.name.ifBlank { subgroup.id }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BrandAvatar(
            name = name,
            size = 34.dp,
            isGroup = true,
            avatarUrl = subgroup.avatarUrl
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
            if (subgroup.memberCount > 0) {
                Text(
                    text = "${formatCount(subgroup.memberCount)} members",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted
                )
            }
        }
    }
}

@Composable
private fun GroupSettingRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    container: Color = Mint,
    tint: Color = Green
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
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
                tint = if (enabled) tint else Muted,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) Ink else Muted,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ParticipantRow(
    participant: ChatDetailParticipant,
    canManage: Boolean = false,
    busy: Boolean = false,
    onPromote: (() -> Unit)? = null,
    onDemote: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val name = participant.name.ifBlank { participant.phone.ifBlank { participant.id } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BrandAvatar(
            name = name,
            size = 34.dp,
            avatarUrl = null
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (participant.isMe) "$name (You)" else name,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val secondary = participant.phone.takeIf { it.isNotBlank() }
                ?: participant.id
            if (secondary.isNotBlank()) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (participant.isSuperAdmin || participant.isAdmin) {
            Surface(
                shape = CircleShape,
                color = Mint
            ) {
                Text(
                    text = if (participant.isSuperAdmin) "Owner" else "Admin",
                    style = MaterialTheme.typography.labelSmall,
                    color = Green,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        if (canManage) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!participant.isAdmin && !participant.isSuperAdmin && onPromote != null) {
                    IconTile(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Make $name admin",
                        onClick = onPromote,
                        container = Mint,
                        tint = Green,
                        size = 28.dp,
                        corner = 10.dp,
                        iconSize = 14.dp,
                        enabled = !busy
                    )
                }
                if (participant.isAdmin && !participant.isSuperAdmin && onDemote != null) {
                    IconTile(
                        imageVector = Icons.Rounded.StarOutline,
                        contentDescription = "Dismiss $name as admin",
                        onClick = onDemote,
                        container = Color(0xFFFFF1D6),
                        tint = Color(0xFFB7791F),
                        size = 28.dp,
                        corner = 10.dp,
                        iconSize = 14.dp,
                        enabled = !busy
                    )
                }
                if (!participant.isSuperAdmin && onRemove != null) {
                    IconTile(
                        imageVector = Icons.Rounded.PersonRemove,
                        contentDescription = "Remove $name from group",
                        onClick = onRemove,
                        container = Color(0xFFFFE3DF),
                        tint = Coral,
                        size = 28.dp,
                        corner = 10.dp,
                        iconSize = 14.dp,
                        enabled = !busy
                    )
                }
            }
        }
    }
}

private fun formatDetailDate(rawSeconds: Long): String {
    if (rawSeconds <= 0L) return "Not available"
    val millis = if (rawSeconds > 10_000_000_000L) rawSeconds else rawSeconds * 1000L
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
}

private fun formatEphemeralDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return when {
        safe < 60 -> "$safe seconds"
        safe < 3600 -> "${safe / 60} minutes"
        safe < 86400 -> "${safe / 3600} hours"
        else -> {
            val days = safe / 86400
            "$days day" + if (days == 1) "" else "s"
        }
    }
}

@Composable
private fun ExpandedProfilePicture(
    name: String,
    fullAvatarUrl: String,
    onCollapse: () -> Unit
) {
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
