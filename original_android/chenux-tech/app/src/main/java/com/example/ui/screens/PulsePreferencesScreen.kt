package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import com.example.core.PulseNotificationManager
import com.example.data.PulseCatalog
import com.example.data.PulseNotificationPrefs
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.chenuxChipColors
import com.example.ui.theme.LocalChenuxColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulsePreferencesScreen(
    prefs: PulseNotificationPrefs,
    fcmStatus: String,
    onSave: (PulseNotificationPrefs) -> Unit,
    onRefreshToken: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalChenuxColors.current

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasOsPermission by remember {
        mutableStateOf(PulseNotificationManager.hasNotificationPermission(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOsPermission = PulseNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showPermissionRationale by remember { mutableStateOf(false) }

    var enabled by remember(prefs.enabled, hasOsPermission) {
        mutableStateOf(prefs.enabled && hasOsPermission)
    }
    var breakingNews by remember(prefs.breakingNews) { mutableStateOf(prefs.breakingNews) }
    var dailyDigest by remember(prefs.dailyDigest) { mutableStateOf(prefs.dailyDigest) }
    var aiUpdates by remember(prefs.aiUpdates) { mutableStateOf(prefs.aiUpdates) }
    var productLaunches by remember(prefs.productLaunches) { mutableStateOf(prefs.productLaunches) }
    var eventReminders by remember(prefs.eventReminders) { mutableStateOf(prefs.eventReminders) }
    var preferredLanguage by remember(prefs.preferredLanguage) { mutableStateOf(prefs.preferredLanguage) }
    var frequency by remember(prefs.frequency) { mutableStateOf(prefs.frequency) }
    var selectedCategories by remember(prefs.preferredCategories) {
        mutableStateOf(prefs.preferredCategories.toSet())
    }
    var quietEnabled by remember(prefs.quietHoursEnabled) { mutableStateOf(prefs.quietHoursEnabled) }
    var quietStart by remember(prefs.quietHoursStart) { mutableIntStateOf(prefs.quietHoursStart.toInt()) }
    var quietEnd by remember(prefs.quietHoursEnd) { mutableIntStateOf(prefs.quietHoursEnd.toInt()) }

    val buildDraft = { permOk: Boolean, masterOn: Boolean ->
        prefs.copy(
            permissionGranted = permOk,
            enabled = masterOn && permOk,
            breakingNews = breakingNews,
            dailyDigest = dailyDigest,
            aiUpdates = aiUpdates,
            productLaunches = productLaunches,
            eventReminders = eventReminders,
            preferredCategories = selectedCategories.toList(),
            preferredLanguage = preferredLanguage,
            frequency = frequency,
            quietHoursEnabled = quietEnabled,
            quietHoursStart = quietStart.toLong(),
            quietHoursEnd = quietEnd.toLong()
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsPermission = granted
        enabled = granted
        onSave(buildDraft(granted, granted))
    }

    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            icon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = semantic.accentText) },
            title = { Text("Enable Pulse Notifications") },
            text = {
                Text(
                    "CHENUX TECH Pulse only sends alerts you choose—such as verified breaking tech news, your daily digest, product launches, and upcoming event reminders. We never send spam and always respect your quiet hours. You can turn alerts off anytime."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showPermissionRationale = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        hasOsPermission = true
                        enabled = true
                        onSave(buildDraft(true, true))
                    }
                }) { Text("Allow Alerts") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRationale = false }) {
                    Text("Not Now", color = semantic.accentText)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pulse_preferences_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Column {
                    Text("Pulse Preferences", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                    Text("FCM push controls & quiet hours", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                }
            }
        }

        // Permission & Device Status Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = if (hasOsPermission && enabled) semantic.successText.copy(alpha = 0.6f) else semantic.warningText.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (hasOsPermission && enabled) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (hasOsPermission && enabled) semantic.successText else semantic.warningText
                        )
                        Column {
                            Text(
                                if (hasOsPermission && enabled) "Pulse Notifications Active" else "Notifications Paused",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Permission: ${if (hasOsPermission) "Granted" else "Not granted"} • Status: $fcmStatus",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { turnOn ->
                            if (turnOn && !hasOsPermission) {
                                showPermissionRationale = true
                            } else {
                                enabled = turnOn
                                // Persist immediately so leaving the screen/app never reverts the toggle.
                                onSave(buildDraft(hasOsPermission, turnOn))
                            }
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasOsPermission) {
                        Button(
                            onClick = { showPermissionRationale = true },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Grant Permission") }
                    }
                    OutlinedButton(
                        onClick = onRefreshToken,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Sync Device")
                    }
                }
            }
        }

        // Alert Types
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Alert Types", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                Spacer(Modifier.height(6.dp))
                PrefToggleRow("Breaking technology news", breakingNews) { breakingNews = it }
                PrefToggleRow("Daily technology digest", dailyDigest) { dailyDigest = it }
                PrefToggleRow("AI updates", aiUpdates) { aiUpdates = it }
                PrefToggleRow("Product launches", productLaunches) { productLaunches = it }
                PrefToggleRow("Event reminders", eventReminders) { eventReminders = it }
            }
        }

        // Language & Frequency
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Language & Frequency", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(preferredLanguage == "en", { preferredLanguage = "en" }, label = { Text("English") }, colors = chenuxChipColors())
                    FilterChip(preferredLanguage == "si", { preferredLanguage = "si" }, label = { Text("සිංහල") }, colors = chenuxChipColors())
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PulseCatalog.frequencyOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = frequency == key,
                            onClick = { frequency = key },
                            label = { Text(label) },
                            colors = chenuxChipColors()
                        )
                    }
                }
            }
        }

        // Quiet Hours
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = semantic.accentText)
                        Text("Quiet Hours", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                    }
                    Switch(quietEnabled, { quietEnabled = it })
                }
                Text(
                    "Silence non-urgent push notifications between the selected local hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HourStepper("Start", quietStart) { quietStart = (quietStart + it + 24) % 24 }
                    HourStepper("End", quietEnd) { quietEnd = (quietEnd + it + 24) % 24 }
                }
            }
        }

        // Preferred Categories (All 11)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Preferred Categories (${selectedCategories.size}/${PulseCatalog.categories.size})", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PulseCatalog.categories.forEach { cat ->
                        val active = cat in selectedCategories
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedCategories = if (active) selectedCategories - cat else selectedCategories + cat
                            },
                            label = { Text(cat) },
                            colors = chenuxChipColors()
                        )
                    }
                }
            }
        }

        item {
            NeonGradientButton(
                text = "Save Pulse Preferences",
                onClick = { onSave(buildDraft(hasOsPermission, enabled)) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_pulse_prefs_button"
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PrefToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun HourStepper(label: String, hour: Int, onStep: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = { onStep(-1) }, modifier = Modifier.height(48.dp)) { Text("−") }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(String.format("%02d:00", hour), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        OutlinedButton(onClick = { onStep(1) }, modifier = Modifier.height(48.dp)) { Text("+") }
    }
}
