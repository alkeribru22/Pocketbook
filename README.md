# Pocketbook

Pocketbook is an offline Android notebook for keeping contact details, notes and documents together. Create a folder for family, for example, and open a profile to find a birthday, a pet’s name or a document someone shared with you.

**[Download Pocketbook for Android (APK)](https://raw.githubusercontent.com/alkeribru22/Pocketbook/v1.0/downloads/Pocketbook.apk)** · Android 8.0 or newer · Test build

Open the APK on your phone to install it. This build has not been tested on an Android device or emulator. Try sample data first.

## Getting started

1. Choose **New folder** and set a strong password. Each folder has its own password.
2. Tap **Add person**, fill in the details you want and tap **Save person** before switching apps. Search within an unlocked folder by name or notes.
3. Use **Attach document** to save a local copy of a file up to 8 MB. Unlock again after the file picker closes. **Save a copy** exports an unencrypted file.

## Privacy and storage

Pocketbook requires no account or internet permission. It encrypts profiles and attachments with AES-256-GCM using a key derived from your password with PBKDF2-HMAC-SHA256. Folder names remain visible. Folders lock when the app stops. Only store information you have permission to keep.

**There is no password recovery or full backup.** Uninstalling the app or clearing its data deletes your folders. Original files and exported copies remain outside Pocketbook.

## Build from source

Open the project in Android Studio with JDK 17 and Android SDK 35. Sync Gradle and run the app, or use `./gradlew assembleDebug`. Initial dependency downloads require internet.

The test APK uses a temporary signing key. A build signed with a different key cannot update it in place. Use your own stable signing key before relying on the app for long-term storage.
