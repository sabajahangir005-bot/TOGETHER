# TOGETHER – Global Presence Platform: GitHub Build & Firebase Setup Guide

## Application Identity
- **App Name**: `TOGETHER`
- **Application ID**: `com.aistudio.together.gpvkmx`
- **Debug Keystore Fingerprints (Pre-configured in Firebase)**:
  - **SHA-1**: `1E:E4:19:25:83:67:22:20:94:13:E5:BA:A9:CB:F9:1A:71:64:DC:94`
  - **SHA-256**: `60:D4:63:23:6C:33:DD:BA:6A:1C:E7:59:AF:AE:0E:A1:3C:BC:90:15:EB:7A:02:B8:CE:79:69:02:84:6C:42:AF`

## Required GitHub Repository Secrets
Navigate to **GitHub Repository -> Settings -> Secrets and variables -> Actions** and add:

1. `GOOGLE_SERVICES_JSON` *(Required if `app/google-services.json` is gitignored)*
   - Base64-encoded contents of `app/google-services.json`:
     ```bash
     base64 -w 0 app/google-services.json
     ```
2. `DEBUG_KEYSTORE_BASE64` *(Recommended so Debug APKs preserve the exact registered SHA-1/SHA-256)*
   - Base64-encoded `debug.keystore`:
     ```bash
     base64 -w 0 debug.keystore
     ```
3. **Optional Release Signing Secrets** *(Needed only for signed Release APKs)*:
   - `KEYSTORE_BASE64`: Base64-encoded upload `.jks` keystore (`alias: upload`)
   - `STORE_PASSWORD`: Keystore password
   - `KEY_PASSWORD`: Key password
   - *Note*: Also register your Release Keystore's SHA-1 and SHA-256 in **Firebase Console -> Project Settings -> Your Android App** so Google Sign-In works on release builds.

## Firebase Console Checklist
- **Authentication Providers**: Ensure **Google** is enabled (already configured via `default_web_client_id`). Enable **Phone** in Firebase Authentication Console to allow SMS OTP login/linking on physical devices.
- **App Check**: Play Integrity / reCAPTCHA / Debug provider initialized in `AppCheckHelper.kt` using `recaptcha_site_key` in `app/src/main/res/values/firebase_applet_config.xml`.
- **Firestore Security Rules**: Tested against emulator (`firestore.test.js`) and deployed via `firestore.rules`.

## Downloading & Installing the APK
1. Push changes to `main` or manually trigger **TOGETHER Android CI & APK Build** from the **Actions** tab.
2. Download `together-debug-apk` (or `together-release-apk`) from the workflow run Artifacts section.
3. Transfer `app-debug.apk` to your Android device and allow installation from your browser/file manager.
