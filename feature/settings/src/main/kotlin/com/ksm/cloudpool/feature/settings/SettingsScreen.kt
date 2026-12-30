package com.ksm.cloudpool.feature.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.domain.model.AlertPreferences
import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import com.ksm.cloudpool.domain.model.ThemePreferences
import com.ksm.cloudpool.domain.model.UpdatePreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: ThemePreferences,
    backupPreferences: BackupPreferences,
    connectedAccountCount: Int,
    cacheSizeBytes: Long,
    statusMessage: String?,
    appVersionName: String,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleWifiOnlyBackup: (Boolean) -> Unit,
    onToggleRequireCharging: (Boolean) -> Unit = {},
    onSelectAutoBackupSchedule: (AutoBackupSchedule) -> Unit = {},
    onOpenBackupFolders: () -> Unit = {},
    alertPreferences: AlertPreferences = AlertPreferences(),
    onSelectLowQuotaThreshold: (Long) -> Unit = {},
    appLockPreferences: AppLockPreferences = AppLockPreferences(),
    currentLanguageTag: String = "",
    onSelectLanguage: (String) -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    onSetPin: (String) -> Unit = {},
    onSelectLockTimeout: (LockTimeout) -> Unit = {},
    onSelectLockScope: (LockScope) -> Unit = {},
    onOpenVault: () -> Unit = {},
    updatePreferences: UpdatePreferences = UpdatePreferences(),
    isCheckingUpdates: Boolean = false,
    updateStatusMessage: String? = null,
    onToggleAutoUpdateCheck: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenAccounts: () -> Unit,
    onClearCache: () -> Unit,
    onTriggerSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPinDialog by remember { mutableStateOf(false) }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dateFmt = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
    val lastAutoLabel = if (backupPreferences.lastAutoBackupAt > 0L) {
        dateFmt.format(Date(backupPreferences.lastAutoBackupAt))
    } else {
        "Never"
    }
    val nextAutoLabel = when {
        backupPreferences.autoBackupSchedule == AutoBackupSchedule.OFF -> "Disabled"
        backupPreferences.nextAutoBackupAt > 0L -> dateFmt.format(Date(backupPreferences.nextAutoBackupAt))
        else -> "Scheduled (${backupPreferences.autoBackupSchedule.label})"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    ThemeOptionRow(
                        label = "System default",
                        description = "Follow device light or dark theme",
                        selected = preferences.themeMode == AppThemeMode.SYSTEM,
                        onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                    )
                    ThemeOptionRow(
                        label = "Light",
                        description = "Bright surfaces with crisp contrast",
                        selected = preferences.themeMode == AppThemeMode.LIGHT,
                        onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                    )
                    ThemeOptionRow(
                        label = "Dark",
                        description = "Soft dark slate palette",
                        selected = preferences.themeMode == AppThemeMode.DARK,
                        onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                    )
                    ThemeOptionRow(
                        label = "AMOLED Black",
                        description = "Pure #000000 surfaces for OLED displays",
                        selected = preferences.themeMode == AppThemeMode.AMOLED,
                        onClick = { onSelectThemeMode(AppThemeMode.AMOLED) },
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = supportsDynamicColor) {
                            onToggleDynamicColor(!preferences.useDynamicColor)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dynamic colors",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (supportsDynamicColor) {
                                "Use Material 3 wallpaper colors"
                            } else {
                                "Requires Android 12 or newer"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = supportsDynamicColor && preferences.useDynamicColor,
                        onCheckedChange = onToggleDynamicColor,
                        enabled = supportsDynamicColor,
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Language",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    val languages = listOf(
                        "" to "System default",
                        "en" to "English",
                        "pa" to "ਪੰਜਾਬੀ (Punjabi)",
                        "hi" to "हिन्दी (Hindi)",
                    )
                    languages.forEach { (tag, label) ->
                        ThemeOptionRow(
                            label = label,
                            description = if (tag.isEmpty()) "Match Android language setting" else "Use $label across CloudPool",
                            selected = currentLanguageTag == tag ||
                                (tag.isNotEmpty() && currentLanguageTag.startsWith("$tag-")),
                            onClick = { onSelectLanguage(tag) },
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Backup & Accounts",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleWifiOnlyBackup(!backupPreferences.wifiOnly) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wi-Fi-only backup default",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Avoid mobile data during pooled phone backups",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = backupPreferences.wifiOnly,
                            onCheckedChange = onToggleWifiOnlyBackup,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleRequireCharging(!backupPreferences.requireCharging) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Require charging (scheduled)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Run automatic backup while plugged in (battery-not-low always on)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = backupPreferences.requireCharging,
                            onCheckedChange = onToggleRequireCharging,
                        )
                    }

                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "Scheduled Auto-Backup",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        AutoBackupSchedule.entries.forEach { schedule ->
                            ThemeOptionRow(
                                label = schedule.label,
                                description = when (schedule) {
                                    AutoBackupSchedule.OFF -> "Manual backup only"
                                    AutoBackupSchedule.DAILY -> "Once every 24 hours on eligible network"
                                    AutoBackupSchedule.WEEKLY -> "Once every 7 days on eligible network"
                                },
                                selected = backupPreferences.autoBackupSchedule == schedule,
                                onClick = { onSelectAutoBackupSchedule(schedule) },
                            )
                        }
                        Text(
                            text = "Last auto-backup: $lastAutoLabel · Next: $nextAutoLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenBackupFolders)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "Selective backup folders",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Include/exclude Camera, Screenshots, WhatsApp, Downloads, or custom SAF folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "Low-space alert threshold",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        val options = listOf(
                            512L * 1024L * 1024L to "512 MB",
                            1024L * 1024L * 1024L to "1 GB (default)",
                            2L * 1024L * 1024L * 1024L to "2 GB",
                            5L * 1024L * 1024L * 1024L to "5 GB",
                        )
                        options.forEach { (bytes, label) ->
                            ThemeOptionRow(
                                label = label,
                                description = "Notify & badge Drives tab below $label free",
                                selected = alertPreferences.lowQuotaThresholdBytes == bytes,
                                onClick = { onSelectLowQuotaThreshold(bytes) },
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAccounts)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "Account management",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "$connectedAccountCount Google Drive account${if (connectedAccountCount == 1) "" else "s"} connected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Privacy & Security",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!appLockPreferences.isEnabled && !appLockPreferences.hasPinConfigured) {
                                    showPinDialog = true
                                } else {
                                    onToggleAppLock(!appLockPreferences.isEnabled)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Lock (Biometric + PIN)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Uses Fingerprint/Face with PBKDF2-hashed PIN fallback",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = appLockPreferences.isEnabled,
                            onCheckedChange = { enable ->
                                if (enable && !appLockPreferences.hasPinConfigured) {
                                    showPinDialog = true
                                } else {
                                    onToggleAppLock(enable)
                                }
                            },
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPinDialog = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = if (appLockPreferences.hasPinConfigured) "Change PIN" else "Set fallback PIN",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Stored strictly as salted PBKDF2 hash (never plaintext)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (appLockPreferences.isEnabled) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "Lock timeout",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            LockTimeout.entries.forEach { timeout ->
                                ThemeOptionRow(
                                    label = timeout.label,
                                    description = if (timeout.relockOnBackground) {
                                        "Re-lock when leaving the app"
                                    } else {
                                        "Re-lock after ${timeout.label} in background"
                                    },
                                    selected = appLockPreferences.timeout == timeout,
                                    onClick = { onSelectLockTimeout(timeout) },
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "Lock scope",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            LockScope.entries.forEach { scope ->
                                ThemeOptionRow(
                                    label = scope.label,
                                    description = if (scope == LockScope.WHOLE_APP) {
                                        "Protect all screens"
                                    } else {
                                        "Protect Drives & Encrypted Vault tabs only"
                                    },
                                    selected = appLockPreferences.scope == scope,
                                    onClick = { onSelectLockScope(scope) },
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenVault)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("Private Encrypted Vault", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Client-side AES-256-GCM storage under CloudPool Backup/Vault/",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Storage & Maintenance",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onClearCache)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "Clear thumbnail & temp cache",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Currently using ${ByteFormat.format(cacheSizeBytes)} · safe, keeps all accounts & receipts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onTriggerSync)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "Run background sync now",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Refreshes Drive quotas and incremental Changes API index",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            item {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Updates",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            val lastCheckedLabel = if (updatePreferences.lastCheckedAtMillis > 0L) {
                dateFmt.format(Date(updatePreferences.lastCheckedAtMillis))
            } else {
                "Never"
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleAutoUpdateCheck(!updatePreferences.autoCheckEnabled) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Check for updates daily",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Queries public GitHub Releases at most once per day (no tracking)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = updatePreferences.autoCheckEnabled,
                            onCheckedChange = onToggleAutoUpdateCheck,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCheckingUpdates, onClick = onCheckForUpdates)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = if (isCheckingUpdates) "Checking for updates…" else "Check for Updates",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Current: v$appVersionName · Last checked: $lastCheckedLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!updateStatusMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = updateStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Privacy & About",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Direct on-device privacy",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "CloudPool connects directly to Google Drive via Play Services Identity Authorization. There is no backend server, no .env secret, and OAuth access tokens are kept in memory only (never saved to disk).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Disconnecting an account clears only local cache, index, and receipts. Your Google Drive files are never deleted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CloudPool v$appVersionName · com.ksm.cloudpool",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (appLockPreferences.hasPinConfigured) "Change PIN" else "Set fallback PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(8); pinError = null },
                        label = { Text("New PIN (4–8 digits)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter(Char::isDigit).take(8); pinError = null },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    if (!pinError.isNullOrBlank()) {
                        Text(pinError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        newPin.length < 4 -> pinError = "Enter at least 4 digits."
                        newPin != confirmPin -> pinError = "PINs do not match."
                        else -> {
                            onSetPin(newPin)
                            showPinDialog = false
                        }
                    }
                }) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ThemeOptionRow(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
