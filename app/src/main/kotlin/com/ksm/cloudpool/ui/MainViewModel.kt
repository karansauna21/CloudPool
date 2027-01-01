package com.ksm.cloudpool.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import coil3.SingletonImageLoader
import com.ksm.cloudpool.BuildConfig
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.core.common.BreadcrumbNode
import com.ksm.cloudpool.core.common.BreadcrumbStack
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.common.PinSecurity
import com.ksm.cloudpool.core.common.UpdateCheckThrottle
import com.ksm.cloudpool.core.common.VaultRecoveryKey
import com.ksm.cloudpool.data.backup.DeviceMediaScanner
import com.ksm.cloudpool.data.backup.DuplicateCleanerScanner
import com.ksm.cloudpool.data.update.GitHubUpdateChecker
import com.ksm.cloudpool.data.worker.BackupScheduler
import com.ksm.cloudpool.data.worker.DriveSyncScheduler
import com.ksm.cloudpool.data.worker.PooledBackupWorker
import com.ksm.cloudpool.data.worker.TransferScheduler
import com.ksm.cloudpool.di.AppContainer
import com.ksm.cloudpool.domain.backup.BackupHealthEvaluator
import com.ksm.cloudpool.domain.backup.BackupHealthReport
import com.ksm.cloudpool.domain.backup.FreeUpEligibility
import com.ksm.cloudpool.domain.model.AlertPreferences
import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AppColorPalette
import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.AppUpdateInfo
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupProgress
import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.model.BackupSummary
import com.ksm.cloudpool.domain.model.CleanerMediaItem
import com.ksm.cloudpool.domain.model.DetectedDeviceFolder
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.DuplicateGroupUi
import com.ksm.cloudpool.domain.model.FreeUpCandidate
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import com.ksm.cloudpool.domain.model.PoolSummary
import com.ksm.cloudpool.domain.model.ThemePreferences
import com.ksm.cloudpool.domain.model.TransferDirection
import com.ksm.cloudpool.domain.model.TransferItem
import com.ksm.cloudpool.domain.model.TransferStatus
import com.ksm.cloudpool.domain.model.UpdateCheckResult
import com.ksm.cloudpool.domain.model.UpdatePreferences
import com.ksm.cloudpool.domain.model.VaultItem
import com.ksm.cloudpool.domain.rebalance.DriveRebalancerPlanner
import com.ksm.cloudpool.domain.rebalance.RebalanceSuggestion
import com.ksm.cloudpool.domain.search.UnifiedSearchEntry
import com.ksm.cloudpool.feature.backup.CleanerTab
import com.ksm.cloudpool.feature.files.FilesViewMode
import com.ksm.cloudpool.feature.files.FolderBreadcrumb
import com.ksm.cloudpool.feature.gallery.GalleryMediaItem
import com.ksm.cloudpool.feature.home.HomePhotoHighlight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StartupState(
    val isReady: Boolean = false,
    val hasConnectedAccount: Boolean = false,
)

class MainViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _startupState = MutableStateFlow(StartupState())
    val startupState: StateFlow<StartupState> = _startupState.asStateFlow()

    val themePreferences: StateFlow<ThemePreferences> =
        container.preferencesRepository.observeThemePreferences()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ThemePreferences(),
            )

    val accounts: StateFlow<List<DriveAccount>> =
        container.observeAccountsUseCase()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val activeAccount: StateFlow<DriveAccount?> = accounts
        .map { list -> list.firstOrNull { it.isActive } ?: list.firstOrNull() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val poolSummary: StateFlow<PoolSummary> =
        container.getPoolSummaryUseCase()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PoolSummary(0, 0L, 0L, 0),
            )

    val backupSummary: StateFlow<BackupSummary> =
        container.backupRepository.observeSummary()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = BackupSummary(),
            )

    val backupPreferences: StateFlow<BackupPreferences> =
        container.backupRepository.observePreferences()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = BackupPreferences(),
            )

    val backupReceipts: StateFlow<List<BackupReceipt>> =
        container.backupRepository.observeReceipts(limit = 200)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    private val _backupProgress = MutableStateFlow(BackupProgress())
    val backupProgress: StateFlow<BackupProgress> = _backupProgress.asStateFlow()

    private val _detectedFolders = MutableStateFlow<List<DetectedDeviceFolder>>(emptyList())
    val detectedFolders: StateFlow<List<DetectedDeviceFolder>> = _detectedFolders.asStateFlow()

    private val _freeUpCandidates = MutableStateFlow<List<FreeUpCandidate>>(emptyList())
    val freeUpCandidates: StateFlow<List<FreeUpCandidate>> = _freeUpCandidates.asStateFlow()

    private val _freeUpStatusMessage = MutableStateFlow<String?>(null)
    val freeUpStatusMessage: StateFlow<String?> = _freeUpStatusMessage.asStateFlow()

    val alertPreferences: StateFlow<AlertPreferences> =
        container.accountHealthMonitor.observePreferences()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AlertPreferences(),
            )

    val accountAlertCount: StateFlow<Int> = combine(accounts, alertPreferences) { list, prefs ->
        list.count { acc ->
            acc.needsReauth || (acc.totalBytes > 0L && acc.freeBytes < prefs.lowQuotaThresholdBytes)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    private val _indexStatusMessage = MutableStateFlow<String?>(null)
    val indexStatusMessage: StateFlow<String?> = _indexStatusMessage.asStateFlow()

    private val _exactDuplicateGroups = MutableStateFlow<List<DuplicateGroupUi>>(emptyList())
    val exactDuplicateGroups: StateFlow<List<DuplicateGroupUi>> = _exactDuplicateGroups.asStateFlow()

    private val _similarDuplicateGroups = MutableStateFlow<List<DuplicateGroupUi>>(emptyList())
    val similarDuplicateGroups: StateFlow<List<DuplicateGroupUi>> = _similarDuplicateGroups.asStateFlow()

    private val _isScanningDuplicates = MutableStateFlow(false)
    val isScanningDuplicates: StateFlow<Boolean> = _isScanningDuplicates.asStateFlow()

    private val _cleanerStatusMessage = MutableStateFlow<String?>(null)
    val cleanerStatusMessage: StateFlow<String?> = _cleanerStatusMessage.asStateFlow()

    // ---- App Lock & Encrypted Vault State ----
    val appLockPreferences: StateFlow<AppLockPreferences> =
        container.securityRepository.observePreferences()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AppLockPreferences(),
            )

    val vaultItems: StateFlow<List<VaultItem>> =
        container.securityRepository.observeVaultItems()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _isVaultScreenVisible = MutableStateFlow(false)
    private val _vaultPassphraseMemory = MutableStateFlow<String?>(null)
    val isVaultUnlocked: StateFlow<Boolean> = _vaultPassphraseMemory
        .map { !it.isNullOrBlank() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    private val _isVaultBusy = MutableStateFlow(false)
    val isVaultBusy: StateFlow<Boolean> = _isVaultBusy.asStateFlow()

    private val _vaultStatusMessage = MutableStateFlow<String?>(null)
    val vaultStatusMessage: StateFlow<String?> = _vaultStatusMessage.asStateFlow()

    private val _generatedRecoveryKey = MutableStateFlow<String?>(null)
    val generatedRecoveryKey: StateFlow<String?> = _generatedRecoveryKey.asStateFlow()

    // ---- GitHub In-App Update Checker State ----
    val updatePreferences: StateFlow<UpdatePreferences> =
        container.updatePreferencesDataStore.observe()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = UpdatePreferences(),
            )

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    // ---- Large Files Rebalancer & Backup Health State ----
    private val _isRebalancing = MutableStateFlow(false)
    val isRebalancing: StateFlow<Boolean> = _isRebalancing.asStateFlow()

    private val _rebalanceStatusMessage = MutableStateFlow<String?>(null)
    val rebalanceStatusMessage: StateFlow<String?> = _rebalanceStatusMessage.asStateFlow()

    private val _backupHealthReport = MutableStateFlow<BackupHealthReport?>(null)
    val backupHealthReport: StateFlow<BackupHealthReport?> = _backupHealthReport.asStateFlow()

    private val _isCheckingHealth = MutableStateFlow(false)
    val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth.asStateFlow()

    private val _healthStatusMessage = MutableStateFlow<String?>(null)
    val healthStatusMessage: StateFlow<String?> = _healthStatusMessage.asStateFlow()

    val allDriveFiles: StateFlow<List<DriveFile>> =
        container.fileRepository.observeAllFiles()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val largeFileSuggestions: StateFlow<List<RebalanceSuggestion>> = combine(
        allDriveFiles,
        accounts,
    ) { files, accts ->
        DriveRebalancerPlanner.buildSuggestions(files = files, accounts = accts, limit = 60)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private var lastBackgroundedAtMillis: Long = 0L
    private var vaultLockGeneration: Long = 0L
    private var duplicateScanJob: kotlinx.coroutines.Job? = null

    val secureScreenActive: StateFlow<Boolean> = combine(
        _isAppLocked,
        _isVaultScreenVisible,
    ) { locked, vaultOpen -> locked || vaultOpen }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    val transfers: StateFlow<List<TransferItem>> =
        container.transferRepository.observeAll()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    private val _localMedia = MutableStateFlow<List<GalleryMediaItem>>(emptyList())

    val galleryItems: StateFlow<List<GalleryMediaItem>> = combine(
        _localMedia,
        backupReceipts,
        container.fileRepository.observeAllFiles(),
    ) { local, receipts, driveFiles ->
        val receiptByUri = receipts.associateBy { it.localUri }
        val receiptByDriveKey = receipts.associateBy { "${it.driveAccountEmail}_${it.driveFileId}" }
        val merged = LinkedHashMap<String, GalleryMediaItem>()

        for (item in local) {
            val receipt = item.localUri?.let { receiptByUri[it] }
            merged[item.key] = item.copy(
                driveAccountEmail = receipt?.driveAccountEmail ?: item.driveAccountEmail,
                driveFileId = receipt?.driveFileId ?: item.driveFileId,
            )
        }

        for (df in driveFiles) {
            if (!MimeTypes.isImage(df.mimeType) && !df.mimeType.startsWith("video/")) continue
            val driveKey = "${df.accountEmail}_${df.id}"
            val alreadyFromLocal = receiptByDriveKey[driveKey] != null &&
                merged.values.any { it.driveAccountEmail == df.accountEmail && it.driveFileId == df.id }
            if (alreadyFromLocal) continue
            merged["drive_$driveKey"] = GalleryMediaItem(
                key = "drive_$driveKey",
                displayName = df.name,
                mimeType = df.mimeType,
                sizeBytes = df.sizeBytes,
                modifiedTimeMillis = df.modifiedTimeMillis,
                isVideo = df.mimeType.startsWith("video/"),
                localUri = null,
                driveAccountEmail = df.accountEmail,
                driveFileId = df.id,
                thumbnailUrl = df.thumbnailUrl,
            )
        }

        merged.values.sortedByDescending { it.modifiedTimeMillis }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _safTreeUri = MutableStateFlow<Uri?>(null)
    val safTreeUri: StateFlow<Uri?> = _safTreeUri.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _settingsStatusMessage = MutableStateFlow<String?>(null)
    val settingsStatusMessage: StateFlow<String?> = _settingsStatusMessage.asStateFlow()

    val recentFiles: StateFlow<List<DriveFile>> =
        container.fileRepository.observeRecentFiles(limit = 40)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val homePhotoHighlights: StateFlow<List<HomePhotoHighlight>> = galleryItems
        .map { items ->
            items
                .filter { !it.localUri.isNullOrBlank() }
                .take(25)
                .map { item ->
                    HomePhotoHighlight(
                        key = item.key,
                        title = item.displayName,
                        model = item.localUri,
                        isVideo = item.isVideo,
                        isBackedUp = !item.driveFileId.isNullOrBlank(),
                        modifiedTimeMillis = item.modifiedTimeMillis,
                        driveAccountEmail = item.driveAccountEmail,
                        driveFileId = item.driveFileId,
                        localUri = item.localUri,
                        mimeType = item.mimeType,
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val unifiedSearchEntries: StateFlow<List<UnifiedSearchEntry>> = combine(
        allDriveFiles,
        galleryItems,
    ) { driveFiles, media ->
        val out = ArrayList<UnifiedSearchEntry>(driveFiles.size + media.size)
        for (f in driveFiles) {
            out += UnifiedSearchEntry(
                key = "drive_${f.accountEmail}_${f.id}",
                name = f.name,
                mimeType = f.mimeType,
                sizeBytes = f.sizeBytes,
                modifiedTimeMillis = f.modifiedTimeMillis,
                isLocal = false,
                isFolder = f.isFolder,
                accountEmail = f.accountEmail,
                fileId = f.id,
                localUri = null,
            )
        }
        for (m in media) {
            if (m.localUri.isNullOrBlank()) continue
            out += UnifiedSearchEntry(
                key = "local_${m.key}",
                name = m.displayName,
                mimeType = m.mimeType,
                sizeBytes = m.sizeBytes,
                modifiedTimeMillis = m.modifiedTimeMillis,
                isLocal = true,
                isFolder = false,
                accountEmail = m.driveAccountEmail,
                fileId = m.driveFileId,
                localUri = m.localUri,
            )
        }
        out
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _filesViewMode = MutableStateFlow(FilesViewMode.BROWSE)
    val filesViewMode: StateFlow<FilesViewMode> = _filesViewMode.asStateFlow()

    private val _breadcrumbs = MutableStateFlow<List<FolderBreadcrumb>>(emptyList())
    val breadcrumbs: StateFlow<List<FolderBreadcrumb>> = _breadcrumbs.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedAccountFilter = MutableStateFlow<String?>(null)
    val selectedAccountFilter: StateFlow<String?> = _selectedAccountFilter.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val foldersForMove: StateFlow<List<DriveFile>> = activeAccount
        .flatMapLatest { active ->
            if (active == null) {
                flowOf(emptyList())
            } else {
                container.fileRepository.observeFoldersForAccount(active.email)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val displayedFiles: StateFlow<List<DriveFile>> = combine(
        _filesViewMode,
        _searchQuery,
        _selectedAccountFilter,
        activeAccount,
        _breadcrumbs,
    ) { mode, query, accountFilter, active, crumbs ->
        FilesQueryState(mode, query, accountFilter, active, crumbs)
    }.flatMapLatest { state ->
        when {
            state.query.isNotBlank() -> {
                container.observeFilesUseCase(
                    query = state.query,
                    accountEmail = if (state.mode == FilesViewMode.BROWSE) {
                        state.active?.email
                    } else {
                        state.accountFilter
                    },
                )
            }

            state.mode == FilesViewMode.TRASH -> {
                container.fileRepository.observeTrashedFiles(state.accountFilter)
            }

            state.mode == FilesViewMode.ALL -> {
                container.observeFilesUseCase(query = "", accountEmail = state.accountFilter)
            }

            else -> {
                val active = state.active
                val currentFolderId = state.crumbs.lastOrNull()?.id ?: active?.rootFolderId
                if (active != null && !currentFolderId.isNullOrBlank()) {
                    container.fileRepository.observeFolderContents(active.email, currentFolderId)
                } else if (active != null) {
                    container.fileRepository.observeFilesForAccount(active.email)
                } else {
                    flowOf(emptyList())
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _isAuthorizing = MutableStateFlow(false)
    val isAuthorizing: StateFlow<Boolean> = _isAuthorizing.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _driveStatusMessage = MutableStateFlow<String?>(null)
    val driveStatusMessage: StateFlow<String?> = _driveStatusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val initialAccounts = container.observeAccountsUseCase().first()
            container.preferencesRepository.observeThemePreferences().first()
            val lockPrefs = container.securityRepository.observePreferences().first()
            if (lockPrefs.isEnabled) {
                _isAppLocked.value = true
            }
            _startupState.value = StartupState(
                isReady = true,
                hasConnectedAccount = initialAccounts.isNotEmpty(),
            )
        }
        var lastAccountEmail: String? = null
        viewModelScope.launch {
            activeAccount.collect { active ->
                val email = active?.email
                val expectedRootId = active?.rootFolderId ?: "root"
                val alreadyMatchesRoot = _breadcrumbs.value.firstOrNull()?.id == expectedRootId
                if (email != lastAccountEmail || (!alreadyMatchesRoot && _breadcrumbs.value.isEmpty())) {
                    lastAccountEmail = email
                    if (!alreadyMatchesRoot) {
                        resetBreadcrumbsFor(active)
                    }
                }
            }
        }
    }

    private fun resetBreadcrumbsFor(account: DriveAccount?) {
        _breadcrumbs.value = if (account != null) {
            val rootId = account.rootFolderId ?: "root"
            listOf(FolderBreadcrumb(id = rootId, name = account.email.substringBefore("@")))
        } else {
            emptyList()
        }
    }

    fun setAuthorizing(authorizing: Boolean) {
        _isAuthorizing.value = authorizing
        if (authorizing) {
            _authError.value = null
        }
    }

    fun setAuthError(message: String?) {
        _authError.value = message
        _isAuthorizing.value = false
    }

    fun onViewModeChange(mode: FilesViewMode) {
        _filesViewMode.value = mode
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSelectAccountFilter(email: String?) {
        _selectedAccountFilter.value = email
    }

    fun openFolder(folder: DriveFile) {
        if (_filesViewMode.value != FilesViewMode.BROWSE) {
            _filesViewMode.value = FilesViewMode.BROWSE
        }
        if (_searchQuery.value.isNotBlank()) {
            _searchQuery.value = ""
        }
        viewModelScope.launch {
            val currentActive = activeAccount.value
            val switched = currentActive?.email != folder.accountEmail
            if (switched) {
                container.accountRepository.setActiveAccount(folder.accountEmail)
            }
            val targetAccount = accounts.value.firstOrNull { it.email == folder.accountEmail }
            val rootId = targetAccount?.rootFolderId ?: "root"
            val rootNode = BreadcrumbNode(rootId, folder.accountEmail.substringBefore("@"))

            // Reconstruct ancestor chain from Room index when jumping from Home / Search / All.
            val ancestorChain = mutableListOf<BreadcrumbNode>()
            var parentId = folder.parentId
            var guard = 0
            while (!parentId.isNullOrBlank() && parentId != rootId && guard < 12) {
                val parent = container.fileRepository.getFileById(folder.accountEmail, parentId) ?: break
                ancestorChain.add(0, BreadcrumbNode(parent.id, parent.name))
                parentId = parent.parentId
                guard++
            }

            val currentNodes = _breadcrumbs.value.map { BreadcrumbNode(it.id, it.name) }
            val updated = BreadcrumbStack.pushFolder(
                current = currentNodes,
                rootNode = rootNode,
                targetFolder = BreadcrumbNode(folder.id, folder.name),
                switchedAccount = switched,
                ancestorChain = ancestorChain,
            )
            _breadcrumbs.value = updated.map { FolderBreadcrumb(it.id, it.name) }
        }
    }

    fun navigateToBreadcrumb(index: Int) {
        val updated = BreadcrumbStack.jumpTo(
            _breadcrumbs.value.map { BreadcrumbNode(it.id, it.name) },
            index,
        )
        _breadcrumbs.value = updated.map { FolderBreadcrumb(it.id, it.name) }
    }

    fun navigateUpFolder() {
        val (updated, _) = BreadcrumbStack.popOne(
            _breadcrumbs.value.map { BreadcrumbNode(it.id, it.name) },
        )
        _breadcrumbs.value = updated.map { FolderBreadcrumb(it.id, it.name) }
    }

    fun switchActiveAccount(account: DriveAccount) {
        viewModelScope.launch {
            container.accountRepository.setActiveAccount(account.email)
            _driveStatusMessage.value = "Switched active Drive to ${account.email}."
        }
    }

    fun onAuthorizedTokenReceived(
        emailHint: String?,
        accessToken: String,
        onSuccess: (DriveAccount) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isAuthorizing.value = true
            _authError.value = null

            when (val profile = container.accountRepository.refreshAccountProfile(emailHint, accessToken)) {
                is AppResult.Success -> {
                    val account = profile.data
                    _driveStatusMessage.value = "Connected ${account.email}. Syncing files…"
                    _isAuthorizing.value = false
                    onSuccess(account)
                    syncAccountWithToken(account.email, accessToken, forceFullSync = false)
                }

                is AppResult.Error -> {
                    _authError.value = profile.message
                    _driveStatusMessage.value = profile.message
                    _isAuthorizing.value = false
                }
            }
        }
    }

    fun syncAccount(account: DriveAccount) {
        viewModelScope.launch {
            _isSyncing.value = true
            val token = container.authClient.getOrRefreshAccessToken(account.email)
            if (token.isNullOrBlank()) {
                container.accountRepository.markNeedsReauth(account.email, needsReauth = true)
                _driveStatusMessage.value = "Please re-authorize ${account.email}."
                _isSyncing.value = false
                return@launch
            }
            container.accountRepository.refreshAccountProfile(account.email, token)
            syncAccountWithToken(account.email, token, forceFullSync = false)
        }
    }

    fun syncAllAccounts(context: Context) {
        viewModelScope.launch {
            _isSyncing.value = true
            val list = container.accountRepository.getAccounts()
            var totalUpserted = 0
            var totalRemoved = 0
            var incrementalCount = 0
            for (account in list) {
                val token = container.authClient.getOrRefreshAccessToken(account.email)
                if (token.isNullOrBlank()) {
                    container.accountRepository.markNeedsReauth(account.email, needsReauth = true)
                    continue
                }
                container.accountRepository.refreshAccountProfile(account.email, token)
                when (val result = container.fileRepository.syncAccountFiles(account.email, token)) {
                    is AppResult.Success -> {
                        totalUpserted += result.data.upsertedCount
                        totalRemoved += result.data.removedCount
                        if (result.data.isIncremental) incrementalCount++
                    }

                    is AppResult.Error -> _driveStatusMessage.value = result.message
                }
            }
            if (list.isNotEmpty()) {
                val modeText = if (incrementalCount == list.size) "incremental" else "synced"
                _driveStatusMessage.value =
                    "Done ($modeText): $totalUpserted updated, $totalRemoved removed."
            }
            _isSyncing.value = false
            container.accountHealthMonitor.evaluateAndNotify(container.accountRepository.getAccounts())
            com.ksm.cloudpool.widget.CloudPoolWidgetUpdater.refresh(context)
            DriveSyncScheduler.enqueueImmediateSync(context)
        }
    }

    private suspend fun syncAccountWithToken(
        email: String,
        accessToken: String,
        forceFullSync: Boolean,
    ) {
        _isSyncing.value = true
        when (
            val result = container.fileRepository.syncAccountFiles(
                accountEmail = email,
                accessToken = accessToken,
                forceFullSync = forceFullSync,
            )
        ) {
            is AppResult.Success -> {
                container.accountRepository.markNeedsReauth(email, needsReauth = false)
                val label = if (result.data.isIncremental) "Delta sync" else "Full sync"
                _driveStatusMessage.value =
                    "$label for $email: ${result.data.upsertedCount} updated, ${result.data.removedCount} removed."
            }

            is AppResult.Error -> {
                _driveStatusMessage.value = result.message
            }
        }
        _isSyncing.value = false
    }

    /**
     * Disconnects locally only (clears local cache, index, and account record).
     * Never deletes any file on Google Drive.
     */
    fun disconnectAccount(account: DriveAccount) {
        viewModelScope.launch {
            container.removeAccountUseCase(account.email)
            if (_selectedAccountFilter.value == account.email) {
                _selectedAccountFilter.value = null
            }
            _driveStatusMessage.value = "Disconnected ${account.email} (Drive files untouched)."
        }
    }

    // ---- Core Drive Actions ----

    fun createFolder(name: String) {
        val active = activeAccount.value ?: return
        val parentId = _breadcrumbs.value.lastOrNull()?.id ?: active.rootFolderId
        viewModelScope.launch {
            val token = requireToken(active.email) ?: return@launch
            when (val res = container.fileRepository.createFolder(active.email, token, name, parentId)) {
                is AppResult.Success -> _driveStatusMessage.value = "Created folder \"${res.data.name}\"."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun uploadFile(context: Context, uri: Uri) {
        val active = activeAccount.value ?: return
        val parentId = _breadcrumbs.value.lastOrNull()?.id ?: active.rootFolderId
        viewModelScope.launch {
            val resolver = context.contentResolver
            val (displayName, sizeBytes) = resolveUriMetadata(context, uri)
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val transferId = UUID.randomUUID().toString()
            container.transferRepository.upsert(
                TransferItem(
                    id = transferId,
                    direction = TransferDirection.UPLOAD,
                    status = TransferStatus.QUEUED,
                    fileName = displayName,
                    mimeType = mimeType,
                    accountEmail = active.email,
                    localUri = uri.toString(),
                    parentFolderId = parentId,
                    totalBytes = sizeBytes,
                ),
            )
            TransferScheduler.enqueue(context, transferId)
            _driveStatusMessage.value = "Queued upload: \"$displayName\" (see Transfers)."
        }
    }

    fun downloadFile(context: Context, file: DriveFile, destinationUri: Uri) {
        viewModelScope.launch {
            val transferId = UUID.randomUUID().toString()
            container.transferRepository.upsert(
                TransferItem(
                    id = transferId,
                    direction = TransferDirection.DOWNLOAD,
                    status = TransferStatus.QUEUED,
                    fileName = file.name,
                    mimeType = file.mimeType,
                    accountEmail = file.accountEmail,
                    localUri = destinationUri.toString(),
                    driveFileId = file.id,
                    totalBytes = file.sizeBytes,
                ),
            )
            TransferScheduler.enqueue(context, transferId)
            _driveStatusMessage.value = "Queued download: \"${file.name}\" (see Transfers)."
        }
    }

    fun pauseTransfer(context: Context, item: TransferItem) {
        viewModelScope.launch {
            TransferScheduler.cancel(context, item.id)
            container.transferRepository.updateStatus(item.id, TransferStatus.PAUSED)
        }
    }

    fun resumeOrRetryTransfer(context: Context, item: TransferItem) {
        viewModelScope.launch {
            container.transferRepository.updateStatus(
                id = item.id,
                status = TransferStatus.QUEUED,
                errorMessage = null,
            )
            TransferScheduler.enqueue(context, item.id)
        }
    }

    fun cancelTransfer(context: Context, item: TransferItem) {
        viewModelScope.launch {
            TransferScheduler.cancel(context, item.id)
            container.transferRepository.updateStatus(item.id, TransferStatus.CANCELLED)
        }
    }

    fun clearCompletedTransfers() {
        viewModelScope.launch {
            container.transferRepository.clearCompleted()
        }
    }

    fun refreshGallery(context: Context) {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                DeviceMediaScanner(context).scanEligibleFiles()
                    .filter { it.mimeType.startsWith("image/") || it.mimeType.startsWith("video/") }
                    .map { c ->
                        GalleryMediaItem(
                            key = "local_${c.contentUri}",
                            displayName = c.displayName,
                            mimeType = c.mimeType,
                            sizeBytes = c.sizeBytes,
                            modifiedTimeMillis = c.modifiedSeconds * 1000L,
                            isVideo = c.mimeType.startsWith("video/"),
                            localUri = c.contentUri.toString(),
                            relativePath = c.relativePath,
                        )
                    }
            }
            _localMedia.value = items
        }
    }

    fun deleteGalleryItems(context: Context, items: List<GalleryMediaItem>) {
        viewModelScope.launch {
            var deletedCount = 0
            for (item in items) {
                val driveEmail = item.driveAccountEmail
                val driveFileId = item.driveFileId
                if (!driveEmail.isNullOrBlank() && !driveFileId.isNullOrBlank()) {
                    val token = container.authClient.getOrRefreshAccessToken(driveEmail)
                    if (!token.isNullOrBlank()) {
                        container.fileRepository.trashFile(driveEmail, token, driveFileId)
                        deletedCount++
                    }
                }
                val localUri = item.localUri
                if (!localUri.isNullOrBlank()) {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.delete(Uri.parse(localUri), null, null) > 0
                        }.getOrDefault(false)
                    }
                    if (ok) deletedCount++
                }
            }
            refreshGallery(context)
            _driveStatusMessage.value = "Processed deletion for $deletedCount item(s)."
        }
    }

    fun setSafTreeUri(context: Context, uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        _safTreeUri.value = uri
    }

    fun refreshCacheSize(context: Context) {
        viewModelScope.launch {
            _cacheSizeBytes.value = withContext(Dispatchers.IO) {
                directorySize(context.cacheDir)
            }
        }
    }

    @OptIn(coil3.annotation.ExperimentalCoilApi::class)
    fun clearAppCache(context: Context) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = SingletonImageLoader.get(context)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                context.cacheDir?.deleteRecursively()
                context.cacheDir?.mkdirs()
            }
            refreshCacheSize(context)
            _settingsStatusMessage.value = "Cache cleared (accounts & receipts untouched)."
        }
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf(::directorySize) ?: 0L
    }

    fun renameFile(file: DriveFile, newName: String) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (val res = container.fileRepository.renameFile(file.accountEmail, token, file.id, newName)) {
                is AppResult.Success -> _driveStatusMessage.value = "Renamed to \"${res.data.name}\"."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun moveFile(file: DriveFile, newParentId: String) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (
                val res = container.fileRepository.moveFile(
                    accountEmail = file.accountEmail,
                    accessToken = token,
                    fileId = file.id,
                    oldParentId = file.parentId,
                    newParentId = newParentId,
                )
            ) {
                is AppResult.Success -> _driveStatusMessage.value = "Moved \"${res.data.name}\"."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun copyFile(file: DriveFile, newName: String?, targetParentId: String?) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (
                val res = container.fileRepository.copyFile(
                    accountEmail = file.accountEmail,
                    accessToken = token,
                    fileId = file.id,
                    newName = newName,
                    targetParentId = targetParentId,
                )
            ) {
                is AppResult.Success -> _driveStatusMessage.value = "Copied to \"${res.data.name}\"."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun trashFile(file: DriveFile) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (val res = container.fileRepository.trashFile(file.accountEmail, token, file.id)) {
                is AppResult.Success -> _driveStatusMessage.value = "Moved \"${file.name}\" to Trash."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun restoreFile(file: DriveFile) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (val res = container.fileRepository.restoreFile(file.accountEmail, token, file.id)) {
                is AppResult.Success -> _driveStatusMessage.value = "Restored \"${file.name}\"."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun deleteFilePermanently(file: DriveFile) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (
                val res = container.fileRepository.deleteFilePermanently(
                    accountEmail = file.accountEmail,
                    accessToken = token,
                    fileId = file.id,
                )
            ) {
                is AppResult.Success -> _driveStatusMessage.value = "Deleted \"${file.name}\" permanently."
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    fun fetchShareLink(file: DriveFile, onLinkReady: (String) -> Unit) {
        viewModelScope.launch {
            val token = requireToken(file.accountEmail) ?: return@launch
            when (val res = container.fileRepository.fetchShareLink(file.accountEmail, token, file.id)) {
                is AppResult.Success -> onLinkReady(res.data)
                is AppResult.Error -> _driveStatusMessage.value = res.message
            }
        }
    }

    private suspend fun requireToken(email: String): String? {
        val token = container.authClient.getOrRefreshAccessToken(email)
        if (token.isNullOrBlank()) {
            container.accountRepository.markNeedsReauth(email, needsReauth = true)
            _driveStatusMessage.value = "Please re-authorize $email in Drives."
            return null
        }
        return token
    }

    private fun resolveUriMetadata(context: Context, uri: Uri): Pair<String, Long> {
        var name = "upload"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    name = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }
        return name to size
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setDynamicColor(enabled)
        }
    }

    fun setColorPalette(palette: AppColorPalette) {
        viewModelScope.launch {
            container.preferencesRepository.setColorPalette(palette)
        }
    }

    fun setCardStyle(style: AppCardStyle) {
        viewModelScope.launch {
            container.preferencesRepository.setCardStyle(style)
        }
    }

    fun setLanguageTag(tag: String) {
        viewModelScope.launch {
            container.preferencesRepository.setLanguageTag(tag)
        }
    }

    fun setHideInternalRecentFolders(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setHideInternalRecentFolders(enabled)
        }
    }

    fun runBackupHealthCheck() {
        if (_isCheckingHealth.value) return
        viewModelScope.launch {
            _isCheckingHealth.value = true
            _healthStatusMessage.value = null
            val receipts = withContext(Dispatchers.IO) {
                container.backupRepository.getAllVerifiedReceipts()
            }
            val liveKeys = allDriveFiles.value
                .filter { !it.isTrashed }
                .map { "${it.accountEmail.lowercase()}_${it.id}" }
                .toSet()
            val syncedEmails = accounts.value.map { it.email }.toSet()
            val report = withContext(Dispatchers.Default) {
                BackupHealthEvaluator.evaluate(
                    receipts = receipts,
                    liveDriveFileKeys = liveKeys,
                    syncedAccountEmails = syncedEmails,
                )
            }
            _backupHealthReport.value = report
            _isCheckingHealth.value = false
            _healthStatusMessage.value = if (report.issueCount == 0) {
                "All ${report.healthyCount} backed-up files look healthy."
            } else {
                "Found ${report.missingReceipts.size} missing file(s) on synced Drives."
            }
        }
    }

    fun clearStaleReceiptsAndRebackup(context: Context, missing: List<BackupReceipt>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                missing.forEach { r ->
                    container.backupRepository.deleteReceipt(r.md5Hash, r.sizeBytes)
                }
            }
            _healthStatusMessage.value = "Cleared ${missing.size} stale receipt(s). Starting backup…"
            startPooledBackup(context)
            runBackupHealthCheck()
        }
    }

    fun rebalanceFileToAccount(file: DriveFile, target: DriveAccount) {
        if (_isRebalancing.value) return
        viewModelScope.launch {
            _isRebalancing.value = true
            _rebalanceStatusMessage.value = "Streaming \"${file.name}\" → ${target.email}…"
            val srcToken = requireToken(file.accountEmail)
            val dstToken = requireToken(target.email)
            if (srcToken.isNullOrBlank() || dstToken.isNullOrBlank()) {
                _rebalanceStatusMessage.value = "Re-authorize both Drives first."
                _isRebalancing.value = false
                return@launch
            }

            // Stream directly Drive -> Drive via bounded in-memory pipe (zero temp file on disk).
            // Never trash the source copy unless BOTH download & upload succeed with verified byte size.
            val (downloadResult, uploadResult) = withContext(Dispatchers.IO) {
                val pipeIn = java.io.PipedInputStream(64 * 1024)
                val pipeOut = java.io.PipedOutputStream(pipeIn)
                val dlDeferred = kotlinx.coroutines.CompletableDeferred<AppResult<Long>>()

                val dlJob = launch(Dispatchers.IO) {
                    val res = try {
                        container.fileRepository.downloadFile(
                            accessToken = srcToken,
                            file = file,
                            openOutputStream = { pipeOut },
                        )
                    } catch (e: Exception) {
                        AppResult.Error(e.localizedMessage ?: "Download stream interrupted.")
                    } finally {
                        runCatching { pipeOut.flush() }
                        runCatching { pipeOut.close() }
                    }
                    dlDeferred.complete(res)
                }

                val upRes = try {
                    container.fileRepository.uploadFile(
                        accountEmail = target.email,
                        accessToken = dstToken,
                        name = file.name,
                        mimeType = file.mimeType,
                        parentId = target.rootFolderId,
                        sizeBytes = file.sizeBytes,
                        openInputStream = { pipeIn },
                    )
                } catch (e: Exception) {
                    AppResult.Error(e.localizedMessage ?: "Upload stream failed.")
                } finally {
                    // Closing pipeIn immediately unblocks dlJob if upload exits early (prevents deadlock).
                    runCatching { pipeIn.close() }
                }

                if (upRes is AppResult.Error && dlJob.isActive) {
                    dlJob.cancel()
                }
                val dlRes = if (dlDeferred.isCompleted) {
                    dlDeferred.await()
                } else {
                    dlJob.join()
                    if (dlDeferred.isCompleted) dlDeferred.await()
                    else AppResult.Error("Download stream cancelled.")
                }
                dlRes to upRes
            }

            when {
                downloadResult is AppResult.Error -> {
                    // Source stays untouched; clean up any partial copy written to destination Drive.
                    if (uploadResult is AppResult.Success) {
                        container.fileRepository.trashFile(target.email, dstToken, uploadResult.data.id)
                    }
                    _rebalanceStatusMessage.value =
                        "Move aborted (original kept safe): ${downloadResult.message}"
                }

                uploadResult is AppResult.Error -> {
                    _rebalanceStatusMessage.value =
                        "Move failed (original kept safe): ${uploadResult.message}"
                }

                downloadResult is AppResult.Success && uploadResult is AppResult.Success -> {
                    val expectedSize = file.sizeBytes
                    val dlBytes = downloadResult.data
                    val uploadedBytes = uploadResult.data.sizeBytes
                    val sizeVerified = expectedSize > 0L &&
                        dlBytes == expectedSize &&
                        (uploadedBytes <= 0L || uploadedBytes == expectedSize)
                    if (sizeVerified) {
                        container.fileRepository.trashFile(file.accountEmail, srcToken, file.id)
                        _rebalanceStatusMessage.value =
                            "Moved \"${file.name}\" to ${target.email} (verified, old copy moved to Trash)."
                    } else if (expectedSize <= 0L) {
                        _rebalanceStatusMessage.value =
                            "Copied \"${file.name}\" to ${target.email} (source kept safe because file size could not be verified)."
                    } else {
                        container.fileRepository.trashFile(target.email, dstToken, uploadResult.data.id)
                        _rebalanceStatusMessage.value =
                            "Move aborted due to size mismatch (original kept safe)."
                    }
                }
            }
            _isRebalancing.value = false
        }
    }

    fun enqueueBackgroundSync(context: Context) {
        DriveSyncScheduler.enqueueImmediateSync(context)
        _driveStatusMessage.value = "Background sync scheduled."
    }

    fun observeBackupWorker(context: Context) {
        viewModelScope.launch {
            BackupScheduler.observeBackupWork(context).collect { infos ->
                val info = infos.firstOrNull() ?: return@collect
                val data = if (info.state == WorkInfo.State.RUNNING) info.progress else info.outputData
                val isRunning = info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED
                val statusFallback = when (info.state) {
                    WorkInfo.State.ENQUEUED -> if (backupPreferences.value.wifiOnly) {
                        "Waiting for Wi-Fi connection…"
                    } else {
                        "Waiting for network connection…"
                    }
                    WorkInfo.State.RUNNING -> "Backing up files…"
                    WorkInfo.State.SUCCEEDED -> "Backup complete."
                    WorkInfo.State.FAILED -> "Backup failed."
                    WorkInfo.State.CANCELLED -> "Backup stopped."
                    WorkInfo.State.BLOCKED -> "Backup waiting…"
                }
                _backupProgress.value = BackupProgress(
                    isRunning = isRunning,
                    uploadedCount = data.getInt(PooledBackupWorker.KEY_UPLOADED, 0),
                    skippedDuplicates = data.getInt(PooledBackupWorker.KEY_SKIPPED, 0),
                    failedCount = data.getInt(PooledBackupWorker.KEY_FAILED, 0),
                    totalDiscovered = data.getInt(PooledBackupWorker.KEY_TOTAL, 0),
                    currentFileName = data.getString(PooledBackupWorker.KEY_CURRENT_FILE).orEmpty(),
                    currentAccountEmail = data.getString(PooledBackupWorker.KEY_CURRENT_ACCOUNT).orEmpty(),
                    statusText = data.getString(PooledBackupWorker.KEY_STATUS) ?: statusFallback,
                    allAccountsFull = data.getBoolean(PooledBackupWorker.KEY_ALL_FULL, false),
                )
            }
        }
    }

    fun setWifiOnly(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            container.backupRepository.setWifiOnly(enabled)
            val prefs = container.backupRepository.observePreferences().first()
            if (prefs.autoBackupSchedule != AutoBackupSchedule.OFF) {
                BackupScheduler.configureAutoBackup(
                    context = context,
                    schedule = prefs.autoBackupSchedule,
                    wifiOnly = enabled,
                    requireCharging = prefs.requireCharging,
                )
            }
            // If a backup job is currently queued waiting for Wi-Fi and user allowed Mobile Data,
            // replace the queued job immediately so it starts instead of staying stuck.
            if (!enabled) {
                val existing = BackupScheduler.observeBackupWork(context).first()
                if (existing.any { it.state == WorkInfo.State.ENQUEUED }) {
                    BackupScheduler.startBackup(context, wifiOnly = false, replaceExisting = true)
                }
            }
        }
    }

    fun setSkipVideosOnMobileData(enabled: Boolean) {
        viewModelScope.launch {
            container.backupRepository.setSkipVideosOnMobileData(enabled)
        }
    }

    fun setOnlySelectedFolders(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            container.backupRepository.setOnlySelectedFolders(enabled)
            refreshBackupFolders(context)
        }
    }

    fun setRequireCharging(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            container.backupRepository.setRequireCharging(enabled)
            val prefs = container.backupRepository.observePreferences().first()
            if (prefs.autoBackupSchedule != AutoBackupSchedule.OFF) {
                BackupScheduler.configureAutoBackup(
                    context = context,
                    schedule = prefs.autoBackupSchedule,
                    wifiOnly = prefs.wifiOnly,
                    requireCharging = enabled,
                )
            }
        }
    }

    fun setAutoBackupSchedule(context: Context, schedule: AutoBackupSchedule) {
        viewModelScope.launch {
            container.backupRepository.setAutoBackupSchedule(schedule)
            val prefs = container.backupRepository.observePreferences().first()
            BackupScheduler.configureAutoBackup(
                context = context,
                schedule = schedule,
                wifiOnly = prefs.wifiOnly,
                requireCharging = prefs.requireCharging,
            )
            _settingsStatusMessage.value = if (schedule == AutoBackupSchedule.OFF) {
                "Scheduled auto-backup turned off."
            } else {
                "Scheduled auto-backup set to ${schedule.label}."
            }
        }
    }

    fun refreshBackupFolders(context: Context) {
        viewModelScope.launch {
            val rules = container.backupRepository.getFolderRules()
            val onlySelected = backupPreferences.value.onlySelectedFolders
            val detected = withContext(Dispatchers.IO) {
                DeviceMediaScanner(context).detectDeviceFolders(
                    folderRules = rules,
                    onlySelectedFolders = onlySelected,
                )
            }
            _detectedFolders.value = detected
        }
    }

    fun toggleBackupFolderRule(context: Context, folder: DetectedDeviceFolder, included: Boolean) {
        viewModelScope.launch {
            container.backupRepository.upsertFolderRule(
                BackupFolderRule(
                    folderKey = folder.folderKey,
                    displayName = folder.displayName,
                    isIncluded = included,
                    isCustomSaf = folder.isCustomSaf,
                    safTreeUri = folder.safTreeUri,
                ),
            )
            // Update state list instantaneously (no slow rescan on every toggle!).
            _detectedFolders.value = _detectedFolders.value.map {
                if (it.folderKey == folder.folderKey) it.copy(isIncluded = included) else it
            }
        }
    }

    fun bulkSetBackupFolders(context: Context, folders: List<DetectedDeviceFolder>, included: Boolean) {
        viewModelScope.launch {
            if (folders.isEmpty()) return@launch
            val rules = folders.map { f ->
                BackupFolderRule(
                    folderKey = f.folderKey,
                    displayName = f.displayName,
                    isIncluded = included,
                    isCustomSaf = f.isCustomSaf,
                    safTreeUri = f.safTreeUri,
                )
            }
            container.backupRepository.upsertFolderRules(rules)
            val keySet = folders.map { it.folderKey }.toSet()
            _detectedFolders.value = _detectedFolders.value.map {
                if (it.folderKey in keySet) it.copy(isIncluded = included) else it
            }
        }
    }

    fun applyBackupFolderPreset(context: Context, matchNamesLower: Set<String>) {
        viewModelScope.launch {
            val all = _detectedFolders.value
            if (all.isEmpty()) return@launch
            // Switch to strict whitelist mode so new random folders stay excluded!
            container.backupRepository.setOnlySelectedFolders(true)
            val rules = all.map { f ->
                val nameLower = f.displayName.lowercase()
                val keyLower = f.folderKey.lowercase()
                val matched = matchNamesLower.any { target ->
                    nameLower == target || keyLower.endsWith("/$target") || keyLower == target
                }
                BackupFolderRule(
                    folderKey = f.folderKey,
                    displayName = f.displayName,
                    isIncluded = matched,
                    isCustomSaf = f.isCustomSaf,
                    safTreeUri = f.safTreeUri,
                )
            }
            container.backupRepository.upsertFolderRules(rules)
            _detectedFolders.value = all.mapIndexed { idx, f ->
                f.copy(isIncluded = rules[idx].isIncluded)
            }
        }
    }

    fun addBackupFoldersToSelection(context: Context, matchNamesLower: Set<String>) {
        viewModelScope.launch {
            val all = _detectedFolders.value
            if (all.isEmpty()) return@launch
            val toAdd = all.filter { f ->
                val nameLower = f.displayName.lowercase()
                val keyLower = f.folderKey.lowercase()
                !f.isIncluded && matchNamesLower.any { target ->
                    nameLower == target || keyLower.endsWith("/$target") || keyLower == target
                }
            }
            if (toAdd.isEmpty()) return@launch
            val rules = toAdd.map { f ->
                BackupFolderRule(
                    folderKey = f.folderKey,
                    displayName = f.displayName,
                    isIncluded = true,
                    isCustomSaf = f.isCustomSaf,
                    safTreeUri = f.safTreeUri,
                )
            }
            container.backupRepository.upsertFolderRules(rules)
            val addKeys = toAdd.map { it.folderKey }.toSet()
            _detectedFolders.value = all.map { f ->
                if (f.folderKey in addKeys) f.copy(isIncluded = true) else f
            }
        }
    }

    fun addCustomBackupSafFolder(context: Context, treeUri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val key = "saf:$treeUri"
        val display = treeUri.lastPathSegment?.substringAfterLast(':', "Custom folder") ?: "Custom folder"
        viewModelScope.launch {
            container.backupRepository.upsertFolderRule(
                BackupFolderRule(
                    folderKey = key,
                    displayName = display,
                    isIncluded = true,
                    isCustomSaf = true,
                    safTreeUri = treeUri.toString(),
                ),
            )
            refreshBackupFolders(context)
        }
    }

    fun removeCustomBackupSafFolder(context: Context, folder: DetectedDeviceFolder) {
        viewModelScope.launch {
            container.backupRepository.deleteFolderRule(folder.folderKey)
            refreshBackupFolders(context)
        }
    }

    fun refreshFreeUpCandidates(context: Context) {
        viewModelScope.launch {
            val verifiedReceipts = container.backupRepository.getAllVerifiedReceipts()
            val scanner = DeviceMediaScanner(context)
            val safeList = withContext(Dispatchers.IO) {
                FreeUpEligibility.filterEligible(
                    receipts = verifiedReceipts,
                    localFileExists = { uri -> scanner.localUriExists(uri) },
                ).map { receipt ->
                        FreeUpCandidate(
                            md5Hash = receipt.md5Hash,
                            sizeBytes = receipt.sizeBytes,
                            localUri = receipt.localUri,
                            displayName = receipt.displayName,
                            mimeType = receipt.mimeType,
                            isVideo = receipt.mimeType.startsWith("video/"),
                            driveAccountEmail = receipt.driveAccountEmail,
                            driveFileId = receipt.driveFileId,
                            folderName = receipt.folderName,
                        )
                    }
            }
            _freeUpCandidates.value = safeList
            _freeUpStatusMessage.value = null
        }
    }

    fun setFreeUpStatus(message: String?) {
        _freeUpStatusMessage.value = message
    }

    fun deleteLegacyLocalCopies(context: Context, candidates: List<FreeUpCandidate>) {
        viewModelScope.launch {
            var freedBytes = 0L
            var removedCount = 0
            withContext(Dispatchers.IO) {
                for (item in candidates) {
                    val ok = runCatching {
                        context.contentResolver.delete(Uri.parse(item.localUri), null, null) > 0
                    }.getOrDefault(false)
                    if (ok) {
                        removedCount++
                        freedBytes += item.sizeBytes
                    }
                }
            }
            _freeUpStatusMessage.value = "Freed ${com.ksm.cloudpool.core.common.ByteFormat.format(freedBytes)} ($removedCount local copies removed; Drive untouched)."
            refreshFreeUpCandidates(context)
            refreshGallery(context)
        }
    }

    fun startPooledBackup(
        context: Context,
        overrideWifiOnly: Boolean? = null,
        replaceExisting: Boolean = false,
    ) {
        val useWifiOnly = overrideWifiOnly ?: backupPreferences.value.wifiOnly
        BackupScheduler.startBackup(
            context = context,
            wifiOnly = useWifiOnly,
            replaceExisting = replaceExisting || overrideWifiOnly != null,
        )
    }

    fun stopPooledBackup(context: Context) {
        BackupScheduler.stopBackup(context)
    }

    fun setLowQuotaThresholdBytes(bytes: Long) {
        viewModelScope.launch {
            container.accountHealthMonitor.setLowQuotaThresholdBytes(bytes)
        }
    }

    fun syncMasterIndex(passphrase: String?) {
        val active = activeAccount.value ?: return
        viewModelScope.launch {
            _indexStatusMessage.value = "Uploading Master Index…"
            val token = requireToken(active.email) ?: run {
                _indexStatusMessage.value = "Re-authorize ${active.email} to sync index."
                return@launch
            }
            when (val res = container.masterIndexManager.exportAndUploadIndex(active, token, passphrase)) {
                is AppResult.Success -> _indexStatusMessage.value =
                    "Master Index saved (${res.data} receipts) on ${active.email}."
                is AppResult.Error -> _indexStatusMessage.value = res.message
            }
        }
    }

    fun restoreMasterIndex(passphrase: String?) {
        viewModelScope.launch {
            _indexStatusMessage.value = "Searching connected Drives for Master Index…"
            val list = container.accountRepository.getAccounts()
            when (
                val res = container.masterIndexManager.findAndRestoreIndex(
                    accounts = list,
                    getAccessToken = { email -> container.authClient.getOrRefreshAccessToken(email) },
                    passphrase = passphrase,
                )
            ) {
                is AppResult.Success -> _indexStatusMessage.value =
                    "Restored ${res.data} backup receipt(s) into local dedup index."
                is AppResult.Error -> _indexStatusMessage.value = res.message
            }
        }
    }

    fun scanDuplicates(context: Context, tab: CleanerTab) {
        duplicateScanJob?.cancel()
        duplicateScanJob = viewModelScope.launch {
            _isScanningDuplicates.value = true
            _cleanerStatusMessage.value = null
            val rules = container.backupRepository.getFolderRules()
            val scanner = DuplicateCleanerScanner(context)
            when (tab) {
                CleanerTab.EXACT -> {
                    val groups = withContext(Dispatchers.IO) { scanner.scanExactDuplicates(rules) }
                    _exactDuplicateGroups.value = groups
                }
                CleanerTab.SIMILAR -> {
                    val groups = withContext(Dispatchers.IO) { scanner.scanSimilarPhotos(rules) }
                    _similarDuplicateGroups.value = groups
                }
            }
            _isScanningDuplicates.value = false
        }
    }

    fun deleteCleanerItemsLegacy(context: Context, items: List<CleanerMediaItem>, tab: CleanerTab) {
        viewModelScope.launch {
            var freed = 0L
            var removed = 0
            withContext(Dispatchers.IO) {
                for (item in items) {
                    val ok = runCatching {
                        context.contentResolver.delete(Uri.parse(item.uri), null, null) > 0
                    }.getOrDefault(false)
                    if (ok) {
                        removed++
                        freed += item.sizeBytes
                    }
                }
            }
            _cleanerStatusMessage.value = "Deleted $removed duplicate(s) (${com.ksm.cloudpool.core.common.ByteFormat.format(freed)} saved)."
            scanDuplicates(context, tab)
            refreshGallery(context)
        }
    }

    fun setCleanerStatus(message: String?) {
        _cleanerStatusMessage.value = message
    }

    // ---- App Lock & Vault Actions ----

    fun onAppBackgrounded() {
        lastBackgroundedAtMillis = android.os.SystemClock.elapsedRealtime()
        // Immediately wipe decrypted temp Vault files when leaving the app.
        container.vaultDriveManager.wipeAllDecryptedTempFiles()
    }

    fun onAppForegrounded() {
        val prefs = appLockPreferences.value
        val shouldLock = PinSecurity.shouldRelock(
            appLockEnabled = prefs.isEnabled,
            backgroundedAtMillis = lastBackgroundedAtMillis,
            nowMillis = android.os.SystemClock.elapsedRealtime(),
            timeoutMillis = prefs.timeout.millis,
            relockImmediatelyOnBackground = prefs.timeout.relockOnBackground,
        )
        if (shouldLock) {
            _isAppLocked.value = true
            lockVault()
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.securityRepository.setAppLockEnabled(enabled)
            if (!enabled) _isAppLocked.value = false
        }
    }

    fun updatePinAttemptState(failedAttempts: Int, lockedUntilMillis: Long) {
        viewModelScope.launch {
            container.securityRepository.setPinAttemptState(failedAttempts, lockedUntilMillis)
        }
    }

    fun setAppLockPin(pin: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val hashed = withContext(Dispatchers.Default) { PinSecurity.hashPin(pin) }
            container.securityRepository.setPinHash(hashed)
            container.securityRepository.setAppLockEnabled(true)
            container.securityRepository.setPinAttemptState(0, 0L)
            _settingsStatusMessage.value = "Fallback PIN saved (PBKDF2 hashed)."
            onComplete()
        }
    }

    fun setLockTimeout(timeout: LockTimeout) {
        viewModelScope.launch { container.securityRepository.setLockTimeout(timeout) }
    }

    fun setLockScope(scope: LockScope) {
        viewModelScope.launch { container.securityRepository.setLockScope(scope) }
    }

    fun setVaultScreenVisible(visible: Boolean) {
        _isVaultScreenVisible.value = visible
    }

    fun acceptVaultWarning() {
        viewModelScope.launch { container.securityRepository.setVaultWarningAccepted(true) }
    }

    fun createVaultPassphrase(passphrase: String) {
        if (_isVaultBusy.value) return
        if (passphrase.length < 6) {
            _vaultStatusMessage.value = "Use at least 6 characters for your Vault passphrase."
            return
        }
        val gen = vaultLockGeneration
        viewModelScope.launch {
            _isVaultBusy.value = true
            val result = runCatching {
                val recoveryKey = VaultRecoveryKey.generateKey()
                val (verifier, wrapped) = withContext(Dispatchers.Default) {
                    PinSecurity.hashPin(passphrase) to VaultRecoveryKey.wrapPassphrase(passphrase, recoveryKey)
                }
                Triple(recoveryKey, verifier, wrapped)
            }
            result.onSuccess { (recoveryKey, verifier, wrapped) ->
                container.securityRepository.setVaultPassphraseAndRecovery(verifier, wrapped)
                if (gen == vaultLockGeneration) {
                    _vaultPassphraseMemory.value = passphrase
                    _generatedRecoveryKey.value = recoveryKey
                    _vaultStatusMessage.value = "Vault unlocked. Save your Master Recovery Key now!"
                }
            }.onFailure { err ->
                _vaultStatusMessage.value = err.localizedMessage ?: "Failed to create Vault passphrase."
            }
            _isVaultBusy.value = false
        }
    }

    fun generateNewVaultRecoveryKey() {
        if (_isVaultBusy.value) return
        val pass = _vaultPassphraseMemory.value ?: return
        val gen = vaultLockGeneration
        viewModelScope.launch {
            _isVaultBusy.value = true
            val result = runCatching {
                val recoveryKey = VaultRecoveryKey.generateKey()
                val wrapped = withContext(Dispatchers.Default) {
                    VaultRecoveryKey.wrapPassphrase(pass, recoveryKey)
                }
                recoveryKey to wrapped
            }
            result.onSuccess { (recoveryKey, wrapped) ->
                container.securityRepository.setVaultRecoveryWrappedPassphrase(wrapped)
                if (gen == vaultLockGeneration && _vaultPassphraseMemory.value != null) {
                    _generatedRecoveryKey.value = recoveryKey
                }
            }.onFailure { err ->
                _vaultStatusMessage.value = err.localizedMessage ?: "Failed to generate Recovery Key."
            }
            _isVaultBusy.value = false
        }
    }

    fun dismissGeneratedRecoveryKey() {
        _generatedRecoveryKey.value = null
    }

    fun recoverVaultWithKey(recoveryKey: String, onResult: (Boolean) -> Unit) {
        val wrapped = appLockPreferences.value.vaultRecoveryWrappedPassphrase
        if (wrapped.isNullOrBlank()) {
            onResult(false)
            return
        }
        val gen = vaultLockGeneration
        viewModelScope.launch {
            val passphrase = withContext(Dispatchers.Default) {
                runCatching { VaultRecoveryKey.unwrapPassphrase(wrapped, recoveryKey) }.getOrNull()
            }
            if (passphrase != null && gen == vaultLockGeneration) {
                _vaultPassphraseMemory.value = passphrase
                _vaultStatusMessage.value = "Vault recovered via Master Recovery Key!"
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun unlockVaultPassphrase(passphrase: String, onResult: (Boolean) -> Unit) {
        val verifier = appLockPreferences.value.vaultPassphraseVerifier
        if (verifier.isNullOrBlank()) {
            onResult(false)
            return
        }
        val gen = vaultLockGeneration
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) {
                PinSecurity.verifyPin(passphrase, verifier)
            }
            if (ok && gen == vaultLockGeneration) {
                _vaultPassphraseMemory.value = passphrase
                _vaultStatusMessage.value = null
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun lockVault() {
        vaultLockGeneration++
        _vaultPassphraseMemory.value = null
        _generatedRecoveryKey.value = null
        container.vaultDriveManager.wipeAllDecryptedTempFiles()
    }

    fun wipeDecryptedVaultTemp() {
        container.vaultDriveManager.wipeAllDecryptedTempFiles()
    }

    fun encryptAndUploadVaultFile(context: Context, uri: Uri) {
        val active = activeAccount.value ?: return
        val pass = _vaultPassphraseMemory.value ?: return
        viewModelScope.launch {
            _isVaultBusy.value = true
            val (name, _) = resolveUriMetadata(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            _vaultStatusMessage.value = "Encrypting & uploading \"$name\"…"

            val token = requireToken(active.email)
            if (token.isNullOrBlank()) {
                _isVaultBusy.value = false
                _vaultStatusMessage.value = "Please re-authorize ${active.email} in Drives."
                return@launch
            }

            val res = withContext(Dispatchers.IO) {
                container.vaultDriveManager.encryptAndUpload(
                    account = active,
                    accessToken = token,
                    sourceUri = uri,
                    displayName = name,
                    mimeType = mime,
                    passphrase = pass,
                )
            }
            when (res) {
                is AppResult.Success -> {
                    container.securityRepository.saveVaultItem(res.data)
                    _vaultStatusMessage.value = "Encrypted \"$name\" → ${res.data.obfuscatedName}"
                }
                is AppResult.Error -> _vaultStatusMessage.value = res.message
            }
            _isVaultBusy.value = false
        }
    }

    fun decryptVaultItemForViewing(item: VaultItem, onReady: (Uri) -> Unit) {
        if (_isVaultBusy.value) return
        val pass = _vaultPassphraseMemory.value ?: return
        val gen = vaultLockGeneration
        viewModelScope.launch {
            _isVaultBusy.value = true
            _vaultStatusMessage.value = "Decrypting \"${item.displayName}\" into secure temp cache…"
            val token = requireToken(item.driveAccountEmail)
            if (token.isNullOrBlank()) {
                _isVaultBusy.value = false
                _vaultStatusMessage.value = "Re-authorize ${item.driveAccountEmail} in Drives."
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                container.vaultDriveManager.downloadAndDecryptToTemp(item, token, pass)
            }
            _isVaultBusy.value = false
            if (gen != vaultLockGeneration || _vaultPassphraseMemory.value == null) {
                container.vaultDriveManager.wipeAllDecryptedTempFiles()
                return@launch
            }
            when (res) {
                is AppResult.Success -> {
                    _vaultStatusMessage.value = null
                    onReady(Uri.fromFile(res.data))
                }
                is AppResult.Error -> _vaultStatusMessage.value = res.message
            }
        }
    }

    fun deleteVaultItem(item: VaultItem) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val token = container.authClient.getOrRefreshAccessToken(item.driveAccountEmail)
            if (token.isNullOrBlank()) {
                _vaultStatusMessage.value = "Re-authorize ${item.driveAccountEmail} before deleting so Drive copy isn't orphaned."
                _isVaultBusy.value = false
                return@launch
            }
            when (val res = container.fileRepository.trashFile(item.driveAccountEmail, token, item.driveFileId)) {
                is AppResult.Success -> {
                    container.securityRepository.deleteVaultItem(item.id)
                    _vaultStatusMessage.value = "Deleted \"${item.displayName}\" from Vault."
                }
                is AppResult.Error -> {
                    _vaultStatusMessage.value = "Couldn't trash encrypted Drive file: ${res.message}"
                }
            }
            _isVaultBusy.value = false
        }
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.updatePreferencesDataStore.setAutoCheckEnabled(enabled)
        }
    }

    fun checkForUpdates(manual: Boolean) {
        if (_isCheckingUpdates.value) return
        viewModelScope.launch {
            val prefs = container.updatePreferencesDataStore.observe().first()
            val now = System.currentTimeMillis()
            if (!manual && !UpdateCheckThrottle.shouldAutoCheck(
                    autoCheckEnabled = prefs.autoCheckEnabled,
                    lastCheckedAtMillis = prefs.lastCheckedAtMillis,
                    nowMillis = now,
                )
            ) {
                return@launch
            }

            _isCheckingUpdates.value = true
            if (manual) _updateStatusMessage.value = "Checking GitHub Releases…"

            val result = container.updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
            container.updatePreferencesDataStore.recordCheckTime(now)
            _isCheckingUpdates.value = false

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val isDismissed = !manual && prefs.dismissedTag == result.info.tagName
                    if (!isDismissed) {
                        _availableUpdate.value = result.info
                    }
                    _updateStatusMessage.value = "Update ${result.info.tagName} is available."
                }

                is UpdateCheckResult.UpToDate -> {
                    if (manual) {
                        _updateStatusMessage.value = "CloudPool v${result.currentVersion} is up to date."
                    }
                }

                is UpdateCheckResult.Error -> {
                    if (manual) {
                        _updateStatusMessage.value = result.message
                    }
                }

                UpdateCheckResult.Skipped -> Unit
            }
        }
    }

    fun dismissUpdateDialog(rememberDismissal: Boolean) {
        val tag = _availableUpdate.value?.tagName
        _availableUpdate.value = null
        if (rememberDismissal && !tag.isNullOrBlank()) {
            viewModelScope.launch {
                container.updatePreferencesDataStore.dismissTag(tag)
            }
        }
    }

    fun downloadUpdateApk(context: Context, info: AppUpdateInfo) {
        val id = GitHubUpdateChecker.enqueueApkDownload(context, info)
        _updateStatusMessage.value = if (id != null) {
            "Downloading ${info.apkName ?: info.tagName} via DownloadManager…"
        } else {
            "Could not start download. Try opening GitHub instead."
        }
        _availableUpdate.value = null
    }

    suspend fun getFile(accountEmail: String, fileId: String): DriveFile? =
        container.fileRepository.getFileById(accountEmail, fileId)

    suspend fun getAccessTokenForEmail(email: String): String? =
        container.authClient.getOrRefreshAccessToken(email)

    private data class FilesQueryState(
        val mode: FilesViewMode,
        val query: String,
        val accountFilter: String?,
        val active: DriveAccount?,
        val crumbs: List<FolderBreadcrumb>,
    )

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
