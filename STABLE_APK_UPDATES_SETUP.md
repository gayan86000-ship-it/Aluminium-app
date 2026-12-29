# Stable APK signing setup (Android phone)

This repository is public. Never commit a keystore or paste its contents into an issue, pull request, chat, or source file. Store only the Base64 keystore in GitHub Actions Secrets.

## 1. Create the signing key on your own Android phone

Install Termux from its official F-Droid/GitHub source, open it, then run:

```sh
pkg update -y
pkg install openjdk-17 coreutils -y
mkdir -p ~/alawala-signing
cd ~/alawala-signing
keytool -genkeypair -v -keystore alawala-upload.jks -storetype JKS -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Alawala Aluminium,O=Alawala Aluminium,C=LK"
base64 -w 0 alawala-upload.jks > alawala-keystore-base64.txt
```

Keep `alawala-upload.jks` in a safe private backup. Do not share it publicly. The current build workflow expects this exact alias and the password `android`; for a stronger production release, use a separately configured release key and passwords.

## 2. Add the GitHub Actions secret

1. Open the repository: https://github.com/gayan86000-ship-it/Aluminium-app
2. Go to Settings → Secrets and variables → Actions → New repository secret.
3. Name: `ALAWALA_DEBUG_KEYSTORE_BASE64`
4. Open `alawala-keystore-base64.txt` in Termux, copy its entire one-line contents, and paste it as the secret value.
5. Save the secret.

Do not put the Base64 text in a GitHub file or commit.

## 3. Verify

After the secret is saved, the next workflow build restores the same signing certificate. The workflow increments the Android version code on each run. Until the secret is configured, the workflow deliberately retains its temporary-key fallback and warns that the resulting APK cannot be relied on for in-place updates.

## First transition

The signing certificate of the APK already installed on the phone may differ from this new stable key. Export an app backup and keep it somewhere safe before the one-time switch. If Android rejects the first update due to a signature mismatch, reinstall may be required; uninstall only after verifying the backup. Once the stable key is in use, later APKs signed with it can update the installed app without uninstalling.

## Important limitation

This sets up repeatable signing for compatible APK updates. It does not yet add an automatic in-app update downloader; that is a separate feature and needs a reliable APK release/download location and Android's package-install permission flow.
