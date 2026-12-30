# Google Drive Sign-In Setup (`com.ksm.cloudpool`)

CloudPool uses **Google Play Services Identity Authorization API** directly on-device. You do **not** need a backend server, a `.env` file, or a `google-services.json` file.

---

## Step 1: Create a Google Cloud Project
1. Open [Google Cloud Console](https://console.cloud.google.com/) and sign in.
2. Click the **Project dropdown** at the top-left → **New Project**.
3. Name it `CloudPool` and click **Create**.
4. Select the new **CloudPool** project from the dropdown.

## Step 2: Enable the Google Drive API
1. Go to **APIs & Services → Library**.
2. Search for **Google Drive API**.
3. Select **Google Drive API** and click **Enable**.

## Step 3: Configure OAuth Consent Screen (Google Auth Platform)
1. Go to **Google Auth Platform** (or **APIs & Services → OAuth consent screen**) → **Get started**.
2. **App Information:**
   - App name: `CloudPool`
   - User support email: your email address
3. **Audience:** Choose **External**.
4. **Contact Information:** Enter your developer contact email.
5. Accept the policy terms and click **Create**.

### Add the Drive Scope
1. Open **Data Access** (or **Scopes → Add or remove scopes**).
2. Add this exact scope under **Manually add scopes**:
   ```text
   https://www.googleapis.com/auth/drive
   ```
3. Click **Add to table → Update → Save**.

### Add Test Users (Required While in Testing Mode)
1. Open **Audience** (or **Test users**).
2. Keep Publishing status as **Testing** while developing.
3. Click **+ Add users** and add **every** Gmail account you plan to connect to CloudPool (1st, 2nd, 3rd account, etc.).
4. Click **Save**.

## Step 4: Get Your APK Signing SHA-1 Fingerprint
Google verifies your app using its package name (`com.ksm.cloudpool`) and the SHA-1 fingerprint of the keystore signing the APK.

- **Debug keystore (local builds):**
  ```bash
  keytool -list -v -alias androiddebugkey \
    -keystore ~/.android/debug.keystore \
    -storepass android -keypass android
  ```
- **Release keystore (`.jks` / `.keystore`):**
  ```bash
  keytool -list -v -alias <your-key-alias> \
    -keystore /path/to/your-release.jks
  ```
- **Android Studio shortcut:** Gradle panel → `CloudPool` → `app` → `Tasks` → `android` → `signingReport`.

Copy the `SHA1:` value (e.g., `AA:BB:CC:...`).

> **Note:** Debug and Release builds use different keystores and therefore different SHA-1 fingerprints. Register a separate Android OAuth Client ID for each keystore you distribute.

## Step 5: Register the Android OAuth 2.0 Client ID
1. Go to **Google Auth Platform → Clients** (or **APIs & Services → Credentials**).
2. Click **+ Create Client** (or **+ Create Credentials → OAuth client ID**).
3. **Application type:** `Android`
4. **Name:** `CloudPool Android` (or `CloudPool Debug` / `CloudPool Release`)
5. **Package name:** *(exact spelling)*
   ```text
   com.ksm.cloudpool
   ```
6. **SHA-1 certificate fingerprint:** Paste your `SHA1` value from Step 4.
7. Click **Create** and close the dialog.

You do **not** need to download or embed any JSON file or client secret into the app — Google Play Services verifies the package name and APK signature automatically at runtime.

---

## Troubleshooting
| Error | Cause & Fix |
|---|---|
| `Google authorization failed (code 10)` | Package name `com.ksm.cloudpool` or **SHA-1** does not match the installed APK's keystore, or Google is still propagating the new client ID (wait 5–10 minutes). |
| `Error 403: access_denied` | The Gmail account is not listed under **Test users** in Step 3. |
| `403: Google Drive API has not been used...` | **Google Drive API** is not enabled on the project linked to your OAuth client. |
| Second account reuses first account | Use **Choose or add Google account** (Login) or **Add** (Drives), which forces the system Google account picker. |
