# Privacy Policy for CloudPool

**Effective Date:** December 30, 2026  
**Application:** CloudPool (`com.ksm.cloudpool`)  
**Developer:** KSM / CloudPool  
**Repository:** https://github.com/karansauna21/CloudPool

---

## 1. Overview
CloudPool is an open-source, privacy-first native Android application that lets you connect multiple Google Drive accounts and manage or back up your files directly from your device.

**CloudPool does NOT operate any backend server.** There are no developer-owned databases, no analytics trackers, no advertising SDKs, and no third-party data brokers. All Google Drive communication occurs directly between your Android device and Google's official APIs over HTTPS.

---

## 2. Information CloudPool Accesses

### A. Google Account & Google Drive Data
When you choose to sign in using Google Play Services Identity Authorization API, CloudPool requests the following scope:
- `https://www.googleapis.com/auth/drive`

This access is used strictly on your device to:
1. Display your Google account identity (email address, display name, profile photo) and storage quota.
2. Index, browse, search, organize, upload, download, rename, move, copy, trash, restore, permanently delete (only on explicit user confirmation), and share links for files in your Google Drive.
3. Run pooled phone backups into `CloudPool Backup/` subfolders with automatic failover across your connected accounts when storage is full.

### B. Device Media & Files
When you grant Android storage/media permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED`, or `READ_EXTERNAL_STORAGE` on Android 12 and lower), CloudPool reads your device files locally to:
1. Display your unified Gallery (local + backed-up Drive media).
2. Compute streaming MD5 hashes on-device for global deduplication.
3. Stream selected/eligible files directly to your Google Drive without creating temporary staging copies.

For the **Local / SAF Browser**, CloudPool accesses only the specific folders you explicitly grant via Android's Storage Access Framework (`OpenDocumentTree`).

---

## 3. How Tokens & Local Data Are Stored
- **OAuth Access Tokens (RAM Only):** OAuth 2.0 access tokens are cached strictly in volatile device memory (`AccessTokenCache`). They are **never** written to Room, DataStore, SharedPreferences, logs, or external servers, and are refreshed silently through Google Play Services.
- **On-Device SQLite Database (Room):** Stored privately inside the app sandbox (`cloudpool.db`). Contains only:
  - Connected account identity & quota metadata (`email`, `displayName`, `photoUrl`, `totalBytes`, `usedBytes`, `isActive`, sync cursors).
  - Offline file metadata index synced via the Google Drive Changes API.
  - Global deduplication receipts (`md5Hash`, `sizeBytes`, Drive account email, Drive file ID, folder name).
  - Persistent transfer queue items.
- **Preferences (DataStore):** Theme mode (System / Light / Dark / AMOLED), dynamic color setting, and Wi-Fi-only backup preference.
- **Image Cache:** Temporary thumbnail cache stored in app cache storage (can be cleared anytime from **Settings → Clear thumbnail & temp cache**).

---

## 4. Data Sharing & Third Parties
CloudPool **never** sells, rents, shares, or transmits your personal information, media, file metadata, or Google user data to the developer or any third party. Data is exchanged exclusively with **Google APIs** (`www.googleapis.com`) using your own authorized Google accounts.

---

## 5. Limited Use Compliance
CloudPool's use and transfer to any other app of information received from Google APIs will adhere to the [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), including the **Limited Use requirements**.

---

## 6. Deleting Your Data & Disconnecting Accounts
- **Disconnect an Account:** Removing an account inside **Drives → Disconnect** deletes only the local account record, cached file index, in-memory token, and local backup receipts. **Your files on Google Drive are never deleted.**
- **Revoke Google Access:** You can revoke CloudPool's Google Drive access at any time from your [Google Account Permissions page](https://myaccount.google.com/permissions).
- **Clear All Local Data:** Clearing app storage or uninstalling CloudPool permanently removes all local databases, caches, and preferences from your device.

---

## 7. Security
- All network traffic uses HTTPS/TLS directly with Google APIs.
- ZIP extraction enforces strict Zip-Slip path traversal protection and decompression size/entry limits.
- Release APKs are cryptographically signed and published with SHA-256 checksums on GitHub Releases.

---

## 8. Children's Privacy
CloudPool does not knowingly collect data from anyone under 13 and operates entirely locally under the user's own Google account.

---

## 9. Changes & Contact
If this Privacy Policy changes, updates will be published directly in this repository with a revised effective date.

For questions or privacy requests, open an issue at:  
https://github.com/karansauna21/CloudPool/issues
