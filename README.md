<div align="center">

<img src="docs/banner.svg" alt="CloudPool Banner" width="100%" />

<br />

<p>
  <a href="https://github.com/karansauna21/CloudPool/releases/latest">
    <img src="https://img.shields.io/github/v/release/karansauna21/CloudPool?style=for-the-badge&color=1565C0&label=Release" alt="Latest Release" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-Apache--2.0-00838F?style=for-the-badge" alt="Apache 2.0 License" />
  </a>
  <img src="https://img.shields.io/badge/API-26%2B-4CAF50?style=for-the-badge" alt="Min SDK 26" />
  <img src="https://img.shields.io/badge/Target%20SDK-36-1976D2?style=for-the-badge" alt="Target SDK 36" />
  <img src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.2.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3" />
</p>

<h3>Pool multiple Google Drive accounts into one fast, private Android workspace.</h3>

<p>
  <a href="https://github.com/karansauna21/CloudPool/releases/latest"><strong>⬇️ Download Latest APK</strong></a>
  &nbsp;•&nbsp;
  <a href="SETUP_DRIVE.md">Google Drive Setup</a>
  &nbsp;•&nbsp;
  <a href="PRIVACY.md">Privacy Policy</a>
  &nbsp;•&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
  &nbsp;•&nbsp;
  <a href="https://github.com/karansauna21/CloudPool/issues">Report a Bug</a>
</p>

</div>

---

## ✨ Why CloudPool?

Managing files across multiple free **15 GB** Google Drive accounts is frustrating. **CloudPool** connects your Google accounts **directly on-device** (no backend server, no `.env`, no tracking) and treats them like one unified storage pool — e.g., **`15 GB + 15 GB + 15 GB = 45 GB`**.

| Feature | What It Does |
| :--- | :--- |
| **🔐 Direct Multi-Account Auth** | Sign in directly via **Google Play Services Identity Authorization API** with Drive scope. Always opens the system account picker so adding a second account never silently reuses the first. |
| **📊 Combined Storage Pool** | Live combined storage bar across all connected accounts alongside per-account quota bars, active switching, and safe local-only disconnect. |
| **☁️ Smart Pooled Backup** | Streams **1,000+ photos, videos, audio, PDFs, docs, APKs & archives** directly to `CloudPool Backup/` subfolders with **zero temporary staging copies** on disk. |
| **🧬 Global MD5 Deduplication** | Global Room receipt table indexed by `(md5Hash, sizeBytes)` — if `photo1.jpg` is already verified on Drive 1, Drives 2 and 3 automatically skip it. |
| **🔁 Auto-Failover Pool** | Automatically switches to the next connected Google account with free space when an account hits HTTP `403` `storageQuotaExceeded` (or HTTP `507`), stopping cleanly only when all accounts are full. |
| **🖼️ Unified Gallery** | Local `MediaStore` + backed-up Drive media with `All` / `Photos` / `Videos` tabs, multi-select, share, delete, **256 MB offline thumbnail disk cache**, and per-tile account badges. |
| **📁 Drive + Local / SAF Browser** | Incremental Drive Changes API sync + full CRUD (browse, create folder, upload, download/export, rename, move, copy, trash, restore, permanent delete, share link) AND a SAF browser with grid/list toggle, sorting, conflict resolution, and **Zip-Slip-safe ZIP extraction**. |
| **⏱️ Persistent Transfers Queue** | WorkManager-backed queue with active/completed/failed filters, pause, resume, cancel, retry, Wi-Fi-only toggle, foreground `dataSync` notifications, and exponential backoff. |
| **🎬 Built-in Viewers** | Pinch-to-zoom image viewer (`1x–5x`), **Media3 ExoPlayer** video/audio player (local & authenticated Drive streaming), and lightweight text/code viewer with line numbers & soft-wrap. |
| **🎨 Material 3 & True AMOLED** | System, Light, Dark, and pure **`#000000` AMOLED** themes with Android 12+ dynamic wallpaper colors and monochrome adaptive icon support. |
| **🗓️ Scheduled Auto-Backup & Folder Rules** | Periodic Daily/Weekly WorkManager backups (Wi-Fi-only, optional charging, battery-not-low) plus per-folder include/exclude toggles and custom SAF trees. |
| **🧹 Verified Free Up Space & Cleaner** | Reclaims phone storage only for strictly verified backups (Drive untouched), plus SHA-256 exact & dHash similar duplicate cleaner keeping at least one original safe. |
| **♻️ Master Index Reinstall Protection** | Optional AES-256-GCM encrypted JSON catalog synced to `CloudPool Backup/.index/` so a new phone immediately remembers existing Drive backups. |
| **🔒 App Lock & Encrypted Vault** | Biometric + PBKDF2 PIN lock (`FLAG_SECURE`) and streaming client-side **AES-256-GCM** encrypted Vault under `CloudPool Backup/Vault/` with instant temp wipe. |
| **🗓️ Timeline, i18n & Glance Widget** | Month/Year Gallery timeline + smart filter chips, **English / ਪੰਜਾਬੀ / हिन्दी** localization, and Material 3 Home Screen storage widget with quick **Backup Now**. |
| **🔔 Account Health & GitHub Updater** | Low-quota & re-auth alerts with Drives badge, plus a zero-tracking **GitHub Releases in-app updater** with SHA-256 checksum preview and `DownloadManager` support. |
| **🔎 Global Search, Rebalancer & Health Check** | Search across all Drives + phone, find biggest files with 1-tap Drive-to-Drive rebalance streaming, and verify backup receipts against live Drive indexes. |
| **🏛️ Ancient & Warm Theme Palettes** | 6 curated palettes (**Royal Amber**, **Terracotta Clay**, **Temple Jade**, **Lapis & Parchment**, **Rosewood Sepia**, **Classic**), 3 card styles, 6-category Settings hub, and zero-blink instant language switching. |

---

## 🏗️ How It Works

```mermaid
flowchart LR
    Phone["Phone Storage / MediaStore"] -->|"64 KB Streaming MD5\n(No temp copy)"| Dedup["Global Dedup Receipt DB\n(md5Hash + sizeBytes)"]
    Dedup -->|"Already verified?\nSkip across all Drives"| Done["Skipped Duplicate"]
    Dedup -->|"New file"| Pool["BackupAccountPool\n(Active first, then largest free)"]
    Pool -->|"HTTP 403 quotaExceeded"| Pool
    Pool --> D1["Google Drive #1\n(15 GB)"]
    Pool --> D2["Google Drive #2\n(15 GB)"]
    Pool --> D3["Google Drive #3\n(15 GB)"]
```

- **RAM-only OAuth tokens:** Access tokens live strictly in `AccessTokenCache` (memory only) and refresh silently via Play Services.
- **Offline Room v6 index:** Persists only account identity, quota, active state, sync cursors (`changesPageToken`), file metadata, dedup receipts, folder rules, vault item metadata, and transfer queue.
- **Automatic subfolder sorting:** `CloudPool Backup/` → `Screenshots`, `Images`, `Videos`, `Music`, `PDFs`, `Docs`, `Apps`, `Archives` (automatically skips hidden dot-folders, caches, `Android/data`, and `Android/obb`).

---

## 📥 Download & Install

1. Go to **[GitHub Releases](https://github.com/karansauna21/CloudPool/releases/latest)**.
2. Download **`CloudPool-v3.0.3.apk`** (and optional `.sha256` checksum to verify integrity).
3. Install the APK on Android **8.0 (API 26)** or newer.
4. *(If building your own signed APK, follow [SETUP_DRIVE.md](SETUP_DRIVE.md) to register your keystore's SHA-1 in Google Cloud Console.)*

> **Verify APK checksum (optional):**
> ```bash
> sha256sum -c CloudPool-v3.0.3.apk.sha256
> ```

---

## 🔒 Privacy & Security

- **Zero backend server:** CloudPool talks directly from your phone to `www.googleapis.com` over HTTPS.
- **Zero disk-persisted tokens:** OAuth tokens are never stored in Room, DataStore, or logs.
- **Safe disconnect:** Removing an account clears only local cache, index, and receipts — **your Google Drive files are never deleted**.
- **Archive safety:** ZIP extraction enforces canonical-path Zip-Slip protection plus entry and size caps.
- Full details: **[PRIVACY.md](PRIVACY.md)**.

---

## 🧰 Tech Stack & Modular Architecture

| Layer | Libraries / Versions |
| :--- | :--- |
| **Language & UI** | Kotlin `2.2.21` · Jetpack Compose BOM `2025.12.00` · Material 3 |
| **Build & SDK** | AGP `8.13.0` · Gradle `8.13` · `minSdk 26` · `compileSdk / targetSdk 36` · JVM `17` |
| **Storage & Sync** | Room `2.8.0` (KSP, exported schemas `1–6`) · DataStore `1.1.7` · WorkManager `2.11.0` |
| **Security & UX** | AndroidX Biometric `1.1.0` · AppCompat `1.7.1` (`en`/`pa`/`hi`) · Jetpack Glance `1.1.1` |
| **Network & Auth** | OkHttp `4.12.0` · Kotlinx Serialization `1.9.0` · Play Services Auth `21.5.1` |
| **Media & Images** | Media3 ExoPlayer `1.8.0` · Coil `3.3.0` (256 MB offline disk cache) |

```text
CloudPool/
├── app/                   # Entry point, splash, NavHost, AppContainer DI, validateReleaseSigning
├── core/
│   ├── common/            # BackupClassifier, SafeArchiveExtractor, MimeTypes, ByteFormat
│   └── designsystem/      # Material 3 theme (System/Light/Dark/AMOLED) & shared UI components
├── domain/                # Pure Kotlin models, repos, BackupAccountPool, GlobalDedupChecker
├── data/                  # Room v4 + migrations, Drive API v3, Play Services Auth, Workers
└── feature/               # login · home · gallery · files · backup · transfers · drives · player · settings
```

---

## 🛠️ Local Build & Testing

### Prerequisites
- JDK 17, Android SDK (API 36), and Android Studio (or CLI).
- Google Cloud project configured per **[SETUP_DRIVE.md](SETUP_DRIVE.md)**.

### Commands
```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run all JVM unit tests (classification, folder rules, dedup, failover, Free Up eligibility, Master Index, Vault, SemVer updater & Zip-Slip)
./gradlew :core:common:test :domain:test testDebugUnitTest

# Export Room schemas
./gradlew :data:kspDebugKotlin

# Run Room migration test (requires connected device/emulator)
./gradlew :data:connectedAndroidTest

# Build signed release APK (requires keystore.properties or signing env vars)
cp keystore.properties.example keystore.properties
./gradlew :app:assembleRelease
```

Release builds automatically run `:app:validateReleaseSigning` and fail cleanly if signing credentials or the keystore file are missing. Automated signed releases are published via [`.github/workflows/release.yml`](.github/workflows/release.yml) whenever a `v*` tag is pushed.

---

## 🤝 Contributing & License

- Found a bug or have a feature idea? Open an issue using our [Bug Report](.github/ISSUE_TEMPLATE/bug_report.md) or [Feature Request](.github/ISSUE_TEMPLATE/feature_request.md) template.
- Licensed under the **[Apache License 2.0](LICENSE)** — Copyright © 2026 **KSM / CloudPool**.
