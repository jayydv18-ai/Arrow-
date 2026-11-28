package com.yourname.arrowblast.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.update.AppUpdateUiState

@Composable
fun AppUpdateDialogHost(
    updateState: AppUpdateUiState,
    theme: GameTheme,
    onConfirmUpdate: (AppUpdateUiState.UpdateAvailable) -> Unit,
    onLater: () -> Unit,
    onCancelDownload: () -> Unit,
    onCompletePlayInstall: () -> Unit,
    onInstallApk: (String) -> Unit,
    onDismissMessage: () -> Unit
) {
    when (updateState) {
        is AppUpdateUiState.UpdateAvailable -> {
            AlertDialog(
                onDismissRequest = { if (!updateState.isMandatory) onLater() },
                properties = DialogProperties(
                    dismissOnBackPress = !updateState.isMandatory,
                    dismissOnClickOutside = !updateState.isMandatory
                ),
                containerColor = theme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "Update available",
                            tint = theme.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Update Available",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = theme.onBackground
                            )
                            Text(
                                text = "v${updateState.currentVersionName} → v${updateState.newVersionName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = theme.accent
                            )
                        }
                    }
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            color = theme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "What's New",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = theme.onBackground
                                )
                                Spacer(Modifier.height(6.dp))
                                updateState.whatsNew.forEach { bullet ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "• ",
                                            color = theme.accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = theme.onBackground
                                        )
                                    }
                                }
                            }
                        }

                        if (updateState.apkSizeBytes > 0L) {
                            Spacer(Modifier.height(8.dp))
                            val mb = updateState.apkSizeBytes / (1024f * 1024f)
                            Text(
                                text = "Download size: %.1f MB".format(mb),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.accent
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "Your unlocked levels, stars, high score, coins, and settings will remain safely preserved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.secondaryInk
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmUpdate(updateState) },
                        modifier = Modifier.testTag("update_popup_confirm_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Update Now",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                },
                dismissButton = {
                    if (!updateState.isMandatory) {
                        TextButton(
                            onClick = onLater,
                            modifier = Modifier.testTag("update_popup_later_button")
                        ) {
                            Text("Later")
                        }
                    }
                }
            )
        }

        is AppUpdateUiState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                containerColor = theme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "Downloading",
                            tint = theme.accent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Updating Arrow Blast",
                            fontWeight = FontWeight.Bold,
                            color = theme.onBackground
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_downloading_dialog")
                    ) {
                        Text(
                            text = updateState.statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.onBackground
                        )
                        Spacer(Modifier.height(12.dp))
                        val pct = updateState.progressPercent
                        if (pct != null) {
                            LinearProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = theme.accent
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = theme.accent
                            )
                        }
                        if (updateState.bytesDownloaded > 0L) {
                            Spacer(Modifier.height(6.dp))
                            val mbDown = updateState.bytesDownloaded / (1024f * 1024f)
                            val sizeLabel = if (updateState.totalBytes > 0L) {
                                val mbTot = updateState.totalBytes / (1024f * 1024f)
                                "%.1f / %.1f MB".format(mbDown, mbTot)
                            } else {
                                "%.1f MB downloaded".format(mbDown)
                            }
                            Text(
                                text = sizeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.secondaryInk
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancelDownload) {
                        Text("Cancel")
                    }
                }
            )
        }

        is AppUpdateUiState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = theme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = "Ready to install",
                            tint = Color(0xFF2E7D32)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Update Ready",
                            fontWeight = FontWeight.ExtraBold,
                            color = theme.onBackground
                        )
                    }
                },
                text = {
                    Text(
                        text = if (updateState.isPlayFlexible) {
                            "The new version has finished downloading. Restart Arrow Blast to apply the update while keeping all your progress."
                        } else {
                            "The update package has finished downloading. Tap Install to update over your existing app without uninstalling."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onBackground
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (updateState.isPlayFlexible) {
                                onCompletePlayInstall()
                            } else {
                                updateState.downloadedApkPath?.let(onInstallApk)
                            }
                        },
                        modifier = Modifier.testTag("update_install_now_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32),
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (updateState.isPlayFlexible) "Restart & Update" else "Install Now",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissMessage) {
                        Text("Later")
                    }
                }
            )
        }

        is AppUpdateUiState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismissMessage,
                containerColor = theme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Up to date",
                            tint = Color(0xFF2E7D32)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Up to Date",
                            fontWeight = FontWeight.Bold,
                            color = theme.onBackground
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "You are using the latest version.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.onBackground
                        )
                        Text(
                            text = "Arrow Blast v${updateState.currentVersionName} (Build ${updateState.currentVersionCode}) • ${updateState.channel.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.secondaryInk
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onDismissMessage,
                        modifier = Modifier.testTag("update_uptodate_ok_button")
                    ) {
                        Text("OK")
                    }
                }
            )
        }

        is AppUpdateUiState.PermissionRequired -> {
            AlertDialog(
                onDismissRequest = onDismissMessage,
                containerColor = theme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Permission required",
                            tint = theme.accent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Permission Required",
                            fontWeight = FontWeight.Bold,
                            color = theme.onBackground
                        )
                    }
                },
                text = {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onBackground
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmUpdate(updateState.pendingUpdate) },
                        modifier = Modifier.testTag("update_permission_grant_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Grant Permission", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissMessage) {
                        Text("Later")
                    }
                }
            )
        }

        is AppUpdateUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissMessage,
                containerColor = theme.surface,
                title = { Text("Update Notice", fontWeight = FontWeight.Bold, color = theme.onBackground) },
                text = { Text(updateState.message, color = theme.onBackground) },
                confirmButton = {
                    if (updateState.retryAction != null) {
                        Button(
                            onClick = { updateState.retryAction.invoke() },
                            modifier = Modifier.testTag("update_error_retry_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.accent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(
                            onClick = onDismissMessage,
                            modifier = Modifier.testTag("update_error_ok_button")
                        ) { Text("OK") }
                    }
                },
                dismissButton = {
                    if (updateState.retryAction != null) {
                        TextButton(onClick = onDismissMessage) { Text("Later") }
                    }
                }
            )
        }

        AppUpdateUiState.Idle,
        AppUpdateUiState.Checking -> Unit
    }
}
