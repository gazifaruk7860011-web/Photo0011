package com.gallerybackuppro;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private EditText tokenInput, chatInput, serverInput;
    private CheckBox consent;
    private TextView status;
    private ActivityResultLauncher<String[]> permissionLauncher;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            if (hasMediaPermission()) startBackup();
            else status.setText("ছবি/ভিডিওর অনুমতি পাওয়া যায়নি। Settings থেকে অনুমতি দিন।");
        });
        buildUi();
        loadSettings();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28, 36, 28, 28); root.setBackgroundColor(0xFFF7F8FC);
        TextView title = new TextView(this); title.setText("Gallery Backup Pro"); title.setTextSize(26); title.setTextColor(0xFF17233B); title.setPadding(0,0,0,12); root.addView(title);
        TextView intro = new TextView(this); intro.setText("আপনার অনুমতি নিয়ে Android-এ অ্যাক্সেসযোগ্য ছবি ও ভিডিও ব্যক্তিগত Telegram chat/channel-এ ব্যাকআপ হবে। স্থায়ীভাবে মুছে যাওয়া ফাইল উদ্ধার করে না।"); intro.setTextSize(15); intro.setTextColor(0xFF46536B); root.addView(intro);
        tokenInput = new EditText(this); tokenInput.setSingleLine(true); tokenInput.setHint("Telegram Bot Token"); root.addView(tokenInput, fieldParams());
        chatInput = new EditText(this); chatInput.setSingleLine(true); chatInput.setHint("Telegram Chat ID / Channel ID"); root.addView(chatInput, fieldParams());
        serverInput = new EditText(this); serverInput.setSingleLine(true); serverInput.setHint("Render API URL (https://your-service.onrender.com)"); root.addView(serverInput, fieldParams());
        consent = new CheckBox(this); consent.setText("আমি বুঝেছি এবং নির্বাচিত মিডিয়া Telegram-এ আপলোড করতে সম্মতি দিচ্ছি।"); consent.setTextColor(0xFF26344D); root.addView(consent);
        Button save = new Button(this); save.setText("সেটিংস সেভ করো"); root.addView(save); save.setOnClickListener(v -> saveSettings());
        Button start = new Button(this); start.setText("ব্যাকআপ চালু করো"); root.addView(start); start.setOnClickListener(v -> { if (!saveSettings()) return; if (!consent.isChecked()) { status.setText("আগে সম্মতি দিন।"); return; } requestMediaPermissions(); });
        Button stop = new Button(this); stop.setText("ব্যাকআপ বন্ধ করো"); root.addView(stop); stop.setOnClickListener(v -> { WorkManager.getInstance(this).cancelAllWorkByTag(BackupWorker.TAG); status.setText("ব্যাকআপ বন্ধ করা হয়েছে।"); });
        status = new TextView(this); status.setText("অবস্থা: সেটআপ সম্পূর্ণ করুন"); status.setTextSize(14); status.setTextColor(0xFF26344D); status.setPadding(0,18,0,0); root.addView(status);
        TextView note = new TextView(this); note.setText("নোট: Telegram-এ বটকে আপনার private channel-এর admin করতে হবে। Bot Token গোপন রাখুন। ব্যাকআপের জন্য ইন্টারনেট প্রয়োজন।"); note.setTextSize(12); note.setTextColor(0xFF667085); note.setPadding(0,18,0,0); root.addView(note);
        setContentView(root);
    }
    private LinearLayout.LayoutParams fieldParams() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    private android.content.SharedPreferences prefs() throws Exception {
        MasterKey key = new MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
        return EncryptedSharedPreferences.create(this, "secure_settings", key, EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
    }
    private boolean saveSettings() {
        String token = tokenInput.getText().toString().trim(), chat = chatInput.getText().toString().trim();
        String server = serverInput.getText().toString().trim();
        while (server.endsWith("/")) server = server.substring(0, server.length() - 1);
        if (token.isEmpty() || chat.isEmpty() || server.isEmpty()) {
            status.setText("Bot Token, Chat ID এবং Render API URL লিখুন।"); return false;
        }
        if (!server.startsWith("https://") || server.contains("/bot")) {
            status.setText("Render API URL অবশ্যই https:// দিয়ে শুরু হবে; শেষে /bot লিখবেন না।"); return false;
        }
        try { prefs().edit().putString("bot_token", token).putString("chat_id", chat).putString("api_base_url", server).putBoolean("consent", consent.isChecked()).apply(); status.setText("সেটিংস নিরাপদভাবে সেভ হয়েছে।"); return true; }
        catch (Exception e) { status.setText("সেটিংস সেভ করা যায়নি: " + e.getMessage()); return false; }
    }
    private void loadSettings() {
        try { tokenInput.setText(prefs().getString("bot_token", "")); chatInput.setText(prefs().getString("chat_id", "")); serverInput.setText(prefs().getString("api_base_url", "")); consent.setChecked(prefs().getBoolean("consent", false)); }
        catch (Exception e) { status.setText("নিরাপদ সেটিংস খুলতে সমস্যা হয়েছে।"); }
    }
    private void requestMediaPermissions() {
        List<String> needed = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 34) { addIfMissing(needed, Manifest.permission.READ_MEDIA_IMAGES); addIfMissing(needed, Manifest.permission.READ_MEDIA_VIDEO); addIfMissing(needed, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED); }
        else if (Build.VERSION.SDK_INT >= 33) { addIfMissing(needed, Manifest.permission.READ_MEDIA_IMAGES); addIfMissing(needed, Manifest.permission.READ_MEDIA_VIDEO); }
        else addIfMissing(needed, Manifest.permission.READ_EXTERNAL_STORAGE);
        if (needed.isEmpty()) startBackup(); else permissionLauncher.launch(needed.toArray(new String[0]));
    }
    private void addIfMissing(List<String> list, String permission) { if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) list.add(permission); }
    private boolean hasMediaPermission() {
        if (Build.VERSION.SDK_INT >= 34) return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 33) return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }
    private void startBackup() {
        try { prefs().edit().putBoolean("consent", true).apply(); } catch (Exception ignored) {}
        Constraints constraints = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest periodic = new PeriodicWorkRequest.Builder(BackupWorker.class, 15, TimeUnit.MINUTES).setConstraints(constraints).addTag(BackupWorker.TAG).build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("gallery_backup_periodic", ExistingPeriodicWorkPolicy.UPDATE, periodic);
        OneTimeWorkRequest once = new OneTimeWorkRequest.Builder(BackupWorker.class).setConstraints(constraints).addTag(BackupWorker.TAG).build();
        WorkManager.getInstance(this).enqueue(once);
        status.setText("ব্যাকআপ চালু হয়েছে। Android-এর ব্যাকগ্রাউন্ড নিয়ম অনুযায়ী পরবর্তী কাজ চলবে।");
    }
}
