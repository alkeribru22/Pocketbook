# Pocketbook

Pocketbook is an offline Android notebook for keeping contact details, notes and documents together. Create a folder for family, for example, and open a profile to find a birthday, a pet’s name or a document someone shared with you.

**[Download Pocketbook 1.2 for Android (APK)](https://raw.githubusercontent.com/alkeribru22/Pocketbook/v1.2/downloads/Pocketbook.apk)** · Android 8.0 or newer · Test build

Open the APK on your phone to install it over v1.0 or v1.1. Do not uninstall the old version or clear its data. This build has not been tested on an Android device or emulator. Try sample data first.

## Getting started

1. Choose **New folder**, enter a name and tap **Create**. No password is required. To lock it later, open the folder and tap **Add password**. Use at least eight characters. Existing v1.0 locks still require the original password.
2. Tap **Add person** and enter a name. The bottom bar stays visible while you scroll. **Save** returns to the list. **Save & add next** opens a blank profile. Save before leaving the app.
3. Tap **Add profile photo** and choose **Take photo** or **Choose from gallery**. This saves the profile first. Protected folders require unlocking again. Pocketbook saves a square profile image up to 512 pixels wide. Camera apps provide a small preview. Use the gallery for a sharper image.
4. Expand sections for contact details, addresses, family, work, education, interests and follow-up dates. **Add custom field** accepts your own labels and values. Search includes custom fields. Dates are notes and do not trigger notifications.
5. Use **Attach document** to save a local copy of a file up to 8 MB. For protected folders, unlock again after the file picker closes. **Save a copy** exports an unencrypted file.

## Privacy and storage

Pocketbook requires no account or internet permission. Anyone with access to the app can read open folders. Their AES-256-GCM content key is stored alongside the records. Adding a password protects the key using PBKDF2-HMAC-SHA256 and AES-GCM. Folder names remain visible. Protected folders lock when the app stops. Only store information you have permission to keep.

**There is no password recovery or full backup.** Uninstalling the app or clearing its data deletes your folders. Original files and exported copies remain outside Pocketbook.

## Build from source

Open the project in Android Studio with JDK 17 and Android SDK 35. Sync Gradle and run the app, or use `./gradlew assembleDebug`. Initial dependency downloads require internet.

The test APK uses a temporary signing key. A build signed with a different key cannot update it in place. Use your own stable signing key before relying on the app for long-term storage.
