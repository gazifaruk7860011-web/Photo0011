# Gallery Backup Pro

Gallery Backup Pro is an Android app that backs up photos and videos the user allows it to access to a private Telegram chat or channel.

## Features
- Setup screen for Telegram Bot Token and destination Chat ID.
- Explicit consent before media upload.
- Android MediaStore access using Android's runtime media permissions.
- Background backup using WorkManager (Android may defer background work; periodic work has a minimum 15-minute interval).
- Duplicate tracking by media type and MediaStore ID.
- Uploads stream from the content URI; media larger than 49 MiB is skipped.
- Bot token is stored with AndroidX EncryptedSharedPreferences.
- Stop button cancels scheduled backup work.

## Requirements
- Android 6.0 (API 23) or newer.
- Internet connection.
- A Telegram bot and a private chat/channel ID. For a channel, add the bot as an administrator with permission to post messages.

## Build APK
The GitHub Actions workflow at `.github/workflows/android.yml` builds a debug APK on every push to `main` and on manual dispatch.

1. Open the repository's **Actions** tab.
2. Select **Build Android APK**.
3. Open the latest successful run.
4. Download the **Gallery-Backup-Pro-debug** artifact.
5. Extract the ZIP to get `app-debug.apk`.

You can also open the project in Android Studio (with Android SDK 35 and JDK 17) and run `gradle assembleDebug`.

## Important limitations
- This app backs up only media Android makes accessible through MediaStore and for which the user granted permission. Android 14+ may provide access only to selected photos/videos.
- It cannot recover permanently deleted files or bypass Android permissions.
- WorkManager is not an exact real-time scheduler; Android battery and background restrictions can delay backups.
- Telegram Bot API upload limits apply. Files over 49 MiB are skipped by this app.
- Upload status is not yet shown as a detailed per-file progress screen. Failed uploads are retried by WorkManager.
- Keep the bot token private. Anyone who obtains it may control the bot.

## Privacy
Media is uploaded to the Telegram destination configured by the user. The app does not upload until the user accepts the consent checkbox and starts backup. The app does not include analytics or an advertising SDK.
