# Pocketbook
Open this directory in Android Studio with JDK 17 and Android SDK 35. Sync Gradle and run on Android 8 or newer. Initial build dependency downloads require internet. The app itself requests no permissions.

Create a folder with a unique password. Folder names are visible. Add a person and save before switching apps or going back. Attach files from local storage at the bottom of the profile. Re-enter your folder password after selecting a file. Save a copy exports an unencrypted file for viewing in other apps. Originals remain wherever you selected them.

Folder records use PBKDF2-HMAC-SHA256 and AES-256-GCM. No password recovery. Clearing app data or uninstalling deletes the vaults. There is no full backup feature. The supplied APK is a test build with a temporary signing key. For ongoing use build with your own signing key before storing important data. A differently signed build cannot update the test APK in place.
