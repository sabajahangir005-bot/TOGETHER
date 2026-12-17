# Android APK Build & Permanent GitHub Release Guide

## 1. Local Debug APK Verified in AI Studio
- **App Name**: `TOGETHER`
- **Application ID**: `com.aistudio.together.gpvkmx`
- **Debug APK Path**: `app/build/outputs/apk/debug/app-debug.apk`
- **Signing Scheme**: APK Signature Scheme v2 (`CN=Android Debug`)
  - **SHA-1**: `1E:E4:19:25:83:67:22:20:94:13:E5:BA:A9:CB:F9:1A:71:64:DC:94`
  - **SHA-256**: `60:D4:63:23:6C:33:DD:BA:6A:1C:E7:59:AF:AE:0E:A1:3C:BC:90:15:EB:7A:02:B8:CE:79:69:02:84:6C:42:AF`

---

## 2. Permanent Direct APK Download URL (`sabajahangir005-bot/TOGETHER`)
The workflow in `.github/workflows/android-build.yml` works dynamically for any compatible Android project (auto-reading `applicationId` and `app_name`) and automatically creates/updates a rolling **`latest` GitHub Release** containing `app-debug.apk`.

Once you push/publish your project to `sabajahangir005-bot/TOGETHER` and the **Android APK Build & GitHub Release** workflow completes (~3–5 minutes), your **permanent direct APK download URL** is:

```text
https://github.com/sabajahangir005-bot/TOGETHER/releases/latest/download/app-debug.apk
```

- **Releases Page**: `https://github.com/sabajahangir005-bot/TOGETHER/releases`
- **Actions Status**: `https://github.com/sabajahangir005-bot/TOGETHER/actions`

Every time you push new commits to `main` or `master`, GitHub Actions automatically rebuilds, runs unit tests, and replaces `app-debug.apk` under the `latest` release tag—so this download link **never changes**.

---

## 3. GitHub Repository Secrets (Optional / Project-Specific)
Under **GitHub Repository -> Settings -> Secrets and variables -> Actions**:

1. **`GOOGLE_SERVICES_JSON`** *(Required only for Firebase apps if `app/google-services.json` is not committed to the repo)*
   ```bash
   base64 -w 0 app/google-services.json
   ```
2. **`DEBUG_KEYSTORE_BASE64`** *(Optional—automatically falls back to `debug.keystore.base64` if committed, or generates a fresh debug keystore)*
   ```bash
   base64 -w 0 debug.keystore
   ```
3. **`ENV_FILE_BASE64`** *(Optional—only if your project reads API keys from `.env` via Secrets Gradle Plugin)*
   ```bash
   base64 -w 0 .env
   ```
4. **Release Signing Secrets** *(Optional—if added, the workflow also publishes `releases/latest/download/app-release.apk`)*:
   - `KEYSTORE_BASE64`: Base64-encoded upload `.jks` keystore (`alias: upload`)
   - `STORE_PASSWORD`: Keystore password
   - `KEY_PASSWORD`: Key password

---

## 4. Installing the APK on Android
1. Open the permanent release download link (`.../releases/latest/download/app-debug.apk`) directly on your Android phone or download it from your GitHub repository's **Releases** page.
2. Tap the downloaded `app-debug.apk` file and allow **"Install unknown apps"** for your browser or file manager if prompted.
3. Tap **Install** and launch the app.
