package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.LocalAppStrings
import com.example.data.BookmarkItem
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalChenuxColors

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    userEmail: String,
    isAdmin: Boolean,
    bookmarks: List<BookmarkItem>,
    combinedCompScore: Int,
    onUpdateDisplayName: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPulsePreferences: () -> Unit = {},
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var showEditName by remember { mutableStateOf(false) }
    var nameDraft by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }

    if (showEditName) {
        AlertDialog(
            onDismissRequest = { showEditName = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("Update Display Name") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(60) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = chenuxTextFieldColors()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nameDraft.isNotBlank()) onUpdateDisplayName(nameDraft)
                    showEditName = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditName = false }) { Text("Cancel", color = semantic.accentText) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Profile", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings_button")) {
                    Icon(Icons.Rounded.Settings, contentDescription = strings.settingsTitle, tint = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = semantic.accentGlow.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (profile?.displayName?.firstOrNull() ?: userEmail.firstOrNull() ?: 'C').uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            profile?.displayName?.ifBlank { "CHENUX Member" } ?: "CHENUX Member",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            userEmail.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isAdmin) {
                            Spacer(Modifier.height(4.dp))
                            Text("VERIFIED ADMINISTRATOR", style = MaterialTheme.typography.labelSmall, color = semantic.warningText)
                        }
                    }
                    TextButton(onClick = { showEditName = true }) {
                        Text("Edit", color = semantic.accentText)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatColumn("Bookmarks", "${bookmarks.size}", Modifier.weight(1f))
                    StatColumn("Comp Score", if (combinedCompScore == 0) "—" else "$combinedCompScore", Modifier.weight(1f))
                }
            }
        }

        item {
            SettingsActionRow(Icons.Rounded.Notifications, "Pulse Notification Preferences", onOpenPulsePreferences)
        }

        if (isAdmin) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_admin_dashboard_card"),
                    borderAccent = semantic.warningText.copy(alpha = 0.7f),
                    onClick = onOpenAdmin,
                    padding = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = semantic.warningText, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.adminDashboard, style = MaterialTheme.typography.titleMedium, color = semantic.warningText)
                            Text(
                                "Manage @chenuxtech videos, publish articles, review competitions & AI config",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = semantic.warningText)
                    }
                }
            }
        }

        item {
            Text(strings.bookmarksLabel, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        if (bookmarks.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No saved bookmarks yet",
                    message = "Tap the bookmark icon on any article or video to save it here.",
                    icon = Icons.Rounded.Bookmark
                )
            }
        } else {
            items(bookmarks, key = { it.id }) { bm ->
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = semantic.accentText, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${bm.targetType.uppercase()} • ${bm.subtitle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB3261E),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.logoutLabel)
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    val semantic = LocalChenuxColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = semantic.accentText, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(
    darkTheme: Boolean,
    languageCode: String,
    notificationsEnabled: Boolean,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onOpenPulsePreferences: () -> Unit = {},
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(infoDialogTitle!!) },
            text = { Text(infoDialogBody) },
            confirmButton = { Button(onClick = { infoDialogTitle = null }) { Text("Close") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(strings.settingsTitle, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = semantic.accentText)
                        Text(strings.darkThemeLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onSetDarkTheme, modifier = Modifier.testTag("dark_theme_switch"))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = semantic.accentText)
                        Text(strings.notificationsLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Switch(checked = notificationsEnabled, onCheckedChange = onSetNotifications)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = semantic.accentText)
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = languageCode == "en", onClick = { onSetLanguage("en") }, label = { Text("English") }, colors = chenuxChipColors())
                    FilterChip(selected = languageCode == "si", onClick = { onSetLanguage("si") }, label = { Text("සිංහල (Sinhala)") }, colors = chenuxChipColors())
                }
            }
        }
        item {
            SettingsActionRow(Icons.Rounded.Notifications, "Pulse Alerts, Categories & Quiet Hours", onOpenPulsePreferences)
        }
        item {
            SettingsActionRow(Icons.Rounded.Policy, "Privacy Policy") {
                infoDialogTitle = "Privacy Policy"
                infoDialogBody = "CHENUX TECH stores only your display name, theme/language preferences, saved bookmarks, AI chat threads, and competition entries under strict per-user Firebase Firestore security rules. No API keys are shipped in client code."
            }
        }
        item {
            SettingsActionRow(Icons.Rounded.Description, "Terms of Service") {
                infoDialogTitle = "Terms of Service"
                infoDialogBody = "By participating in CHENUX TECH competitions, you agree to fair play. Leaving an active competition round logs an integrity event reviewed by administrators before any disqualification."
            }
        }
        item {
            SettingsActionRow(Icons.Rounded.Info, "About CHENUX TECH") {
                infoDialogTitle = "About CHENUX TECH"
                infoDialogBody = "CHENUX TECH — Your Ultimate Technology Hub.\n\nVersion: ${BuildConfig.VERSION_NAME} (Android Kotlin + Jetpack Compose)\nOfficial YouTube: https://www.youtube.com/@chenuxtech\nBackend: Firebase Auth (Google Sign-In), Cloud Firestore, Firebase AI Logic & App Check."
            }
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "App Version ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E), contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(strings.logoutLabel)
            }
        }
    }
}

@Composable
private fun SettingsActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = LocalChenuxColors.current.accentText)
                Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
