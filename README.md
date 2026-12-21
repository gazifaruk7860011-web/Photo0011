# Gallery Backup Pro

Android app to back up user-approved photos and videos to a private Telegram chat/channel through a Render-hosted Telegram Local Bot API server.

## Current features
- Setup screen for Telegram Bot Token, destination Chat ID and Render API base URL.
- Consent is required before media upload.
- Android MediaStore image/video access with runtime permission checks, including Android 14 selected-media access.
- Background scheduling with WorkManager and a foreground notification while an upload job is running.
- Duplicate tracking by media type and MediaStore ID.
- Streams original media bytes to Telegram using `sendDocument`.
- Local Bot API uploads are configured up to 1900 MiB per file (Telegram's Local Bot API hard limit is 2000 MB).
- Bot token, Chat ID, consent and Render URL are stored using AndroidX EncryptedSharedPreferences.
- Stop button cancels scheduled backup work.

## Render Local Bot API setup (Free plan)
This repository includes `Dockerfile` and `render.yaml`.

1. Open Render and choose **New + → Blueprint**.
2. Connect this GitHub repository and select branch `main`.
3. Review the service named `photo0011-local-bot-api` and deploy it on the **Free** plan.
4. In the Render service **Environment** page, add:
   - `TELEGRAM_API_ID`: API ID from https://my.telegram.org
   - `TELEGRAM_API_HASH`: API Hash from https://my.telegram.org
5. Save and wait for the service to deploy. Copy its public URL, for example `https://photo0011-local-bot-api.onrender.com`.
6. Keep the API ID and API Hash only in Render Environment variables. Never put them in GitHub, the APK, screenshots or public messages.

Render Free services can sleep after inactivity and have ephemeral storage. The first request after sleep may be delayed, and service restarts may reset server-side local data. This is a best-effort free setup, not 24/7 or production-grade hosting. Do not rely on it as the only copy of important files.

## Telegram bot setup
1. Create a bot with BotFather and keep its Bot Token private.
2. Add the bot as an administrator in the private channel with permission to post messages.
3. Before moving an existing bot from Telegram's hosted Bot API to a Local Bot API server, Telegram requires calling `logOut` on the hosted Bot API. Do this once using the hosted endpoint with your bot token, then wait at least 10 minutes before using the bot on the local server. Do not repeat this step after migration.
4. In the Android app, enter:
   - Bot Token
   - private Chat ID / Channel ID
   - Render service URL (base URL only; do not append `/bot`)
5. Accept the consent checkbox and start backup.

## Build APK
The GitHub Actions workflow at `.github/workflows/android.yml` builds a debug APK on every push to `main` and on manual dispatch.

1. Open the repository's **Actions** tab.
2. Select **Build Android APK**.
3. Open the latest successful run.
4. Download the **Gallery-Backup-Pro-debug** artifact and extract `app-debug.apk`.

Android Studio build requirements: Android SDK 35 and JDK 17. Run `gradle assembleDebug`.

## Important limitations
- Only photos and videos Android exposes through MediaStore are scanned. This version does **not** yet select arbitrary folders or create ZIP backups.
- Android 14+ may grant access only to selected photos/videos.
- Permanently deleted files cannot be recovered; Android permissions are not bypassed.
- WorkManager is not an exact scheduler. Android battery restrictions may defer the next scan.
- The Local Bot API supports files up to 2000 MB; this app skips files above 1900 MiB as a safety margin. Very large uploads depend on network speed, Android foreground-service limits, phone battery and Render availability.
- Render Free may sleep and does not provide persistent disks for this service. Uploads may fail or be delayed while the service wakes or restarts.
- The public Render endpoint is protected by the bot token in the Bot API URL path; anyone who obtains that token can control the bot. Use a dedicated bot and keep the token private.
- Test with a few non-sensitive sample files first. The GitHub Actions output is a debug APK, not a Play Store release build. A release build needs a separately protected signing key.

## Privacy
No media is uploaded until the user checks the consent box and starts backup. Uploads go to the Telegram destination configured by the user. The app has no analytics or advertising SDK.
