# Changelog

All notable changes to **CloudPool** (`com.ksm.cloudpool`) will be documented in this file.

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
