# Changelog

All notable changes to **CloudPool** (`com.ksm.cloudpool`) will be documented in this file.

## [3.0.6] - 2027-01-01

### Fixed
- Fixed `PooledBackupWorker` compile error (`updateFileMetadata`) and released clean signed APK build including all `v3.0.5` App Lock, Vault Recovery Key, MediaStore dedup, Master Index encryption safety, and CI security fixes.

---

## [3.0.5] - 2027-01-01

### Added
- **App Lock PIN Recovery Combo:** Added **"Forgot PIN?"** flow on `AppLockScreen` supporting **Device Lock Re-Verify** (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL` on API 30+ / `KeyguardManager` credential confirm on API 26–29) + **Biometric Reset**, plus a **persisted 5-try 30-second brute-force cooldown** (`PinAttemptThrottle`).
- **Encrypted Vault Master Recovery Key:** Zero-knowledge 16-char unambiguous key (`XXXX-XXXX-XXXX-XXXX`) that wraps the Vault passphrase with **AES-256-GCM + PBKDF2-HMAC-SHA256** (`VaultRecoveryKey`). Auto-generated on new Vault setup, creatable anytime inside existing unlocked Vaults, with copy button, confirmation checkbox, and **"Forgot passphrase? Use Recovery Key"** unlock flow that keeps all existing Drive files readable without re-uploading.

### Testing
- Added `VaultRecoveryKeyTest` covering key alphabet/format, case/dash-insensitive wrap/unwrap round-trip, wrong-key failure, and 5-try 30s cooldown policy.

---

## [3.0.4] - 2026-12-31

### Fixed
- **Bottom Navigation Stuck on Drives:** Fixed Navigation Compose state bug (`saveState`/`restoreState` preserving `DrivesRoute` inside `HomeRoute`) so tapping any bottom nav tab (`Home`, `Gallery`, `Files`, `Settings`) switches immediately even when `Drives` is open.
- **Distinct Home Top-Bar Actions:** Separated all 3 top-bar controls — status pill opens **Backup**, alerts bell opens a dedicated **Account Alerts & Health** dialog, and avatar stack opens **Drives**.
- **Stuck Wi-Fi Backup Job:** Turning off `Wi-Fi-only` now replaces any queued `ENQUEUED` backup job immediately so backups start on Mobile Data right away.
- **Updater Prefixed Tag Tolerance:** `SemanticVersion.parse()` now cleanly accepts prefixed tags such as `CloudPool-v3.0.4` in addition to `v3.0.4`.

### Added
- **Selective Backup Folders Overhaul (101+ Folders Fix):** Instant bulk `Select All` / `Deselect All`, **Whitelist Mode (`Only selected folders`)**, search bar, `All` / `Selected` / `≥ 5 MB` filter chips, 1-tap presets (`Camera Only`, `Camera + Shots`, `+ WhatsApp`), selected folders pinned to top, and live count/size summary.
- **Smart Mobile Data Prompt & Data Saver:** Tapping **Backup Now** without Wi-Fi offers *Use Once* / *Always Allow* / *Wait Wi-Fi*, plus a new **Skip videos on Mobile Data** toggle in Settings.
- **Renamed `Local / SAF` → `Phone Files`** in the Files tab for clarity.

---

## [3.0.3] - 2026-12-31

### Added
- **Home Brand Top Bar & Quick Status Pill:** Added a compact header on Home with the `CloudPool` logo, live pool/backup status pill (e.g., `3 · 15.0 TB` or live upload count with color-coded health dot), alerts bell icon with badge count, and overlapping account avatar stack linking straight to Drives.

---

## [3.0.2] - 2026-12-31

### Fixed
- **Crash on Language Selection:** Fixed a crash caused by replacing `LocalContext` with a non-Activity `ContextImpl` from `createConfigurationContext()`. Now overrides only Compose 1.10's `LocalResources` + `LocalConfiguration` while keeping `LocalContext` as the real `MainActivity`, preserving zero-blink instant language switching (`en` / `pa` / `hi`) with full stability for Navigation, Dialogs, ActivityResult, and Biometrics.

---

## [3.0.1] - 2026-12-31

### Security & Reliability
- **Drive Rebalancer Data-Loss & Deadlock Fix:** `rebalanceFileToAccount` now tracks download `AppResult<Long>` via `CompletableDeferred`, closes both ends of the in-memory pipe immediately on exit/failure to prevent deadlocks, cancels the download job on early upload errors, and verifies exact byte size before trashing the source file (auto-trashing any partial copy on destination Drive instead of touching the original).
- **Backup & Transport Hardening:** Disabled Android cloud backup & device transfer (`android:allowBackup="false"`, `android:fullBackupContent="false"`, `data_extraction_rules.xml`) so local DB, backup receipts, PIN hash, and Vault verifier stay strictly on-device, and explicitly blocked cleartext HTTP (`android:usesCleartextTraffic="false"`).
- **Null-Safety Cleanup:** Removed all 12 `!!` non-null assertions across production Kotlin code (`GoogleDriveAuthClient`, `DriveFileRepositoryImpl`, `CloudPoolNavHost`, `GalleryScreen`, `LocalFilesBrowser`, `MediaPlayerScreen`, `SettingsScreen`, `AppLockScreen`, `VaultScreen`).
- **R8 Shrinking & Obfuscation:** Enabled `isMinifyEnabled = true` and `isShrinkResources = true` for release builds with explicit ProGuard rules for Room, Kotlinx Serialization, Navigation Compose, Play Services Auth, OkHttp, Biometric, Glance, WorkManager, and Media3.

---

## [3.0.0] - 2026-12-31

### Fixed
- **Zero-Blink Instant Language Switching:** Replaced Activity-recreating locale switch with reactive DataStore `languageTag` + in-place `CompositionLocalProvider` override so switching English / ਪੰਜਾਬੀ / हिन्दी updates instantly with zero blink or lost scroll position.
- **1-Step Folder Back Navigation:** Added Compose `BackHandler` to both Google Drive (`FilesScreen`) and Local/SAF (`LocalFilesBrowser`) browsers (priority: clear search → switch back to Browse → pop 1 folder → exit to Home). Fixed async account-switch reset wiping `breadcrumbs` and added ancestor-chain reconstruction (`BreadcrumbStack`).
- **Home Recent Files Cleanup:** Excluded folders from `DriveFileDao.observeRecent` and added `RecentFilesFilter` to hide noisy internal/cache names (`datastore`, `mediastore`, `db`, dot-folders) on Home (toggleable in Settings → Maintenance; still visible in Files).
- **Home File & Folder Click Actions:** Tapping a folder on Home opens it directly in the right Drive account under Files; tapping non-previewable files (PDF, ZIP, APK, Docs) opens a Download / Share link dialog.

### Added
- **Settings 6-Category Sub-Pages:** Reorganized Settings into a clean hub with dedicated sub-screens (*Appearance & Language*, *Backup & Storage*, *Accounts & Alerts*, *Privacy & Security*, *Maintenance & Cache*, *Updates & About*) and `BackHandler` navigation.
- **New Theme Palettes & Card Styles:** Added 6 curated palettes (**CloudPool Classic**, **Royal Amber**, **Terracotta Clay**, **Temple Jade**, **Lapis & Parchment**, **Rosewood Sepia**) compatible with Light / Dark / AMOLED, plus **Elevated Soft**, **Outlined Minimal**, and **Gradient Hero** card styles.
- **Google Photos-Inspired Home:** Unified search bar, gradient storage hero with expandable per-Drive mini-bars, quick tools row, horizontal **Recent Photos** thumbnail strip with backup badges, and on-device **Memories** highlight card.
- **Global Unified Search:** Search across all connected Google Drives + local phone media at once with file type, minimum size (`>10 MB`, `>100 MB`), and Drive account filters.
- **Large Files Finder & Drive Rebalancer:** Lists biggest files across all Drives and lets you move a file to the Drive with the most free space via in-memory streaming pipe (zero temp disk copy), trashing the source only after upload succeeds.
- **Backup Health Checker:** Evaluates backup receipts against live synced Drive indexes (skipping disconnected accounts safely) with health score and 1-tap *Clear Stale & Re-backup*.
- **Expanded Localization (`en` / `pa` / `hi`):** Added shared localized strings in `:core:designsystem` for Home, Quick Tools, and Settings hub/sub-pages.

### Testing
- Added `BreadcrumbStackTest`, `RecentFilesFilterTest`, `GlobalSearchMatcherTest`, `DriveRebalancerPlannerTest`, and `BackupHealthEvaluatorTest`.

---

## [2.0.0] - 2026-12-31

### Added
- **GitHub In-App Update Checker:** Lightweight zero-tracking checker calling the public GitHub Releases API (`repos/<owner>/<repo>/releases/latest`, configurable via `BuildConfig` / `strings.xml`). Safe semantic version comparison, daily auto-check toggle, manual "Check for Updates" button in Settings, release notes summary, APK size, SHA-256 checksum preview, and direct APK download via Android `DownloadManager` (or open in GitHub).
- **Scheduled Auto-Backup:** Periodic WorkManager backup (`Off` / `Daily` / `Weekly`) with Wi-Fi-only default, optional charging constraint, battery-not-low enforcement, and last/next run timestamps on Home and Settings.
- **Selective Backup Folder Rules:** Include/exclude detected device folders (Camera, Screenshots, WhatsApp, Downloads, etc.) and custom SAF folder trees, persisted in Room (`backup_folder_rules`, DB v5).
- **Verified "Free Up Space":** Reclaims phone storage safely by offering only local copies backed by a verified `(md5Hash, sizeBytes, driveFileId, driveAccountEmail)` receipt, using `MediaStore.createDeleteRequest` on Android 11+ while keeping Google Drive copies untouched.
- **Master Index Sync (Reinstall Protection):** Compact JSON catalog (`MasterIndexCodec`, optionally AES-256-GCM encrypted) synced to `CloudPool Backup/.index/master_index.json` with conflict-safe merge on restore so fresh installs immediately remember files across all connected Drives.
- **Smart Duplicate & Similar Photo Cleaner:** Background scanner grouping exact duplicates via SHA-256 (size pre-filtered) and near-duplicates via 9×8 dHash perceptual hashing. Pre-selects extra copies while keeping at least one original safe, moving duplicates to Trash via `MediaStore.createTrashRequest`.
- **Re-Auth & Low-Quota Alerts:** Configurable low-space threshold (default 1 GB), throttled notifications, and red count badge on the Drives tab for accounts needing re-consent or running low on storage.
- **App Lock (Biometric + PIN):** `BiometricPrompt` (Fingerprint / Face) with salted PBKDF2-hashed PIN fallback, configurable timeout and lock scope (Whole app / Drives & Vault only), and `FLAG_SECURE` Recents protection.
- **Private Encrypted Vault (Client-Side AES-256-GCM):** Streaming 64 KB encryption/decryption (`CPV1` format) with obfuscated filenames under `CloudPool Backup/Vault/`, Room v6 metadata (`vault_items`), zero-knowledge warning, and immediate secure wipe of decrypted temp files.
- **Photo Timeline & Smart Filters:** Month & Year grouped headers in Gallery, floating scroll date indicator pill, smart filter chips (`All`, `Photos`, `Videos`, `Camera`, `Screenshots`, `WhatsApp`, `Backed Up`, `Not Backed Up` + Drive account chips), and downsampled Coil thumbnails.
- **Multi-Language Support (English, Punjabi, Hindi):** Externalized string resources (`values/`, `values-pa/`, `values-hi/`), `locales_config.xml`, and in-app language picker via `AppCompatDelegate.setApplicationLocales`.
- **Home Screen Widget (Jetpack Glance):** Material 3 adaptive widget showing combined pooled storage usage, connected account count, last backup time, and a quick **Backup Now** button.

### Testing
- Added comprehensive JVM unit tests: `SemanticVersionTest`, `BackupFolderRuleFilterTest`, `FreeUpEligibilityTest`, `MasterIndexCodecTest`, expanded `DuplicateDetectorTest` (real SHA-256 grouping), and expanded `VaultCryptoTest` (corrupted header & empty passphrase rejection).
- Room schemas exported through `v6` (`1.json`–`6.json`).

---

## [1.0.0] - 2026-12-30

### Added
- **Direct Multi-Account Google Drive Auth:** On-device Google Play Services Identity Authorization API with `https://www.googleapis.com/auth/drive` scope (no backend server or `.env`). System account picker guarantees adding a second account never silently reuses the first.
- **In-Memory Token Security:** Room stores only account identity, quota, active state, and sync cursors. OAuth access tokens stay strictly in memory (`AccessTokenCache`).
- **Incremental Drive API v3 Sync:** Offline Room file index synced per account via the Google Drive Changes API with automatic fallback to full sync on expired cursors.
- **Drives Management & Combined Storage Bar:** Per-account quota bars plus combined pooled capacity breakdown (e.g., `15 GB + 15 GB + 15 GB = 45 GB`), account switching, re-auth prompt, and safe local-only disconnect (never deletes Drive files).
- **Core Drive Operations:** Browse folders with breadcrumbs, create folder, streaming upload, SAF download (with Docs/Sheets/Slides export), rename, move, copy, trash, restore, permanent delete, and share link.
- **Smart Pooled Phone Backup:** Zero-copy streaming MD5 + upload directly to `CloudPool Backup/` subfolders (`Screenshots`, `Images`, `Videos`, `Music`, `PDFs`, `Docs`, `Apps`, `Archives`), skipping dot-folders, caches, `Android/data`, and `Android/obb`.
- **Global Deduplication:** Room receipt table indexed globally by `(md5Hash, sizeBytes)` across all accounts and jobs.
- **Auto-Failover Pool:** Automatically switches to the next connected account with available space on HTTP `403` `storageQuotaExceeded` / HTTP `507`.
- **Unified Gallery:** Local + backed-up Drive photos/videos with `All` / `Photos` / `Videos` tabs, multi-select, share, delete, 256 MB Coil offline thumbnail cache, and account badges.
- **Local / SAF File Browser:** Breadcrumbs, grid/list toggle, sorting, search, copy/cut/paste with conflict resolution (`Replace`, `Keep both`, `Skip`), and Zip-Slip-safe ZIP extraction.
- **Persistent Transfers Queue:** WorkManager-backed queue with active/completed/failed filters and pause/resume/cancel/retry actions.
- **Built-in Viewers:** Zoomable image viewer, Media3 ExoPlayer video/audio player, and lightweight text/code viewer with line numbers and soft wrap.
- **Material 3 Theming:** System, Light, Dark, and true AMOLED (`#000000`) modes with Android 12+ dynamic colors.
- **Hardening & Tests:** Unit tests (`BackupClassifierTest`, `SafeArchiveExtractorTest`, `GlobalDedupCheckerTest`, `BackupAccountPoolTest`), Room schema exports `1.json`–`4.json`, `CloudPoolMigrationTest`, Android 13+/14+ permission handling, custom adaptive launcher icon with monochrome layer, and `validateReleaseSigning` Gradle guard.
