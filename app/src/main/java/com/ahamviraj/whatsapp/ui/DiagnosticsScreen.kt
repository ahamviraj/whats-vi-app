package com.ahamviraj.whatsapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahamviraj.whatsapp.core.ipc.EngineUiState
import com.ahamviraj.whatsapp.core.ipc.LogoutResult
import com.ahamviraj.whatsapp.core.ipc.ProfileUpdateResult
import com.ahamviraj.whatsapp.ui.theme.Amber
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Coral
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Lavender
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Night
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.PaperDeep
import com.ahamviraj.whatsapp.ui.theme.Sky
import com.ahamviraj.whatsapp.ui.theme.WaviTheme
import com.ahamviraj.whatsapp.ui.theme.currentTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

private const val SECTION_MAIN = "main"
private const val SECTION_NOTIFICATIONS = "notifications"
private const val SECTION_THEMES = "themes"

@Composable
internal fun DiagnosticsScreen(
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    profileUpdateResults: SharedFlow<ProfileUpdateResult>,
    logoutResults: SharedFlow<LogoutResult>,
    onBack: () -> Unit,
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
    onOpenRawWeb: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf(SECTION_MAIN) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var logoutRequested by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var statusOk by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) { onRequestProfile() }
    LaunchedEffect(profileUpdateResults) {
        profileUpdateResults.collect { result ->
            val label = when (result.field) {
                "name" -> "Name"
                "about" -> "About"
                "photo", "delete_photo" -> "Profile photo"
                else -> "Profile"
            }
            statusOk = result.ok
            statusText = if (result.ok) {
                "$label updated"
            } else {
                result.error.ifBlank { "$label update failed" }
            }
        }
    }
    LaunchedEffect(logoutResults) {
        logoutResults.collect { result ->
            logoutRequested = false
            if (!result.ok) {
                statusOk = false
                statusText = result.error.ifBlank { "Logout failed" }
                section = SECTION_MAIN
            }
        }
    }
    LaunchedEffect(statusText) {
        if (statusText.isNotBlank()) {
            delay(4500L)
            statusText = ""
        }
    }

    BackHandler(enabled = section != SECTION_MAIN) {
        section = SECTION_MAIN
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (section) {
            SECTION_NOTIFICATIONS -> {
                item {
                    SettingsHeader(
                        title = "Notifications",
                        onBack = { section = SECTION_MAIN }
                    )
                }
                item {
                    NotificationsSection(
                        engineState = engineState,
                        notificationsAllowed = notificationsAllowed,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onSetNotificationPrefs = onSetNotificationPrefs
                    )
                }
            }
            SECTION_THEMES -> {
                item {
                    SettingsHeader(
                        title = "Themes",
                        onBack = { section = SECTION_MAIN }
                    )
                }
                item {
                    ThemePreviewCard(currentTheme)
                }
                item {
                    SectionLabel(text = "Choose a theme")
                }
                val themes = WaviTheme.entries
                themes.chunked(2).forEachIndexed { rowIndex, rowThemes ->
                    item(key = "theme-row-$rowIndex") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowThemes.forEach { theme ->
                                ThemeOptionCard(
                                    theme = theme,
                                    selected = theme == currentTheme,
                                    onClick = { onSelectTheme(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowThemes.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            else -> {
                item {
                    SettingsHeader(
                        title = "Settings",
                        onBack = onBack,
                        trailing = {
                            val active = engineState.storeReady && engineState.state != "stopped"
                            StatusPill(
                                active = active,
                                label = if (active) "LIVE" else "OFFLINE"
                            )
                        }
                    )
                }
                item {
                    ProfileCard(
                        engineState = engineState,
                        onPhotoClick = { showPhotoDialog = true },
                        onEditName = { showNameDialog = true },
                        onEditAbout = { showAboutDialog = true }
                    )
                }
                if (statusText.isNotBlank()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (statusOk) Mint else Coral.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (statusOk) Green.copy(alpha = 0.2f) else Coral.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (statusOk) {
                                        Icons.Rounded.Check
                                    } else {
                                        Icons.Rounded.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = if (statusOk) Green else Coral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (statusOk) Ink else Coral,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                item {
                    SectionLabel(text = "Preferences")
                }
                item {
                    SettingsOptionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = notificationSummary(
                            engineState.messageNotifications,
                            engineState.callNotifications
                        ),
                        onClick = { section = SECTION_NOTIFICATIONS }
                    )
                }
                item {
                    SettingsOptionRow(
                        icon = Icons.Rounded.Palette,
                        title = "Themes",
                        subtitle = currentTheme.label + " · " + currentTheme.description,
                        onClick = { section = SECTION_THEMES }
                    )
                }
                item {
                    SettingsOptionRow(
                        icon = Icons.Rounded.Logout,
                        title = if (logoutRequested) "Logging out…" else "Log out",
                        subtitle = "Unlink this device and clear local cache",
                        tint = Coral,
                        container = Coral.copy(alpha = 0.12f),
                        titleColor = Coral,
                        enabled = !logoutRequested,
                        showChevron = false,
                        onClick = { showLogoutDialog = true }
                    )
                }
                item {
                    DiagnosticsSection(
                        engineState = engineState,
                        notificationsAllowed = notificationsAllowed,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onStartEngine = onStartEngine,
                        onStopEngine = onStopEngine,
                        onSyncNow = onSyncNow,
                        onOpenRawWeb = onOpenRawWeb,
                        onLogin = onBack
                    )
                }
            }
        }
    }

    val profile = engineState.profile
    if (showNameDialog) {
        var nameDraft by remember { mutableStateOf(profile.name) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = Card,
            title = {
                Text(
                    text = "Edit name",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { value ->
                            if (value.length <= 25) nameDraft = value
                        },
                        label = { Text("Profile name") },
                        supportingText = { Text("${nameDraft.length}/25") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = nameDraft.trim()
                        if (value.isNotBlank()) {
                            onUpdateProfileName(value)
                            showNameDialog = false
                        }
                    },
                    enabled = nameDraft.isNotBlank()
                ) {
                    Text("Save", color = Green, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }

    if (showAboutDialog) {
        var aboutDraft by remember { mutableStateOf(profile.about) }
        var emojiDraft by remember { mutableStateOf(profile.aboutEmoji) }
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Card,
            title = {
                Text(
                    text = "Edit about",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = aboutDraft,
                        onValueChange = { if (it.length <= 139) aboutDraft = it },
                        label = { Text("About") },
                        supportingText = { Text("${aboutDraft.length}/139") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emojiDraft,
                        onValueChange = { if (it.length <= 8) emojiDraft = it },
                        label = { Text("Emoji (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateProfileAbout(aboutDraft, emojiDraft.trim())
                        showAboutDialog = false
                    }
                ) {
                    Text("Save", color = Green, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }

    if (showPhotoDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoDialog = false },
            containerColor = Card,
            title = {
                Text(
                    text = "Profile photo",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
            },
            text = {
                Column {
                    DialogOptionRow(
                        icon = Icons.Rounded.CameraAlt,
                        label = "Change photo",
                        tint = Green,
                        onClick = {
                            showPhotoDialog = false
                            onPickProfilePhoto()
                        }
                    )
                    if (profile.avatarUrl.isNotBlank()) {
                        DialogOptionRow(
                            icon = Icons.Rounded.Logout,
                            label = "Remove photo",
                            tint = Coral,
                            onClick = {
                                showPhotoDialog = false
                                onDeleteProfilePhoto()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoDialog = false }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Card,
            title = {
                Text(
                    text = "Log out of WhatsApp?",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink
                )
            },
            text = {
                Text(
                    text = "This unlinks your phone, clears local chats and media, and returns to the QR code screen. You will need to scan again to use WhatsApp here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        logoutRequested = true
                        onLogout()
                    }
                ) {
                    Text("Log out", color = Coral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }
}

@Composable
private fun SettingsHeader(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconTile(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.pressScale(pressedScale = 0.9f),
            container = Card,
            tint = Ink,
            size = 36.dp,
            corner = 13.dp
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Ink,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
private fun ProfileCard(
    engineState: EngineUiState,
    onPhotoClick: () -> Unit,
    onEditName: () -> Unit,
    onEditAbout: () -> Unit
) {
    val profile = engineState.profile
    val displayName = profile.name.ifBlank { "Your profile" }
    val aboutLine = buildString {
        if (profile.aboutEmoji.isNotBlank()) {
            append(profile.aboutEmoji)
            append(' ')
        }
        append(profile.about.ifBlank { "Add an about" })
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Card,
        border = BorderStroke(1.dp, Line),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.95f)
                        .clickable(onClick = onPhotoClick),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    BrandAvatar(
                        name = displayName,
                        size = 66.dp,
                        avatarUrl = profile.avatarUrl.takeIf { it.isNotBlank() }
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = 2.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Green)
                            .border(2.dp, Card, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Change profile photo",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.phone.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = profile.phone,
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (engineState.storeReady || profile.loaded) {
                            aboutLine
                        } else {
                            "Link a device to load your profile"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (profile.about.isNotBlank() || profile.aboutEmoji.isNotBlank()) {
                            Green
                        } else {
                            Muted
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Line)
            ProfileEditRow(
                label = "Name",
                value = profile.name.ifBlank { "Not set" },
                onClick = onEditName
            )
            HorizontalDivider(color = Line)
            ProfileEditRow(
                label = "About",
                value = aboutLine,
                onClick = onEditAbout
            )
        }
    }
}

@Composable
private fun ProfileEditRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Muted
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Edit $label",
            tint = Muted,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun notificationSummary(messageOn: Boolean, callOn: Boolean): String = when {
    messageOn && callOn -> "Messages and calls on"
    !messageOn && !callOn -> "All alerts off"
    messageOn -> "Messages on · calls silent"
    else -> "Calls on · messages off"
}

@Composable
private fun SettingsOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Green,
    container: Color = Mint,
    titleColor: Color = Ink,
    enabled: Boolean = true,
    showChevron: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.985f),
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Line)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DialogOptionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Ink,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NotificationsSection(
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onSetNotificationPrefs: (Boolean, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsOptionRow(
            icon = if (notificationsAllowed) {
                Icons.Rounded.Notifications
            } else {
                Icons.Rounded.NotificationsOff
            },
            title = "System notifications",
            subtitle = if (notificationsAllowed) {
                "Allowed by Android · tap to review system settings"
            } else {
                "Blocked by Android · tap to enable message alerts"
            },
            tint = if (notificationsAllowed) Green else Coral,
            container = if (notificationsAllowed) Mint else Coral.copy(alpha = 0.12f),
            onClick = onOpenNotificationSettings
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Card,
            border = BorderStroke(1.dp, Line)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                NotificationToggleRow(
                    title = "Message notifications",
                    subtitle = if (engineState.messageNotifications) {
                        "Show alerts for new messages"
                    } else {
                        "New messages arrive without alerts"
                    },
                    checked = engineState.messageNotifications,
                    onCheckedChange = { checked ->
                        onSetNotificationPrefs(checked, engineState.callNotifications)
                    }
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Line)
                Spacer(Modifier.height(12.dp))
                NotificationToggleRow(
                    title = "Call notifications",
                    subtitle = if (engineState.callNotifications) {
                        "Ring and show the incoming call screen"
                    } else {
                        "Incoming calls stay silent with an ongoing notice"
                    },
                    checked = engineState.callNotifications,
                    onCheckedChange = { checked ->
                        onSetNotificationPrefs(engineState.messageNotifications, checked)
                    }
                )
            }
        }
        Text(
            text = "App alerts are separate from the in-app toggles above. If Android blocks this app, both message and call alerts will stay hidden until system notifications are enabled.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Ink
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ThemePreviewCard(theme: WaviTheme) {
    val palette = theme.palette
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = palette.paper,
        border = BorderStroke(1.dp, palette.line)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.green)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = theme.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink
                    )
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
                Icon(
                    imageVector = if (palette.dark) {
                        Icons.Rounded.DarkMode
                    } else {
                        Icons.Rounded.LightMode
                    },
                    contentDescription = null,
                    tint = palette.green,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp),
                color = palette.mint,
                modifier = Modifier.align(Alignment.Start)
            ) {
                Text(
                    text = "Hey! How are you?",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp, 12.dp, 4.dp, 12.dp),
                color = palette.card,
                border = BorderStroke(1.dp, palette.line),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = "Looks great!",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.paperDeep)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Message",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(palette.green)
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: WaviTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = theme.palette
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(pressedScale = 0.97f),
        shape = RoundedCornerShape(18.dp),
        color = Card,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) Green else Line
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.paper)
                        .border(1.dp, palette.line, RoundedCornerShape(11.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.green)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.card)
                        .border(1.dp, palette.line, RoundedCornerShape(11.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.mint)
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = theme.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Green),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = theme.description,
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DiagnosticsSection(
    engineState: EngineUiState,
    notificationsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenRawWeb: () -> Unit,
    onLogin: () -> Unit
) {
    val active = engineState.storeReady && engineState.state != "stopped"
    val onGreen = if (currentTheme.palette.dark) Night else Color.White
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(text = "Connection & diagnostics")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .enterAppear(
                    scaleFrom = 0.97f,
                    slideYFrom = 10.dp,
                    durationMillis = 260
                )
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Green, Color(0xFF0A3E30))
                    )
                )
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-46).dp)
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2FCB8A).copy(alpha = 0.16f))
            )
            Column {
                AnimatedContent(
                    targetState = when {
                        active -> "WhatsApp Web is connected"
                        engineState.state == "stopped" -> "Engine is stopped"
                        else -> "Connecting to WhatsApp Web"
                    },
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                    },
                    label = "engineHeadline"
                ) { headline ->
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (active) {
                        "Session stable · last event ${eventAge(engineState.lastEventAt)}"
                    } else {
                        "Start the engine to restore the linked session."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.62f)
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    HealthMetric(formatCount(engineState.chatCount), "Chats")
                    HealthMetric(formatCount(engineState.messageCount), "Messages")
                    HealthMetric(
                        if (engineState.storeReady) "Ready" else "—",
                        "Store"
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            DiagCard(
                label = "State",
                value = engineState.state.replaceFirstChar { it.uppercase() },
                sub = if (engineState.storeReady) "Bridge injected" else "Waiting for store",
                modifier = Modifier.weight(1f)
            )
            DiagCard(
                label = "Process",
                value = engineState.enginePid.takeIf { it > 0 }?.toString() ?: "—",
                sub = if (engineState.appVisible) "App visible" else "Background",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            DiagCard(
                label = "Notifications",
                value = if (notificationsAllowed) "On" else "Off",
                sub = if (notificationsAllowed) "Alerts enabled" else "Action needed",
                modifier = Modifier.weight(1f)
            )
            DiagCard(
                label = "Last error",
                value = if (engineState.lastError.isBlank()) "None" else "Error",
                sub = engineState.lastError.ifBlank { "All clear" },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            DiagCard(
                label = "Calls",
                value = if (engineState.call.available) "Ready" else "Gated",
                sub = engineState.call.reason.ifBlank {
                    if (engineState.call.available) "Voice enabled" else "Checking support"
                },
                modifier = Modifier.weight(1f)
            )
            DiagCard(
                label = "Last call",
                value = engineState.call.phase.replaceFirstChar { it.uppercase() },
                sub = engineState.call.peerName.ifBlank { "No active call" },
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Card)
                .border(1.dp, Line, RoundedCornerShape(20.dp))
                .padding(13.dp)
        ) {
            SectionLabel(text = "Recent activity")
            Spacer(Modifier.height(5.dp))
            DiagActivityRow(
                color = Green,
                text = "Store ready · ${if (engineState.storeReady) "bridge injected" else "not ready"}",
                time = eventAge(engineState.lastEventAt)
            )
            DiagActivityRow(
                color = Sky,
                text = "Last event · ${engineState.lastEvent.ifBlank { "waiting" }}",
                time = "now"
            )
            DiagActivityRow(
                color = Amber,
                text = "Active chat · ${engineState.activeChatId ?: "none"}",
                time = "—"
            )
            DiagActivityRow(
                color = Lavender,
                text = "QR · ${if (engineState.qr != null) "waiting for scan" else "not required"}",
                time = "—"
            )
        }

        Surface(
            onClick = onOpenRawWeb,
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(pressedScale = 0.985f),
            shape = RoundedCornerShape(20.dp),
            color = Card,
            border = BorderStroke(1.dp, Line)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Mint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = Green,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Raw WhatsApp Web",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink
                    )
                    Text(
                        text = "Open the original web.whatsapp.com interface",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelSmall,
                    color = Green,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!notificationsAllowed) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = BorderStroke(1.dp, Line)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = Coral,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifications are blocked",
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink
                        )
                        Text(
                            text = "Open system settings to enable message alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                    TextButton(onClick = onOpenNotificationSettings) {
                        Text("Open", color = Green, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SettingsAction(
                text = "Sync now",
                icon = Icons.Rounded.Refresh,
                primary = true,
                primaryContent = onGreen,
                onClick = onSyncNow,
                modifier = Modifier.weight(1f)
            )
            SettingsAction(
                text = if (engineState.state == "stopped") "Start" else "Stop",
                icon = Icons.Rounded.Sync,
                primary = false,
                primaryContent = onGreen,
                onClick = if (engineState.state == "stopped") onStartEngine else onStopEngine,
                modifier = Modifier.weight(1f)
            )
        }
        if (engineState.qr != null) {
            TextButton(
                onClick = onLogin,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Back to QR code", color = Green, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HealthMetric(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.52f)
        )
    }
}

@Composable
private fun DiagCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.animateContentSize(animationSpec = tween(200)),
        shape = RoundedCornerShape(18.dp),
        color = Card,
        border = BorderStroke(1.dp, Line)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted
            )
            Spacer(Modifier.height(4.dp))
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                },
                label = "diagCardValue"
            ) { animatedValue ->
                Text(
                    text = animatedValue,
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DiagActivityRow(color: Color, text: String, time: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Ink.copy(alpha = 0.82f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = time,
            style = MaterialTheme.typography.labelSmall,
            color = Muted
        )
    }
}

@Composable
private fun SettingsAction(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    primaryContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .pressScale(pressedScale = 0.96f),
        shape = RoundedCornerShape(14.dp),
        color = if (primary) Green else PaperDeep,
        contentColor = if (primary) primaryContent else Ink,
        border = if (primary) null else BorderStroke(1.dp, Line)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
