package com.gallerybackuppro;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.util.HashSet;
import java.util.Set;

public class BackupWorker extends Worker {
    public static final String TAG = "gallery-backup";

    public BackupWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    private android.content.SharedPreferences prefs() throws Exception {
        MasterKey key = new MasterKey.Builder(getApplicationContext())
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
        return EncryptedSharedPreferences.create(
                getApplicationContext(), "secure_settings", key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            android.content.SharedPreferences p = prefs();
            if (!p.getBoolean("consent", false)) return Result.failure();

            String token = p.getString("bot_token", "");
            String chat = p.getString("chat_id", "");
            if (token == null || token.isEmpty() || chat == null || chat.isEmpty()) {
                return Result.failure();
            }

            Set<String> uploaded = new HashSet<>(p.getStringSet("uploaded_ids", new HashSet<>()));
            boolean retry = false;
            boolean anyPermission = false;

            if (canReadImages()) {
                anyPermission = true;
                retry |= scan(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "photo",
                        token, chat, uploaded, p);
            }
            if (canReadVideos()) {
                anyPermission = true;
                retry |= scan(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video",
                        token, chat, uploaded, p);
            }

            if (!anyPermission) return Result.failure();
            return retry ? Result.retry() : Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    private boolean canReadImages() {
        Context context = getApplicationContext();
        if (Build.VERSION.SDK_INT >= 34) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                    == PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                    == PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean canReadVideos() {
        Context context = getApplicationContext();
        if (Build.VERSION.SDK_INT >= 34) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                    == PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                    == PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean scan(Uri collection, String type, String token, String chat,
                         Set<String> uploaded, android.content.SharedPreferences prefs) {
        ContentResolver resolver = getApplicationContext().getContentResolver();
        String[] projection = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DISPLAY_NAME
        };
        boolean retry = false;

        try (Cursor c = resolver.query(collection, projection, null, null,
                MediaStore.MediaColumns.DATE_ADDED + " ASC")) {
            if (c == null) return false;

            int idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
            int sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
            int nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);

            while (c.moveToNext() && !isStopped()) {
                String id = type + ":" + c.getLong(idCol);
                if (uploaded.contains(id)) continue;

                long size = c.getLong(sizeCol);
                if (size <= 0 || size > 49L * 1024L * 1024L) continue;

                Uri item = Uri.withAppendedPath(collection, String.valueOf(c.getLong(idCol)));
                String name = c.getString(nameCol);
                if (name == null) name = "media_" + id;

                boolean ok = TelegramUploader.upload(
                        getApplicationContext(), item, type, name, token, chat);
                if (ok) {
                    uploaded.add(id);
                    prefs.edit().putStringSet("uploaded_ids", new HashSet<>(uploaded)).apply();
                } else {
                    retry = true;
                }
            }
        } catch (SecurityException permissionChanged) {
            // Permissions may be changed while a background job is running.
            return false;
        } catch (Exception e) {
            retry = true;
        }
        return retry;
    }
}
