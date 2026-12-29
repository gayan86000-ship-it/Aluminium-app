# Google Drive Auto Backup setup

The app's backup exporter already produces a complete JSON backup. The feature branch now includes a small Drive API uploader that creates or replaces a single file named `AlawalaAluminium_AutoBackup.json` in the signed-in user's Drive.

## Required Google Cloud setup before enabling sign-in

1. Use a Google Cloud project controlled by the app owner.
2. Enable **Google Drive API** for that project.
3. Configure the OAuth consent screen for the app and add the owner's Google account as a test user while the app is in Testing.
4. Create an **OAuth client ID for Android** with package name:
   `com.aistudio.alawalaaluminium.mzkqrw`
5. Register the SHA-1 signing certificate fingerprint for the exact APK signing key used for the build.
6. Request only the Drive scope:
   `https://www.googleapis.com/auth/drive.file`

## Important implementation notes

- The user must approve Google authorization in the Android app. Never ask for or store the user's Google password.
- Do not commit OAuth client secrets, private keys, service-account JSON, or signing credentials.
- The Drive uploader uses the user's OAuth access token and uploads the app's JSON backup. It does not currently schedule background work or perform OAuth sign-in/token renewal.
- Automatic background backup must only be enabled after a supported reauthorization/token-refresh design is in place and tested on a real device.
- Keep the current Room database and manual Backup & Restore flow intact. Do not change database schema as part of this feature.

## Current status

The Drive upload client is a foundation only. The app is not yet connected to Google Drive, and no automatic backups are being uploaded until OAuth authorization, scheduling, and device testing are completed.
