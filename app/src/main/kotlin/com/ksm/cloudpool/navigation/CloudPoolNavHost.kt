package com.ksm.cloudpool.navigation

import android.Manifest
import android.accounts.Account
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.FragmentActivity
import com.ksm.cloudpool.R
import com.ksm.cloudpool.widget.CloudPoolWidgetUpdater
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ksm.cloudpool.BuildConfig
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.data.auth.GoogleAuthOutcome
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.di.AppContainer
import com.ksm.cloudpool.domain.model.CleanerMediaItem
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.FreeUpCandidate
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.TransferStatus
import com.ksm.cloudpool.feature.backup.BackupFoldersScreen
import com.ksm.cloudpool.feature.backup.BackupHealthScreen
import com.ksm.cloudpool.feature.backup.BackupScreen
import com.ksm.cloudpool.feature.backup.CleanerScreen
import com.ksm.cloudpool.feature.backup.CleanerTab
import com.ksm.cloudpool.feature.backup.FreeUpSpaceScreen
import com.ksm.cloudpool.feature.backup.VaultScreen
import com.ksm.cloudpool.feature.drives.DrivesScreen
import com.ksm.cloudpool.feature.drives.GlobalSearchScreen
import com.ksm.cloudpool.feature.drives.LargeFilesScreen
import com.ksm.cloudpool.feature.files.FilesScreen
import com.ksm.cloudpool.feature.gallery.GalleryMediaItem
import com.ksm.cloudpool.feature.gallery.GalleryScreen
import com.ksm.cloudpool.feature.gallery.GalleryTab
import com.ksm.cloudpool.feature.home.HomeScreen
import com.ksm.cloudpool.feature.login.LoginScreen
import com.ksm.cloudpool.feature.login.LoginUiState
import com.ksm.cloudpool.feature.player.MediaPlayerScreen
import com.ksm.cloudpool.feature.settings.AppLockScreen
import com.ksm.cloudpool.feature.settings.SettingsScreen
import com.ksm.cloudpool.feature.transfers.TransfersScreen
import com.ksm.cloudpool.ui.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun CloudPoolNavHost(
    activity: FragmentActivity,
    container: AppContainer,
    viewModel: MainViewModel,
    startOnHome: Boolean,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val activeAccount by viewModel.activeAccount.collectAsStateWithLifecycle()
    val poolSummary by viewModel.poolSummary.collectAsStateWithLifecycle()
    val backupSummary by viewModel.backupSummary.collectAsStateWithLifecycle()
    val backupPreferences by viewModel.backupPreferences.collectAsStateWithLifecycle()
    val backupReceipts by viewModel.backupReceipts.collectAsStateWithLifecycle()
    val backupProgress by viewModel.backupProgress.collectAsStateWithLifecycle()
    val detectedFolders by viewModel.detectedFolders.collectAsStateWithLifecycle()
    val freeUpCandidates by viewModel.freeUpCandidates.collectAsStateWithLifecycle()
    val freeUpStatusMessage by viewModel.freeUpStatusMessage.collectAsStateWithLifecycle()
    val alertPreferences by viewModel.alertPreferences.collectAsStateWithLifecycle()
    val accountAlertCount by viewModel.accountAlertCount.collectAsStateWithLifecycle()
    val indexStatusMessage by viewModel.indexStatusMessage.collectAsStateWithLifecycle()
    val exactDuplicateGroups by viewModel.exactDuplicateGroups.collectAsStateWithLifecycle()
    val similarDuplicateGroups by viewModel.similarDuplicateGroups.collectAsStateWithLifecycle()
    val isScanningDuplicates by viewModel.isScanningDuplicates.collectAsStateWithLifecycle()
    val cleanerStatusMessage by viewModel.cleanerStatusMessage.collectAsStateWithLifecycle()
    val appLockPreferences by viewModel.appLockPreferences.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val isVaultBusy by viewModel.isVaultBusy.collectAsStateWithLifecycle()
    val vaultStatusMessage by viewModel.vaultStatusMessage.collectAsStateWithLifecycle()
    val generatedRecoveryKey by viewModel.generatedRecoveryKey.collectAsStateWithLifecycle()
    val updatePreferences by viewModel.updatePreferences.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val isCheckingUpdates by viewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val updateStatusMessage by viewModel.updateStatusMessage.collectAsStateWithLifecycle()
    val homePhotoHighlights by viewModel.homePhotoHighlights.collectAsStateWithLifecycle()
    val unifiedSearchEntries by viewModel.unifiedSearchEntries.collectAsStateWithLifecycle()
    val largeFileSuggestions by viewModel.largeFileSuggestions.collectAsStateWithLifecycle()
    val isRebalancing by viewModel.isRebalancing.collectAsStateWithLifecycle()
    val rebalanceStatusMessage by viewModel.rebalanceStatusMessage.collectAsStateWithLifecycle()
    val backupHealthReport by viewModel.backupHealthReport.collectAsStateWithLifecycle()
    val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val healthStatusMessage by viewModel.healthStatusMessage.collectAsStateWithLifecycle()
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val safTreeUri by viewModel.safTreeUri.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val settingsStatusMessage by viewModel.settingsStatusMessage.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentFiles.collectAsStateWithLifecycle()
    val displayedFiles by viewModel.displayedFiles.collectAsStateWithLifecycle()
    val foldersForMove by viewModel.foldersForMove.collectAsStateWithLifecycle()
    val filesViewMode by viewModel.filesViewMode.collectAsStateWithLifecycle()
    val breadcrumbs by viewModel.breadcrumbs.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedAccountFilter by viewModel.selectedAccountFilter.collectAsStateWithLifecycle()
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
    val isAuthorizing by viewModel.isAuthorizing.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val driveStatusMessage by viewModel.driveStatusMessage.collectAsStateWithLifecycle()

    var galleryTab by remember { mutableStateOf(GalleryTab.ALL) }
    var galleryAccountFilter by remember { mutableStateOf<String?>(null) }
    val currentLanguageTag = themePreferences.languageTag
    var actionTargetFile by remember { mutableStateOf<DriveFile?>(null) }
    var showAlertsDialog by remember { mutableStateOf(false) }
    var showMobileDataPrompt by remember { mutableStateOf(false) }
    var pendingAccount by remember { mutableStateOf<Account?>(null) }
    var navigateHomeAfterAuth by remember { mutableStateOf(false) }
    var pendingDownloadFile by remember { mutableStateOf<DriveFile?>(null) }
    var pendingFreeUpItems by remember { mutableStateOf<List<FreeUpCandidate>>(emptyList()) }
    var pendingCleanerItems by remember { mutableStateOf<List<CleanerMediaItem>>(emptyList()) }
    var activeCleanerTab by remember { mutableStateOf(CleanerTab.EXACT) }

    val navigateToHome: () -> Unit = {
        navController.navigate(HomeRoute) {
            popUpTo(LoginRoute) { inclusive = true }
            launchSingleTop = true
        }
    }

    val handleAuthOutcome: (GoogleAuthOutcome) -> Unit = { outcome ->
        when (outcome) {
            is GoogleAuthOutcome.Authorized -> {
                val shouldNavigateHome = navigateHomeAfterAuth
                navigateHomeAfterAuth = false
                pendingAccount = null
                viewModel.onAuthorizedTokenReceived(
                    emailHint = outcome.account?.name,
                    accessToken = outcome.accessToken,
                    onSuccess = {
                        if (shouldNavigateHome) {
                            navigateToHome()
                        }
                    },
                )
            }

            is GoogleAuthOutcome.NeedsResolution -> Unit

            is GoogleAuthOutcome.Failure -> {
                navigateHomeAfterAuth = false
                pendingAccount = null
                viewModel.setAuthError(outcome.message)
            }
        }
    }

    val authResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val outcome = container.authClient.parseResolutionResult(
                activity = activity,
                data = result.data,
                expectedAccount = pendingAccount,
            )
            handleAuthOutcome(outcome)
        } else {
            navigateHomeAfterAuth = false
            pendingAccount = null
            viewModel.setAuthError("Google sign-in was cancelled.")
        }
    }

    val startAuthorization: (Account?, Boolean) -> Unit = { account, goHomeOnSuccess ->
        pendingAccount = account
        navigateHomeAfterAuth = goHomeOnSuccess
        viewModel.setAuthorizing(true)
        scope.launch {
            when (val outcome = container.authClient.authorize(activity, account)) {
                is GoogleAuthOutcome.NeedsResolution -> {
                    val intentSenderRequest = IntentSenderRequest.Builder(outcome.pendingIntent).build()
                    authResolutionLauncher.launch(intentSenderRequest)
                }

                else -> handleAuthOutcome(outcome)
            }
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val chosenAccount = container.authClient.extractAccountFromPickerResult(result.data)
            if (chosenAccount != null) {
                startAuthorization(chosenAccount, false)
            } else {
                viewModel.setAuthError("No Google account was returned by the picker.")
            }
        } else {
            viewModel.setAuthorizing(false)
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.uploadFile(context, uri)
        }
    }

    val vaultUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.encryptAndUploadVaultFile(context, uri)
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { destinationUri ->
        val file = pendingDownloadFile
        pendingDownloadFile = null
        if (file != null && destinationUri != null) {
            viewModel.downloadFile(context, file, destinationUri)
        }
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.setSafTreeUri(context, treeUri)
        }
    }

    val backupSafFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addCustomBackupSafFolder(context, treeUri)
        }
    }

    val freeUpDeleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val items = pendingFreeUpItems
        pendingFreeUpItems = emptyList()
        if (result.resultCode == Activity.RESULT_OK) {
            val bytesFreed = items.sumOf { it.sizeBytes }
            viewModel.setFreeUpStatus(
                "Freed ${com.ksm.cloudpool.core.common.ByteFormat.format(bytesFreed)} (${items.size} local copies removed; Drive untouched).",
            )
            viewModel.refreshFreeUpCandidates(context)
            viewModel.refreshGallery(context)
        } else {
            viewModel.setFreeUpStatus("Local removal cancelled.")
        }
    }

    val executeFreeUpSpace: (List<FreeUpCandidate>) -> Unit = { items ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mediaUris = items.mapNotNull { item ->
                val uri = Uri.parse(item.localUri)
                if (uri.authority == MediaStore.AUTHORITY) uri else null
            }
            if (mediaUris.isNotEmpty()) {
                pendingFreeUpItems = items
                runCatching {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, mediaUris)
                    freeUpDeleteRequestLauncher.launch(IntentSenderRequest.Builder(pi).build())
                }.onFailure {
                    pendingFreeUpItems = emptyList()
                    viewModel.deleteLegacyLocalCopies(context, items)
                }
            } else {
                viewModel.deleteLegacyLocalCopies(context, items)
            }
        } else {
            viewModel.deleteLegacyLocalCopies(context, items)
        }
    }

    val cleanerDeleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val items = pendingCleanerItems
        pendingCleanerItems = emptyList()
        if (result.resultCode == Activity.RESULT_OK) {
            val saved = items.sumOf { it.sizeBytes }
            viewModel.setCleanerStatus(
                "Moved ${items.size} duplicate(s) to Trash (${com.ksm.cloudpool.core.common.ByteFormat.format(saved)} saved).",
            )
            viewModel.scanDuplicates(context, activeCleanerTab)
            viewModel.refreshGallery(context)
        } else {
            viewModel.setCleanerStatus("Duplicate cleanup cancelled.")
        }
    }

    val executeCleanerDelete: (List<CleanerMediaItem>) -> Unit = { items ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mediaUris = items.mapNotNull { item ->
                val uri = Uri.parse(item.uri)
                if (uri.authority == MediaStore.AUTHORITY) uri else null
            }
            if (mediaUris.isNotEmpty()) {
                pendingCleanerItems = items
                runCatching {
                    val pi = MediaStore.createTrashRequest(context.contentResolver, mediaUris, true)
                    cleanerDeleteRequestLauncher.launch(IntentSenderRequest.Builder(pi).build())
                }.onFailure {
                    pendingCleanerItems = emptyList()
                    viewModel.deleteCleanerItemsLegacy(context, items, activeCleanerTab)
                }
            } else {
                viewModel.deleteCleanerItemsLegacy(context, items, activeCleanerTab)
            }
        } else {
            viewModel.deleteCleanerItemsLegacy(context, items, activeCleanerTab)
        }
    }

    val backupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val hasVisualAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            grants[Manifest.permission.READ_MEDIA_IMAGES] == true ||
                grants[Manifest.permission.READ_MEDIA_VIDEO] == true ||
                grants[Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] == true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            grants[Manifest.permission.READ_MEDIA_IMAGES] == true ||
                grants[Manifest.permission.READ_MEDIA_VIDEO] == true
        } else {
            grants[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        val hasAudio = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            grants[Manifest.permission.READ_MEDIA_AUDIO] == true
        if (hasVisualAccess || hasAudio) {
            viewModel.startPooledBackup(context)
            viewModel.refreshGallery(context)
        } else {
            viewModel.setAuthError(null)
            android.widget.Toast.makeText(
                context,
                "Grant photo/video permission to start phone backup.",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    val galleryPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val allowed = grants.values.any { it }
        if (allowed) {
            viewModel.refreshGallery(context)
        } else {
            android.widget.Toast.makeText(
                context,
                "Media permission denied — showing Drive media only.",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.observeBackupWorker(context)
        viewModel.refreshGallery(context)
        viewModel.refreshCacheSize(context)
        CloudPoolWidgetUpdater.refresh(context)
        viewModel.checkForUpdates(manual = false)
    }

    val mediaPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
    }

    val requestBackupAndStart: () -> Unit = {
        val missing = mediaPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            val onUnmetered = com.ksm.cloudpool.data.worker.BackupScheduler.isOnUnmeteredNetwork(context)
            if (backupPreferences.wifiOnly && !onUnmetered) {
                showMobileDataPrompt = true
            } else {
                viewModel.startPooledBackup(context)
            }
        } else {
            backupPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val refreshGalleryWithPermission: () -> Unit = {
        val missing = mediaPermissions.filter {
            it != Manifest.permission.POST_NOTIFICATIONS &&
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            viewModel.refreshGallery(context)
        } else {
            galleryPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val launchAccountPicker: (String?) -> Unit = { preselectedEmail ->
        viewModel.setAuthError(null)
        val pickerIntent = container.authClient.createAccountPickerIntent(preselectedEmail)
        accountPickerLauncher.launch(pickerIntent)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val onSensitiveDestination =
        currentDestination?.hasRoute(DrivesRoute::class) == true ||
            currentDestination?.hasRoute(VaultRoute::class) == true ||
            currentDestination?.hasRoute(SettingsRoute::class) == true ||
            currentDestination?.hasRoute(FilesRoute::class) == true ||
            currentDestination?.hasRoute(GlobalSearchRoute::class) == true ||
            currentDestination?.hasRoute(LargeFilesRoute::class) == true ||
            (currentDestination?.hasRoute(PlayerRoute::class) == true &&
                runCatching {
                    val route = navBackStackEntry?.toRoute<PlayerRoute>()
                    route != null && (!route.isLocal || route.localUri?.contains("vault_decrypted_temp") == true)
                }.getOrDefault(false))
    val shouldShowLockOverlay = appLockPreferences.isEnabled && isAppLocked &&
        (appLockPreferences.scope == LockScope.WHOLE_APP || onSensitiveDestination)

    if (shouldShowLockOverlay) {
        AppLockScreen(
            activity = activity,
            pinHash = appLockPreferences.pinHash,
            subtitle = if (appLockPreferences.scope == LockScope.WHOLE_APP) {
                "Unlock CloudPool to continue"
            } else {
                "Unlock to access Drives, Settings & Vault"
            },
            initialFailedAttempts = appLockPreferences.pinFailedAttempts,
            initialLockedUntilMillis = appLockPreferences.pinLockedUntilMillis,
            onAttemptStateChanged = viewModel::updatePinAttemptState,
            onResetPin = viewModel::setAppLockPin,
            onUnlocked = viewModel::unlockApp,
        )
        return
    }

    val showBottomBar = TopLevelDestination.entries.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    }

    val openDriveFile: (DriveFile) -> Unit = { file ->
        when {
            file.isFolder -> {
                viewModel.openFolder(file)
                navController.navigate(FilesRoute) { launchSingleTop = true }
            }
            MimeTypes.isPlayableMedia(file.mimeType) ||
                MimeTypes.isImage(file.mimeType) ||
                MimeTypes.isTextOrCode(file.mimeType, file.name) -> {
                navController.navigate(
                    PlayerRoute(
                        title = file.name,
                        mimeType = file.mimeType,
                        isLocal = false,
                        accountEmail = file.accountEmail,
                        fileId = file.id,
                    ),
                )
            }
            else -> {
                actionTargetFile = file
            }
        }
    }

    val openGalleryItem: (GalleryMediaItem) -> Unit = { item ->
        if (!item.localUri.isNullOrBlank()) {
            navController.navigate(
                PlayerRoute(
                    title = item.displayName,
                    mimeType = item.mimeType,
                    isLocal = true,
                    localUri = item.localUri,
                    accountEmail = item.driveAccountEmail,
                ),
            )
        } else if (!item.driveAccountEmail.isNullOrBlank() && !item.driveFileId.isNullOrBlank()) {
            navController.navigate(
                PlayerRoute(
                    title = item.displayName,
                    mimeType = item.mimeType,
                    isLocal = false,
                    accountEmail = item.driveAccountEmail,
                    fileId = item.driveFileId,
                ),
            )
        }
    }

    val shareLink: (DriveFile) -> Unit = { file ->
        viewModel.fetchShareLink(file) { link ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(Intent.EXTRA_TEXT, link)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share Drive link"))
        }
    }

    val shareGalleryItems: (List<GalleryMediaItem>) -> Unit = { items ->
        val localItems = items.mapNotNull { item -> item.localUri?.let { item to Uri.parse(it) } }
        val localUris = localItems.map { it.second }
        if (localItems.size == 1) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = localItems.first().first.mimeType
                putExtra(Intent.EXTRA_STREAM, localItems.first().second)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share media"))
        } else if (localUris.size > 1) {
            val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(localUris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share ${localUris.size} items"))
        } else {
            val first = items.firstOrNull()
            val email = first?.driveAccountEmail
            val fileId = first?.driveFileId
            if (!email.isNullOrBlank() && !fileId.isNullOrBlank()) {
                scope.launch {
                    viewModel.getFile(email, fileId)?.let(shareLink)
                }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hasRoute(destination.route::class) == true
                        val navLabel = when (destination) {
                            TopLevelDestination.HOME -> stringResource(R.string.nav_home)
                            TopLevelDestination.GALLERY -> stringResource(R.string.nav_gallery)
                            TopLevelDestination.FILES -> stringResource(R.string.nav_files)
                            TopLevelDestination.DRIVES -> stringResource(R.string.nav_drives)
                            TopLevelDestination.SETTINGS -> stringResource(R.string.nav_settings)
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                val startId = navController.graph.findStartDestination().id
                                if (destination == TopLevelDestination.HOME) {
                                    // Always pop back cleanly to Home even when Drives or another screen is on top.
                                    navController.popBackStack(startId, inclusive = false)
                                } else if (!selected) {
                                    navController.navigate(destination.route) {
                                        popUpTo(startId) {
                                            inclusive = false
                                            saveState = false
                                        }
                                        launchSingleTop = true
                                        restoreState = false
                                    }
                                }
                            },
                            icon = {
                                if (destination == TopLevelDestination.DRIVES && accountAlertCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            ) {
                                                Text("$accountAlertCount")
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = navLabel,
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = navLabel,
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = navLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startOnHome) HomeRoute else LoginRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<LoginRoute> {
                LoginScreen(
                    uiState = LoginUiState(
                        isAuthorizing = isAuthorizing,
                        errorMessage = authError,
                        connectedAccounts = accounts,
                    ),
                    onSignInWithGoogle = { startAuthorization(null, true) },
                    onAddAnotherAccount = { launchAccountPicker(null) },
                    onContinueToApp = navigateToHome,
                )
            }

            composable<HomeRoute> {
                val activeTransfers = transfers.count {
                    it.status == TransferStatus.ACTIVE || it.status == TransferStatus.QUEUED
                }
                HomeScreen(
                    summary = poolSummary,
                    accounts = accounts,
                    backupSummary = backupSummary,
                    backupProgress = backupProgress,
                    backupPreferences = backupPreferences,
                    activeTransferCount = activeTransfers,
                    recentFiles = recentFiles,
                    photoHighlights = homePhotoHighlights,
                    cardStyle = themePreferences.cardStyle,
                    hideInternalRecentFolders = themePreferences.hideInternalRecentFolders,
                    accountAlertCount = accountAlertCount,
                    isSyncing = isSyncing,
                    onSyncAll = { viewModel.syncAllAccounts(context) },
                    onOpenDrives = { navController.navigate(DrivesRoute) { launchSingleTop = true } },
                    onOpenBackup = { navController.navigate(BackupRoute) { launchSingleTop = true } },
                    onOpenFreeUpSpace = { navController.navigate(FreeUpSpaceRoute) { launchSingleTop = true } },
                    onOpenCleaner = { navController.navigate(CleanerRoute) { launchSingleTop = true } },
                    onOpenVault = { navController.navigate(VaultRoute) { launchSingleTop = true } },
                    onOpenGallery = { navController.navigate(GalleryRoute) { launchSingleTop = true } },
                    onOpenFiles = { navController.navigate(FilesRoute) { launchSingleTop = true } },
                    onOpenTransfers = { navController.navigate(TransfersRoute) { launchSingleTop = true } },
                    onOpenGlobalSearch = { navController.navigate(GlobalSearchRoute) { launchSingleTop = true } },
                    onOpenLargeFiles = { navController.navigate(LargeFilesRoute) { launchSingleTop = true } },
                    onOpenBackupHealth = { navController.navigate(BackupHealthRoute) { launchSingleTop = true } },
                    onOpenAlertsDialog = { showAlertsDialog = true },
                    onPhotoHighlightClick = { hl ->
                        navController.navigate(
                            PlayerRoute(
                                title = hl.title,
                                mimeType = hl.mimeType,
                                isLocal = true,
                                localUri = hl.localUri,
                                accountEmail = hl.driveAccountEmail,
                            ),
                        )
                    },
                    onFileClick = openDriveFile,
                )
            }

            composable<GalleryRoute> {
                GalleryScreen(
                    items = galleryItems,
                    selectedTab = galleryTab,
                    accounts = accounts,
                    selectedAccountEmail = galleryAccountFilter,
                    onSelectAccountFilter = { galleryAccountFilter = it },
                    onSelectTab = { galleryTab = it },
                    onRefresh = refreshGalleryWithPermission,
                    onItemClick = openGalleryItem,
                    onShareItems = shareGalleryItems,
                    onDeleteItems = { viewModel.deleteGalleryItems(context, it) },
                    onOpenFreeUpSpace = { navController.navigate(FreeUpSpaceRoute) { launchSingleTop = true } },
                )
            }

            composable<FilesRoute> {
                FilesScreen(
                    files = displayedFiles,
                    accounts = accounts,
                    activeAccount = activeAccount,
                    foldersForMove = foldersForMove,
                    viewMode = filesViewMode,
                    breadcrumbs = breadcrumbs,
                    searchQuery = searchQuery,
                    selectedAccountEmail = selectedAccountFilter,
                    statusMessage = driveStatusMessage,
                    onViewModeChange = viewModel::onViewModeChange,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSelectAccount = viewModel::onSelectAccountFilter,
                    onOpenFolder = viewModel::openFolder,
                    onNavigateBreadcrumb = viewModel::navigateToBreadcrumb,
                    onNavigateUp = viewModel::navigateUpFolder,
                    onCreateFolder = viewModel::createFolder,
                    onUploadFileClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    onDownloadFile = { file ->
                        pendingDownloadFile = file
                        val suggestedName = when (file.mimeType) {
                            MimeTypes.GOOGLE_DOC, MimeTypes.GOOGLE_SLIDES -> "${file.name}.pdf"
                            MimeTypes.GOOGLE_SHEET -> "${file.name}.xlsx"
                            else -> file.name
                        }
                        downloadLauncher.launch(suggestedName)
                    },
                    onRenameFile = viewModel::renameFile,
                    onMoveFile = viewModel::moveFile,
                    onCopyFile = viewModel::copyFile,
                    onTrashFile = viewModel::trashFile,
                    onRestoreFile = viewModel::restoreFile,
                    onDeletePermanently = viewModel::deleteFilePermanently,
                    onShareLink = shareLink,
                    onFileClick = openDriveFile,
                    safTreeUri = safTreeUri,
                    onPickSafFolder = { safTreeLauncher.launch(null) },
                    onOpenCleaner = { navController.navigate(CleanerRoute) { launchSingleTop = true } },
                    onOpenLocalFile = { local ->
                        if (MimeTypes.isImage(local.mimeType) ||
                            MimeTypes.isPlayableMedia(local.mimeType) ||
                            MimeTypes.isTextOrCode(local.mimeType, local.name)
                        ) {
                            navController.navigate(
                                PlayerRoute(
                                    title = local.name,
                                    mimeType = local.mimeType,
                                    isLocal = true,
                                    localUri = local.uri,
                                ),
                            )
                        }
                    },
                )
            }

            composable<BackupRoute> {
                BackupScreen(
                    summary = backupSummary,
                    progress = backupProgress,
                    preferences = backupPreferences,
                    recentReceipts = backupReceipts,
                    hasConnectedAccounts = accounts.isNotEmpty(),
                    onToggleWifiOnly = { viewModel.setWifiOnly(context, it) },
                    onStartBackup = requestBackupAndStart,
                    onStopBackup = { viewModel.stopPooledBackup(context) },
                    onOpenBackupFolders = { navController.navigate(BackupFoldersRoute) { launchSingleTop = true } },
                    onOpenFreeUpSpace = { navController.navigate(FreeUpSpaceRoute) { launchSingleTop = true } },
                    onSyncMasterIndex = { pass -> viewModel.syncMasterIndex(pass) },
                    onRestoreMasterIndex = { pass -> viewModel.restoreMasterIndex(pass) },
                    indexStatusMessage = indexStatusMessage,
                )
            }

            composable<CleanerRoute> {
                CleanerScreen(
                    exactGroups = exactDuplicateGroups,
                    similarGroups = similarDuplicateGroups,
                    isScanning = isScanningDuplicates,
                    statusMessage = cleanerStatusMessage,
                    onBack = { navController.popBackStack() },
                    onRescan = { tab ->
                        activeCleanerTab = tab
                        viewModel.scanDuplicates(context, tab)
                    },
                    onDeleteSelected = executeCleanerDelete,
                )
            }

            composable<VaultRoute> {
                DisposableEffect(Unit) {
                    viewModel.setVaultScreenVisible(true)
                    onDispose {
                        viewModel.setVaultScreenVisible(false)
                    }
                }
                VaultScreen(
                    items = vaultItems,
                    isUnlocked = isVaultUnlocked,
                    isVaultConfigured = appLockPreferences.hasVaultConfigured,
                    hasRecoveryKey = appLockPreferences.hasVaultRecoveryKey,
                    generatedRecoveryKey = generatedRecoveryKey,
                    warningAccepted = appLockPreferences.vaultWarningAccepted,
                    isBusy = isVaultBusy,
                    statusMessage = vaultStatusMessage,
                    hasConnectedAccounts = accounts.isNotEmpty(),
                    onBack = { navController.popBackStack() },
                    onAcceptWarning = viewModel::acceptVaultWarning,
                    onCreatePassphrase = viewModel::createVaultPassphrase,
                    onUnlockPassphrase = viewModel::unlockVaultPassphrase,
                    onRecoverWithKey = viewModel::recoverVaultWithKey,
                    onGenerateRecoveryKey = viewModel::generateNewVaultRecoveryKey,
                    onDismissGeneratedRecoveryKey = viewModel::dismissGeneratedRecoveryKey,
                    onLockVault = viewModel::lockVault,
                    onUploadEncryptedFile = { vaultUploadLauncher.launch(arrayOf("*/*")) },
                    onViewItem = { item ->
                        viewModel.decryptVaultItemForViewing(item) { tempUri ->
                            navController.navigate(
                                PlayerRoute(
                                    title = item.displayName,
                                    mimeType = item.mimeType,
                                    isLocal = true,
                                    localUri = tempUri.toString(),
                                    accountLabelOverride = "Vault (decrypted in temp cache)",
                                ),
                            )
                        }
                    },
                    onDeleteItem = viewModel::deleteVaultItem,
                )
            }

            composable<BackupFoldersRoute> {
                LaunchedEffect(Unit) {
                    viewModel.refreshBackupFolders(context)
                }
                BackupFoldersScreen(
                    folders = detectedFolders,
                    onlySelectedMode = backupPreferences.onlySelectedFolders,
                    onToggleOnlySelectedMode = { enabled ->
                        viewModel.setOnlySelectedFolders(context, enabled)
                    },
                    onBack = { navController.popBackStack() },
                    onRefresh = { viewModel.refreshBackupFolders(context) },
                    onToggleFolder = { folder, included ->
                        viewModel.toggleBackupFolderRule(context, folder, included)
                    },
                    onBulkSetIncluded = { list, included ->
                        viewModel.bulkSetBackupFolders(context, list, included)
                    },
                    onApplyPreset = { names ->
                        viewModel.applyBackupFolderPreset(context, names)
                    },
                    onAddPreset = { names ->
                        viewModel.addBackupFoldersToSelection(context, names)
                    },
                    onAddCustomSafFolder = { backupSafFolderLauncher.launch(null) },
                    onRemoveCustomSafFolder = { folder ->
                        viewModel.removeCustomBackupSafFolder(context, folder)
                    },
                )
            }

            composable<FreeUpSpaceRoute> {
                LaunchedEffect(Unit) {
                    viewModel.refreshFreeUpCandidates(context)
                }
                FreeUpSpaceScreen(
                    candidates = freeUpCandidates,
                    statusMessage = freeUpStatusMessage,
                    onBack = { navController.popBackStack() },
                    onRefresh = { viewModel.refreshFreeUpCandidates(context) },
                    onConfirmFreeUp = executeFreeUpSpace,
                )
            }

            composable<TransfersRoute> {
                TransfersScreen(
                    transfers = transfers,
                    onBack = { navController.popBackStack() },
                    onPause = { viewModel.pauseTransfer(context, it) },
                    onResumeOrRetry = { viewModel.resumeOrRetryTransfer(context, it) },
                    onCancel = { viewModel.cancelTransfer(context, it) },
                    onClearCompleted = viewModel::clearCompletedTransfers,
                )
            }

            composable<DrivesRoute> {
                DrivesScreen(
                    accounts = accounts,
                    isAuthorizing = isAuthorizing,
                    isSyncing = isSyncing,
                    statusMessage = driveStatusMessage,
                    onAddGoogleAccount = { launchAccountPicker(null) },
                    onSetActiveAccount = viewModel::switchActiveAccount,
                    onReauthorizeAccount = { account ->
                        startAuthorization(
                            Account(account.email, GoogleDriveAuthClient.GOOGLE_ACCOUNT_TYPE),
                            false,
                        )
                    },
                    onSyncAccount = viewModel::syncAccount,
                    onSyncAll = { viewModel.syncAllAccounts(context) },
                    onDisconnectAccount = viewModel::disconnectAccount,
                    lowQuotaThresholdBytes = alertPreferences.lowQuotaThresholdBytes,
                )
            }

            composable<SettingsRoute> {
                SettingsScreen(
                    preferences = themePreferences,
                    backupPreferences = backupPreferences,
                    connectedAccountCount = accounts.size,
                    cacheSizeBytes = cacheSizeBytes,
                    statusMessage = settingsStatusMessage,
                    appVersionName = BuildConfig.VERSION_NAME,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onToggleDynamicColor = viewModel::setDynamicColor,
                    onSelectColorPalette = viewModel::setColorPalette,
                    onSelectCardStyle = viewModel::setCardStyle,
                    onToggleHideInternalRecentFolders = viewModel::setHideInternalRecentFolders,
                    onToggleWifiOnlyBackup = { viewModel.setWifiOnly(context, it) },
                    onToggleSkipVideosOnMobileData = viewModel::setSkipVideosOnMobileData,
                    onToggleRequireCharging = { viewModel.setRequireCharging(context, it) },
                    onSelectAutoBackupSchedule = { viewModel.setAutoBackupSchedule(context, it) },
                    onOpenBackupFolders = { navController.navigate(BackupFoldersRoute) { launchSingleTop = true } },
                    alertPreferences = alertPreferences,
                    onSelectLowQuotaThreshold = { viewModel.setLowQuotaThresholdBytes(it) },
                    appLockPreferences = appLockPreferences,
                    currentLanguageTag = currentLanguageTag,
                    onSelectLanguage = { tag ->
                        // Instant in-place locale update via DataStore + CompositionLocalProvider (zero blink!)
                        viewModel.setLanguageTag(tag)
                    },
                    onToggleAppLock = viewModel::setAppLockEnabled,
                    onSetPin = viewModel::setAppLockPin,
                    onSelectLockTimeout = viewModel::setLockTimeout,
                    onSelectLockScope = viewModel::setLockScope,
                    onOpenVault = { navController.navigate(VaultRoute) { launchSingleTop = true } },
                    updatePreferences = updatePreferences,
                    isCheckingUpdates = isCheckingUpdates,
                    updateStatusMessage = updateStatusMessage,
                    onToggleAutoUpdateCheck = viewModel::setAutoUpdateCheckEnabled,
                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                    onOpenAccounts = { navController.navigate(DrivesRoute) { launchSingleTop = true } },
                    onClearCache = { viewModel.clearAppCache(context) },
                    onTriggerSync = { viewModel.enqueueBackgroundSync(context) },
                )
            }

            composable<GlobalSearchRoute> {
                GlobalSearchScreen(
                    allEntries = unifiedSearchEntries,
                    accounts = accounts,
                    onBack = { navController.popBackStack() },
                    onEntryClick = { entry ->
                        val acctEmail = entry.accountEmail
                        val fileId = entry.fileId
                        when {
                            entry.isFolder && !acctEmail.isNullOrBlank() && !fileId.isNullOrBlank() -> {
                                scope.launch {
                                    val folder = viewModel.getFile(acctEmail, fileId)
                                    if (folder != null) {
                                        viewModel.openFolder(folder)
                                        navController.navigate(FilesRoute) { launchSingleTop = true }
                                    }
                                }
                            }
                            entry.isLocal && !entry.localUri.isNullOrBlank() -> {
                                navController.navigate(
                                    PlayerRoute(
                                        title = entry.name,
                                        mimeType = entry.mimeType,
                                        isLocal = true,
                                        localUri = entry.localUri,
                                        accountEmail = acctEmail,
                                    ),
                                )
                            }
                            !acctEmail.isNullOrBlank() && !fileId.isNullOrBlank() -> {
                                scope.launch {
                                    val file = viewModel.getFile(acctEmail, fileId)
                                    if (file != null) openDriveFile(file)
                                }
                            }
                        }
                    },
                )
            }

            composable<LargeFilesRoute> {
                LargeFilesScreen(
                    suggestions = largeFileSuggestions,
                    isRebalancing = isRebalancing,
                    statusMessage = rebalanceStatusMessage,
                    onBack = { navController.popBackStack() },
                    onOpenFile = openDriveFile,
                    onMoveToTarget = viewModel::rebalanceFileToAccount,
                )
            }

            composable<BackupHealthRoute> {
                LaunchedEffect(Unit) {
                    viewModel.runBackupHealthCheck()
                }
                BackupHealthScreen(
                    report = backupHealthReport,
                    isChecking = isCheckingHealth,
                    statusMessage = healthStatusMessage,
                    onBack = { navController.popBackStack() },
                    onRunCheck = viewModel::runBackupHealthCheck,
                    onClearStaleAndRebackup = { missing ->
                        viewModel.clearStaleReceiptsAndRebackup(context, missing)
                    },
                )
            }

            composable<PlayerRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<PlayerRoute>()
                var sourceUrl by remember(route) { mutableStateOf(route.localUri) }
                var accessToken by remember(route) { mutableStateOf<String?>(null) }
                var isLoadingToken by remember(route) { mutableStateOf(!route.isLocal) }

                LaunchedEffect(route) {
                    if (!route.isLocal && !route.accountEmail.isNullOrBlank() && !route.fileId.isNullOrBlank()) {
                        isLoadingToken = true
                        val file = viewModel.getFile(route.accountEmail, route.fileId)
                        sourceUrl = file?.streamUrl
                            ?: "https://www.googleapis.com/drive/v3/files/${Uri.encode(route.fileId)}?alt=media"
                        accessToken = viewModel.getAccessTokenForEmail(route.accountEmail)
                        isLoadingToken = false
                    } else {
                        isLoadingToken = false
                    }
                }

                val isVaultTempView = route.localUri?.contains("vault_decrypted_temp") == true
                if (isVaultTempView) {
                    DisposableEffect(route.localUri) {
                        viewModel.setVaultScreenVisible(true)
                        onDispose {
                            viewModel.setVaultScreenVisible(false)
                            viewModel.wipeDecryptedVaultTemp()
                        }
                    }
                }

                val accountLabel = when {
                    !route.accountLabelOverride.isNullOrBlank() -> route.accountLabelOverride
                    route.isLocal && !route.accountEmail.isNullOrBlank() ->
                        "Local · Backed up on ${route.accountEmail}"
                    route.isLocal -> "Local device"
                    !route.accountEmail.isNullOrBlank() -> "Google Drive · ${route.accountEmail}"
                    else -> null
                }

                MediaPlayerScreen(
                    title = route.title,
                    mimeType = route.mimeType,
                    sourceUrl = sourceUrl,
                    accessToken = accessToken,
                    isLocal = route.isLocal,
                    isLoadingToken = isLoadingToken,
                    okHttpClient = container.okHttpClient,
                    accountLabel = accountLabel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    if (showAlertsDialog) {
        val alertAccounts = accounts.filter { acc ->
            acc.needsReauth || (acc.totalBytes > 0L && acc.freeBytes < alertPreferences.lowQuotaThresholdBytes)
        }
        AlertDialog(
            onDismissRequest = { showAlertsDialog = false },
            title = {
                Text(
                    if (alertAccounts.isEmpty()) "All Drives Healthy" else "Account Alerts (${alertAccounts.size})",
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (alertAccounts.isEmpty()) {
                        Text(
                            text = "All ${accounts.size} connected Google Drive account(s) have healthy quota and active sign-in.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        alertAccounts.forEach { acc ->
                            val issue = if (acc.needsReauth) {
                                "Needs re-consent (tap to reconnect)"
                            } else {
                                "Low space: ${com.ksm.cloudpool.core.common.ByteFormat.format(acc.freeBytes)} free"
                            }
                            Column {
                                Text(acc.email, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = issue,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAlertsDialog = false
                    navController.navigate(BackupHealthRoute) { launchSingleTop = true }
                }) {
                    Text("Backup Health")
                }
            },
            dismissButton = {
                Row {
                    if (alertAccounts.isNotEmpty()) {
                        TextButton(onClick = {
                            showAlertsDialog = false
                            navController.navigate(DrivesRoute) { launchSingleTop = true }
                        }) {
                            Text("Manage Drives")
                        }
                    }
                    TextButton(onClick = { showAlertsDialog = false }) {
                        Text("Close")
                    }
                }
            },
        )
    }

    if (showMobileDataPrompt) {
        AlertDialog(
            onDismissRequest = { showMobileDataPrompt = false },
            title = { Text("No Wi-Fi connected") },
            text = {
                Text(
                    "Wi-Fi-only backup is ON, so backup would wait for Wi-Fi. " +
                        "Do you want to upload on Mobile Data now?",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showMobileDataPrompt = false
                    viewModel.startPooledBackup(context, overrideWifiOnly = false, replaceExisting = true)
                }) {
                    Text("Use Once")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showMobileDataPrompt = false
                        viewModel.setWifiOnly(context, false)
                        viewModel.startPooledBackup(context, overrideWifiOnly = false, replaceExisting = true)
                    }) {
                        Text("Always Allow")
                    }
                    TextButton(onClick = {
                        showMobileDataPrompt = false
                        viewModel.startPooledBackup(context, overrideWifiOnly = true)
                    }) {
                        Text("Wait Wi-Fi")
                    }
                }
            },
        )
    }

    actionTargetFile?.let { file ->
        AlertDialog(
            onDismissRequest = { actionTargetFile = null },
            title = { Text(file.name, maxLines = 2) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${com.ksm.cloudpool.core.common.ByteFormat.format(file.sizeBytes)} · ${file.accountEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "This file type can't be previewed inline. Choose an action below:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    actionTargetFile = null
                    pendingDownloadFile = file
                    val suggestedName = when (file.mimeType) {
                        MimeTypes.GOOGLE_DOC, MimeTypes.GOOGLE_SLIDES -> "${file.name}.pdf"
                        MimeTypes.GOOGLE_SHEET -> "${file.name}.xlsx"
                        else -> file.name
                    }
                    downloadLauncher.launch(suggestedName)
                }) {
                    Text("Download")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        actionTargetFile = null
                        shareLink(file)
                    }) {
                        Text("Share link")
                    }
                    TextButton(onClick = { actionTargetFile = null }) {
                        Text("Close")
                    }
                }
            },
        )
    }

    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateDialog(rememberDismissal = false) },
            title = { Text("${stringResource(R.string.updates_available_title)}: ${update.tagName}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Current: v${BuildConfig.VERSION_NAME} → Latest: ${update.tagName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!update.apkName.isNullOrBlank()) {
                        val sizeText = if (update.apkSizeBytes > 0L) {
                            " (${com.ksm.cloudpool.core.common.ByteFormat.format(update.apkSizeBytes)})"
                        } else {
                            ""
                        }
                        Text(
                            text = "APK: ${update.apkName}$sizeText",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!update.sha256Checksum.isNullOrBlank()) {
                        Text(
                            text = "SHA-256: ${update.sha256Checksum}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = update.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                if (!update.apkDownloadUrl.isNullOrBlank()) {
                    Button(onClick = { viewModel.downloadUpdateApk(context, update) }) {
                        Text(stringResource(R.string.updates_download_apk))
                    }
                } else {
                    Button(onClick = {
                        viewModel.dismissUpdateDialog(rememberDismissal = false)
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)))
                        }
                    }) {
                        Text(stringResource(R.string.updates_open_github))
                    }
                }
            },
            dismissButton = {
                Row {
                    if (!update.apkDownloadUrl.isNullOrBlank()) {
                        TextButton(onClick = {
                            viewModel.dismissUpdateDialog(rememberDismissal = false)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)))
                            }
                        }) {
                            Text(stringResource(R.string.updates_open_github))
                        }
                    }
                    TextButton(onClick = { viewModel.dismissUpdateDialog(rememberDismissal = true) }) {
                        Text(stringResource(R.string.updates_later))
                    }
                }
            },
        )
    }
}
