package com.ksm.cloudpool.feature.settings

import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.PinSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ksm.cloudpool.core.designsystem.R as DsR
import com.ksm.cloudpool.core.designsystem.theme.previewAccentColor
import com.ksm.cloudpool.core.designsystem.theme.previewBackgroundColor
import com.ksm.cloudpool.domain.model.AlertPreferences
import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AppColorPalette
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

private enum class SettingsPage {
    HUB,
    APPEARANCE,
    BACKUP,
    ACCOUNTS,
    SECURITY,
    MAINTENANCE,
    UPDATES,
}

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
    onSelectColorPalette: (AppColorPalette) -> Unit = {},
    onSelectCardStyle: (AppCardStyle) -> Unit = {},
    onToggleHideInternalRecentFolders: (Boolean) -> Unit = {},
    onToggleWifiOnlyBackup: (Boolean) -> Unit,
    onToggleSkipVideosOnMobileData: (Boolean) -> Unit = {},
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
    var currentPage by remember { mutableStateOf(SettingsPage.HUB) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pendingPinVerificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = currentPage != SettingsPage.HUB) {
        currentPage = SettingsPage.HUB
    }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()) }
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

    Column(modifier = modifier.fillMaxSize()) {
        if (currentPage == SettingsPage.HUB) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = stringResource(DsR.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(DsR.string.settings_cat_appearance),
                        subtitle = "${preferences.colorPalette.displayName} · ${preferences.themeMode.name} · ${languageLabel(currentLanguageTag)}",
                        onClick = { currentPage = SettingsPage.APPEARANCE },
                    )
                }
                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.Backup,
                        title = stringResource(DsR.string.settings_cat_backup),
                        subtitle = "Auto: ${backupPreferences.autoBackupSchedule.label} · ${if (backupPreferences.wifiOnly) "Wi-Fi only" else "Wi-Fi + mobile"}",
                        onClick = { currentPage = SettingsPage.BACKUP },
                    )
                }
                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.CloudQueue,
                        title = stringResource(DsR.string.settings_cat_accounts),
                        subtitle = "$connectedAccountCount Drive(s) · Alert below ${ByteFormat.format(alertPreferences.lowQuotaThresholdBytes)}",
                        onClick = { currentPage = SettingsPage.ACCOUNTS },
                    )
                }
                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.Security,
                        title = stringResource(DsR.string.settings_cat_security),
                        subtitle = if (appLockPreferences.isEnabled) "App Lock ON · Vault ready" else "App Lock OFF · Encrypted Vault",
                        onClick = { currentPage = SettingsPage.SECURITY },
                    )
                }
                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.CleaningServices,
                        title = stringResource(DsR.string.settings_cat_maintenance),
                        subtitle = "Cache: ${ByteFormat.format(cacheSizeBytes)} · Privacy & filters",
                        onClick = { currentPage = SettingsPage.MAINTENANCE },
                    )
                }
                item {
                    SettingsCategoryCard(
                        icon = Icons.Rounded.SystemUpdate,
                        title = stringResource(DsR.string.settings_cat_updates),
                        subtitle = "CloudPool v$appVersionName · ${if (updatePreferences.autoCheckEnabled) "Daily check ON" else "Manual check"}",
                        onClick = { currentPage = SettingsPage.UPDATES },
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    item {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        } else {
            val pageTitle = when (currentPage) {
                SettingsPage.APPEARANCE -> stringResource(DsR.string.settings_cat_appearance)
                SettingsPage.BACKUP -> stringResource(DsR.string.settings_cat_backup)
                SettingsPage.ACCOUNTS -> stringResource(DsR.string.settings_cat_accounts)
                SettingsPage.SECURITY -> stringResource(DsR.string.settings_cat_security)
                SettingsPage.MAINTENANCE -> stringResource(DsR.string.settings_cat_maintenance)
                SettingsPage.UPDATES -> stringResource(DsR.string.settings_cat_updates)
                SettingsPage.HUB -> ""
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { currentPage = SettingsPage.HUB }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = pageTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (currentPage) {
                    SettingsPage.APPEARANCE -> {
                        item { SectionLabel(stringResource(DsR.string.settings_color_palette)) }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AppColorPalette.entries) { palette ->
                                    val selected = preferences.colorPalette == palette
                                    Surface(
                                        modifier = Modifier
                                            .width(136.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onSelectColorPalette(palette) }
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(16.dp),
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(previewAccentColor(palette)),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(previewBackgroundColor(palette))
                                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = palette.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = palette.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item { SectionLabel(stringResource(DsR.string.settings_theme_mode)) }
                        item {
                            SettingsCard {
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
                                    description = "Soft dark palette",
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

                        item { SectionLabel(stringResource(DsR.string.settings_card_style)) }
                        item {
                            SettingsCard {
                                AppCardStyle.entries.forEach { style ->
                                    ThemeOptionRow(
                                        label = style.displayName,
                                        description = style.subtitle,
                                        selected = preferences.cardStyle == style,
                                        onClick = { onSelectCardStyle(style) },
                                    )
                                }
                            }
                        }

                        item {
                            SettingsCard {
                                SettingsToggleRow(
                                    title = stringResource(DsR.string.settings_dynamic_color),
                                    description = when {
                                        !supportsDynamicColor -> "Requires Android 12 or newer"
                                        preferences.colorPalette != AppColorPalette.CLASSIC -> "Switch palette to Classic to use wallpaper colors"
                                        else -> "Use Material 3 wallpaper colors"
                                    },
                                    checked = supportsDynamicColor && preferences.useDynamicColor,
                                    enabled = supportsDynamicColor && preferences.colorPalette == AppColorPalette.CLASSIC,
                                    onCheckedChange = onToggleDynamicColor,
                                )
                            }
                        }

                        item { SectionLabel(stringResource(DsR.string.settings_language)) }
                        item {
                            SettingsCard {
                                val languages = listOf(
                                    "" to "System default",
                                    "en" to "English",
                                    "pa" to "ਪੰਜਾਬੀ (Punjabi)",
                                    "hi" to "हिन्दी (Hindi)",
                                )
                                languages.forEach { (tag, label) ->
                                    ThemeOptionRow(
                                        label = label,
                                        description = if (tag.isEmpty()) "Match Android language setting" else "Instant switch (no blink)",
                                        selected = currentLanguageTag == tag ||
                                            (tag.isNotEmpty() && currentLanguageTag.startsWith("$tag-")),
                                        onClick = { onSelectLanguage(tag) },
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.BACKUP -> {
                        item {
                            SettingsCard {
                                SettingsToggleRow(
                                    title = "Wi-Fi-only backup default",
                                    description = if (backupPreferences.wifiOnly) {
                                        "Waits for Wi-Fi (tap OFF to allow Mobile Data)"
                                    } else {
                                        "Allows both Wi-Fi & Mobile Data backups"
                                    },
                                    checked = backupPreferences.wifiOnly,
                                    onCheckedChange = onToggleWifiOnlyBackup,
                                )
                                SettingsToggleRow(
                                    title = "Skip videos on Mobile Data",
                                    description = "Upload photos/docs on 4G/5G without burning your pack on big videos",
                                    checked = backupPreferences.skipVideosOnMobileData,
                                    onCheckedChange = onToggleSkipVideosOnMobileData,
                                )
                                SettingsToggleRow(
                                    title = "Require charging (scheduled)",
                                    description = "Run automatic backup while plugged in (battery-not-low always on)",
                                    checked = backupPreferences.requireCharging,
                                    onCheckedChange = onToggleRequireCharging,
                                )
                            }
                        }
                        item { SectionLabel("Scheduled Auto-Backup") }
                        item {
                            SettingsCard {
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
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                        item {
                            SettingsCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenBackupFolders)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                ) {
                                    Text("Selective backup folders", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Include/exclude Camera, Screenshots, WhatsApp, Downloads, or custom SAF folders",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.ACCOUNTS -> {
                        item {
                            SettingsCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenAccounts)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                ) {
                                    Text("Manage Google Drive accounts", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "$connectedAccountCount account(s) connected",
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
                                    Text("Run background sync now", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Refreshes Drive quotas and incremental Changes API index",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item { SectionLabel("Low-space alert threshold") }
                        item {
                            SettingsCard {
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
                        }
                    }

                    SettingsPage.SECURITY -> {
                        item {
                            SettingsCard {
                                SettingsToggleRow(
                                    title = "App Lock (Biometric + PIN)",
                                    description = "Uses Fingerprint/Face with PBKDF2-hashed PIN fallback",
                                    checked = appLockPreferences.isEnabled,
                                    onCheckedChange = { enable ->
                                        when {
                                            enable && !appLockPreferences.hasPinConfigured -> {
                                                showPinDialog = true
                                            }
                                            !enable && appLockPreferences.hasPinConfigured -> {
                                                pendingPinVerificationAction = { onToggleAppLock(false) }
                                            }
                                            else -> {
                                                onToggleAppLock(enable)
                                            }
                                        }
                                    },
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (appLockPreferences.hasPinConfigured) {
                                                pendingPinVerificationAction = { showPinDialog = true }
                                            } else {
                                                showPinDialog = true
                                            }
                                        }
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
                            }
                        }
                        if (appLockPreferences.isEnabled) {
                            item { SectionLabel("Lock timeout") }
                            item {
                                SettingsCard {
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
                            }
                            item { SectionLabel("Lock scope") }
                            item {
                                SettingsCard {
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
                        }
                        item {
                            SettingsCard {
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

                    SettingsPage.MAINTENANCE -> {
                        item {
                            SettingsCard {
                                SettingsToggleRow(
                                    title = stringResource(DsR.string.settings_hide_internal_recent),
                                    description = stringResource(DsR.string.settings_hide_internal_recent_sub),
                                    checked = preferences.hideInternalRecentFolders,
                                    onCheckedChange = onToggleHideInternalRecentFolders,
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onClearCache)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                ) {
                                    Text("Clear thumbnail & temp cache", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Currently using ${ByteFormat.format(cacheSizeBytes)} · safe, keeps all accounts & receipts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Direct on-device privacy", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "CloudPool connects directly to Google Drive via Play Services Identity Authorization. There is no backend server, no .env secret, and OAuth access tokens stay in memory only.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Disconnecting an account clears only local cache, index, and receipts. Your Google Drive files are never deleted.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.UPDATES -> {
                        val lastCheckedLabel = if (updatePreferences.lastCheckedAtMillis > 0L) {
                            dateFmt.format(Date(updatePreferences.lastCheckedAtMillis))
                        } else {
                            "Never"
                        }
                        item {
                            SettingsCard {
                                SettingsToggleRow(
                                    title = "Check for updates daily",
                                    description = "Queries public GitHub Releases at most once per day (no tracking)",
                                    checked = updatePreferences.autoCheckEnabled,
                                    onCheckedChange = onToggleAutoUpdateCheck,
                                )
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
                        item {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("CloudPool v$appVersionName", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Package: com.ksm.cloudpool · Apache-2.0 License",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.HUB -> Unit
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
                    pinError?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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

    pendingPinVerificationAction?.let { onVerified ->
        var currentPinInput by remember { mutableStateOf("") }
        var verifyError by remember { mutableStateOf<String?>(null) }
        var verifying by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!verifying) pendingPinVerificationAction = null },
            title = { Text("Verify Current PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your current App Lock PIN to continue.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = currentPinInput,
                        onValueChange = { currentPinInput = it.filter(Char::isDigit).take(8); verifyError = null },
                        label = { Text("Current PIN") },
                        singleLine = true,
                        enabled = !verifying,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    verifyError?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = currentPinInput.length >= 4 && !verifying,
                    onClick = {
                        val candidate = currentPinInput
                        verifying = true
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                PinSecurity.verifyPin(candidate, appLockPreferences.pinHash)
                            }
                            verifying = false
                            if (ok) {
                                pendingPinVerificationAction = null
                                onVerified()
                            } else {
                                verifyError = "Incorrect PIN."
                            }
                        }
                    },
                ) {
                    Text(if (verifying) "Checking…" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(enabled = !verifying, onClick = { pendingPinVerificationAction = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun languageLabel(tag: String): String = when {
    tag.startsWith("pa") -> "ਪੰਜਾਬੀ"
    tag.startsWith("hi") -> "हिन्दी"
    tag.startsWith("en") -> "English"
    else -> "System"
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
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
