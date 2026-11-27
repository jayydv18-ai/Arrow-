package com.yourname.arrowblast.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.yourname.arrowblast.BuildConfig
import com.yourname.arrowblast.data.rewards.DailyReminderScheduler
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.data.settings.UserSettings
import com.yourname.arrowblast.update.AppUpdateUiState

@Composable
fun SettingsScreen(
    settings: UserSettings,
    theme: GameTheme,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleColorfulArrows: (Boolean) -> Unit,
    onToggle3DMode: (Boolean) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onOpenThemes: () -> Unit,
    onResetProgress: () -> Unit,
    onShowMessage: (String) -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            DailyReminderScheduler.scheduleDaily6Pm(context)
            onToggleDailyReminder(true)
            onShowMessage("Daily 6:00 PM reminder enabled")
        } else {
            DailyReminderScheduler.cancel(context)
            onToggleDailyReminder(false)
            onShowMessage("Notification permission denied")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = theme.onBackground
        )
        Text(
            text = "Customize audio, visuals, and reminders",
            style = MaterialTheme.typography.bodyMedium,
            color = theme.secondaryInk
        )

        Spacer(Modifier.height(14.dp))

        SettingsSectionCard(title = "Audio & Touch", theme = theme) {
            SettingsToggleRow(
                icon = Icons.Filled.VolumeUp,
                title = "Sound Effects",
                subtitle = "Procedural slide pops & chimes",
                checked = settings.soundOn,
                onCheckedChange = onToggleSound,
                theme = theme,
                testTag = "setting_sound_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.MusicNote,
                title = "Ambient Music",
                subtitle = "Soft 70 BPM calm synth pad",
                checked = settings.musicOn,
                onCheckedChange = onToggleMusic,
                theme = theme,
                testTag = "setting_music_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.Vibration,
                title = "Haptics",
                subtitle = "Light tactile taps & error buzz",
                checked = settings.hapticsOn,
                onCheckedChange = onToggleHaptics,
                theme = theme,
                testTag = "setting_haptics_switch"
            )
        }

        Spacer(Modifier.height(12.dp))

        SettingsSectionCard(title = "Board & Visuals", theme = theme) {
            SettingsToggleRow(
                icon = Icons.Filled.DarkMode,
                title = "Dark Mode",
                subtitle = "Switch between light & midnight tones",
                checked = settings.darkMode,
                onCheckedChange = onToggleDarkMode,
                theme = theme,
                testTag = "setting_dark_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.Brush,
                title = "Colourful Arrows",
                subtitle = if (settings.colorfulArrows) "Multi-color palette active" else "Classic monochrome arrows",
                checked = settings.colorfulArrows,
                onCheckedChange = onToggleColorfulArrows,
                theme = theme,
                testTag = "setting_colorful_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.ViewInAr,
                title = "3D Arrow Mode",
                subtitle = "Glossy tubes, prism heads & tilt parallax",
                checked = settings.mode3D,
                onCheckedChange = onToggle3DMode,
                theme = theme,
                testTag = "setting_3d_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.GridOn,
                title = "Show Grid Dots",
                subtitle = "Helpful cell dots inside the shape",
                checked = settings.showGrid,
                onCheckedChange = onToggleGrid,
                theme = theme,
                testTag = "setting_grid_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsToggleRow(
                icon = Icons.Filled.Speed,
                title = "Performance Mode",
                subtitle = "Reduces 3D shading for slower devices",
                checked = settings.performanceMode,
                onCheckedChange = onTogglePerformanceMode,
                theme = theme,
                testTag = "setting_perf_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsActionRow(
                icon = Icons.Filled.Palette,
                title = "Themes",
                subtitle = "Current: ${theme.name}",
                onClick = onOpenThemes,
                theme = theme,
                testTag = "setting_themes_button"
            )
        }

        Spacer(Modifier.height(12.dp))

        SettingsSectionCard(title = "Reminders & Privacy", theme = theme) {
            SettingsToggleRow(
                icon = Icons.Filled.NotificationsActive,
                title = "Daily 6:00 PM Reminder",
                subtitle = "Optional reminder for your daily hint gift",
                checked = settings.dailyReminderEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        DailyReminderScheduler.cancel(context)
                        onToggleDailyReminder(false)
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                DailyReminderScheduler.scheduleDaily6Pm(context)
                                onToggleDailyReminder(true)
                            } else {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            DailyReminderScheduler.scheduleDaily6Pm(context)
                            onToggleDailyReminder(true)
                        }
                    }
                },
                theme = theme,
                testTag = "setting_reminder_switch"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsActionRow(
                icon = Icons.Filled.Policy,
                title = "Privacy Policy",
                subtitle = "Offline storage & Unity Ads disclosure",
                onClick = { showPrivacyDialog = true },
                theme = theme,
                testTag = "setting_privacy_button"
            )
            HorizontalDivider(color = theme.surfaceVariant)
            SettingsActionRow(
                icon = Icons.Filled.DeleteForever,
                title = "Reset Progress",
                subtitle = "Clear levels, stars, and streak locally",
                onClick = { showResetConfirm = true },
                theme = theme,
                tint = GameTheme.ErrorRed,
                testTag = "setting_reset_button"
            )
        }

        Spacer(Modifier.height(12.dp))

        SettingsSectionCard(title = "App Updates", theme = theme) {
            val isChecking = updateState is AppUpdateUiState.Checking
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_check_updates_button")
                    .clickable(enabled = !isChecking) { onCheckForUpdates() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = "Check for Updates",
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Check for Updates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.onBackground
                        )
                        Text(
                            text = if (isChecking) {
                                "Checking for new version..."
                            } else {
                                "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.secondaryInk
                        )
                    }
                }
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = theme.accent
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy — Arrow Blast", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Arrow Blast stores your puzzle progress, stars, IQ score, and settings strictly on your device. " +
                        "We do not collect personal profiles, contacts, or location.\n\n" +
                        "Optional Rewarded Ads are provided by Unity Ads (Unity Technologies). If you choose to watch a rewarded ad, " +
                        "Unity Ads may process standard advertising device identifiers in accordance with Unity's Privacy Policy.\n\n" +
                        "Developer: Your Name\nContact: you@example.com"
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Progress?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This clears all completed levels, stars, streaks, and IQ score on this device. This cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress()
                        onShowMessage("Progress reset")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = GameTheme.ErrorRed)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    theme: GameTheme,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = theme.accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    theme: GameTheme,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = theme.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.onBackground
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.secondaryInk
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    theme: GameTheme,
    tint: Color = theme.accent,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (tint == GameTheme.ErrorRed) GameTheme.ErrorRed else theme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = theme.secondaryInk
            )
        }
    }
}
