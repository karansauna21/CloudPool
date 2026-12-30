# CloudPool

Native Android app built with Kotlin and Jetpack Compose that pools multiple Google Drive accounts into one unified, privacy-first cloud storage and backup workspace.

## Key Features
- **Direct Google Login (No Backend Server):** Sign in on-device using Google Play Services Identity Authorization API with the Google Drive scope. Add multiple Google accounts via the system account picker so adding a second account never silently reuses the first.
- **Combined Storage Pool:** View combined capacity across all connected accounts (e.g., `15 GB + 15 GB + 15 GB = 45 GB`) alongside individual per-account storage bars.
- **Smart Pooled Phone Backup:** Streams 1,000+ photos, videos, audio, PDFs, docs, APKs, and archives directly to `CloudPool Backup/` subfolders (`Screenshots`, `Images`, `Videos`, `Music`, `PDFs`, `Docs`, `Apps`, `Archives`) with zero temporary staging copies on disk. Skips hidden dot-folders, caches, `Android/data`, and `Android/obb`.
- **Global Deduplication:** Room receipt table indexed globally by `(md5Hash, sizeBytes)` across all accounts and jobs. If a file is verified on Drive 1, Drives 2 and 3 automatically skip it.
- **Auto-Failover (45 GB Pool Effect):** Automatically switches to the next connected Google account with free space when an account hits HTTP `403` `storageQuotaExceeded` (or HTTP `507`), stopping cleanly only when all accounts are full.
- **Unified Gallery:** Local `MediaStore` + backed-up Drive media with `All` / `Photos` / `Videos` tabs, multi-select, share, delete, offline Coil thumbnail disk caching, and backup account badges.
- **Cloud & Local/SAF File Browser:** Incremental Drive Changes API sync, full Drive CRUD (browse, create folder, upload, download/export, rename, move, copy, trash, restore, permanent delete, share link), plus a SAF local browser with grid/list toggle, sorting, copy/cut/paste conflict resolution, and Zip-Slip-safe ZIP extraction.
- **Persistent Transfers Queue:** WorkManager-backed queue showing active/completed/failed uploads & downloads with pause, cancel, retry, and exponential backoff.
- **Built-in Viewers:** Zoomable image viewer (pinch, pan, double-tap), Media3 ExoPlayer video/audio player, and lightweight text/code viewer with line numbers and wrap toggle.
- **Material 3 Theming:** System, Light, Dark, and true **AMOLED (`#000000`)** modes with Android 12+ dynamic colors.

## Download APK
Download the latest signed APK from **GitHub Releases**:

> `https://github.com/karansauna21/CloudPool/releases/latest`

*(To build your own APK, see [SETUP_DRIVE.md](SETUP_DRIVE.md) to register your SHA-1 fingerprint.)*

## Privacy
- **No backend server & no `.env` secrets:** CloudPool communicates directly between your phone and Google Drive API v3 over HTTPS.
- **Tokens stay in memory only:** OAuth access tokens are cached strictly in RAM (`AccessTokenCache`) and refreshed silently via Google Play Services. Only account identity, quota metadata, active state, and sync cursors are stored in Room.
- **Safe disconnect:** Disconnecting an account clears only local cache, index, receipts, and the local account row — files on Google Drive are **never** deleted.

## Tech Stack & Architecture
- **App ID / Namespace:** `com.ksm.cloudpool` · **Version:** `1.0.0` (`versionCode = 1`)
- **SDK / JVM:** `minSdk 26` · `compileSdk 36` · `targetSdk 36` · JVM `17`
- **Stack:** Kotlin `2.2.21`, Jetpack Compose (BOM `2025.12.00`), Material 3, Room `2.8.0` (KSP, exported schemas `1–4`), WorkManager `2.11.0`, DataStore `1.1.7`, Coil `3.3.0`, Media3 ExoPlayer `1.8.0`, OkHttp `4.12.0`, Kotlinx Serialization `1.9.0`, Play Services Auth `21.5.1`

```text
CloudPool/
├── app/                # Entry point, splash, navigation, AppContainer DI, release signing guard
├── core/
│   ├── common/         # Pure Kotlin helpers (BackupClassifier, SafeArchiveExtractor, MimeTypes)
│   └── designsystem/   # Material 3 theme (System/Light/Dark/AMOLED) & shared UI components
├── domain/             # Pure Kotlin models, repo interfaces, BackupAccountPool, GlobalDedupChecker
├── data/               # Room v4 + migrations, DataStore, Drive REST v3, Play Services Auth, Workers
└── feature/            # login, home, gallery, files, backup, transfers, drives, player, settings
```

## Local Build & Verification
1. **Google Cloud setup:** Follow [SETUP_DRIVE.md](SETUP_DRIVE.md) to enable the Google Drive API and register your Android OAuth client (`com.ksm.cloudpool` + SHA-1).
2. **Build debug APK:**
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`
3. **Run unit tests & export Room schemas:**
   ```bash
   ./gradlew :core:common:test :domain:test :data:kspDebugKotlin
   ```
4. **Release builds (signing required):**
   Copy [keystore.properties.example](keystore.properties.example) to `keystore.properties` (gitignored) and fill in your credentials, or export `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. Release builds run `:app:validateReleaseSigning` and fail cleanly if credentials are missing:
   ```bash
   ./gradlew :app:assembleRelease
   ```
5. **Room migration test (device/emulator required):**
   ```bash
   ./gradlew :data:connectedAndroidTest
   ```

## License
Licensed under the **Apache License 2.0**. See [LICENSE](LICENSE) for full details.
Copyright 2026 KSM / CloudPool.
