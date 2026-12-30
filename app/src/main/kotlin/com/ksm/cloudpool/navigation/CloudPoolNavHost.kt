package com.ksm.cloudpool.navigation

import android.Manifest
import android.accounts.Account
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.TransferStatus
import com.ksm.cloudpool.feature.backup.BackupScreen
import com.ksm.cloudpool.feature.drives.DrivesScreen
import com.ksm.cloudpool.feature.files.FilesScreen
import com.ksm.cloudpool.feature.gallery.GalleryMediaItem
import com.ksm.cloudpool.feature.gallery.GalleryScreen
import com.ksm.cloudpool.feature.gallery.GalleryTab
import com.ksm.cloudpool.feature.home.HomeScreen
import com.ksm.cloudpool.feature.login.LoginScreen
import com.ksm.cloudpool.feature.login.LoginUiState
import com.ksm.cloudpool.feature.player.MediaPlayerScreen
import com.ksm.cloudpool.feature.settings.SettingsScreen
import com.ksm.cloudpool.feature.transfers.TransfersScreen
import com.ksm.cloudpool.ui.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun CloudPoolNavHost(
    activity: Activity,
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
    var pendingAccount by remember { mutableStateOf<Account?>(null) }
    var navigateHomeAfterAuth by remember { mutableStateOf(false) }
    var pendingDownloadFile by remember { mutableStateOf<DriveFile?>(null) }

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
            viewModel.startPooledBackup(context)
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
    val showBottomBar = TopLevelDestination.entries.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    }

    val openDriveFile: (DriveFile) -> Unit = { file ->
        if (MimeTypes.isPlayableMedia(file.mimeType) ||
            MimeTypes.isImage(file.mimeType) ||
            MimeTypes.isTextOrCode(file.mimeType, file.name)
        ) {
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
        val localUris = items.mapNotNull { it.localUri?.let(Uri::parse) }
        if (localUris.size == 1) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType
                putExtra(Intent.EXTRA_STREAM, localUris.first())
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
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(destination.label) },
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
                    activeTransferCount = activeTransfers,
                    recentFiles = recentFiles,
                    isSyncing = isSyncing,
                    onSyncAll = { viewModel.syncAllAccounts(context) },
                    onOpenDrives = { navController.navigate(DrivesRoute) { launchSingleTop = true } },
                    onOpenBackup = { navController.navigate(BackupRoute) { launchSingleTop = true } },
                    onOpenGallery = { navController.navigate(GalleryRoute) { launchSingleTop = true } },
                    onOpenFiles = { navController.navigate(FilesRoute) { launchSingleTop = true } },
                    onOpenTransfers = { navController.navigate(TransfersRoute) { launchSingleTop = true } },
                    onFileClick = openDriveFile,
                )
            }

            composable<GalleryRoute> {
                GalleryScreen(
                    items = galleryItems,
                    selectedTab = galleryTab,
                    onSelectTab = { galleryTab = it },
                    onRefresh = refreshGalleryWithPermission,
                    onItemClick = openGalleryItem,
                    onShareItems = shareGalleryItems,
                    onDeleteItems = { viewModel.deleteGalleryItems(context, it) },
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
                    onToggleWifiOnly = viewModel::setWifiOnly,
                    onStartBackup = requestBackupAndStart,
                    onStopBackup = { viewModel.stopPooledBackup(context) },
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
                    onToggleWifiOnlyBackup = viewModel::setWifiOnly,
                    onOpenAccounts = { navController.navigate(DrivesRoute) { launchSingleTop = true } },
                    onClearCache = { viewModel.clearAppCache(context) },
                    onTriggerSync = { viewModel.enqueueBackgroundSync(context) },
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
                            ?: "https://www.googleapis.com/drive/v3/files/${route.fileId}?alt=media"
                        accessToken = viewModel.getAccessTokenForEmail(route.accountEmail)
                        isLoadingToken = false
                    } else {
                        isLoadingToken = false
                    }
                }

                val accountLabel = when {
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
}
