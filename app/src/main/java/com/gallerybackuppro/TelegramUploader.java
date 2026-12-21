package com.gallerybackuppro;

import android.content.Context;
import android.net.Uri;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;

public final class TelegramUploader {
    private TelegramUploader() {}

    public static boolean upload(Context context, Uri uri, String type,
                                 String filename, String token, String chatId, String apiBaseUrl) {
        String boundary = "----GalleryBackup" + UUID.randomUUID().toString().replace("-", "");
        HttpURLConnection conn = null;

        try {
            String base = apiBaseUrl == null ? "" : apiBaseUrl.trim();
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            if (!base.startsWith("https://")) throw new IllegalArgumentException("Render API URL must use HTTPS");
            URL url = new URL(base + "/bot" + token + "/sendDocument");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            conn.setChunkedStreamingMode(64 * 1024);

            String safeName = filename.replace("\r", "_").replace("\n", "_").replace("\"", "_");
            String mime = context.getContentResolver().getType(uri);
            if (mime == null) mime = type.equals("video") ? "video/mp4" : "image/jpeg";

            try (OutputStream out = conn.getOutputStream()) {
                write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"chat_id\"\r\n\r\n"
                        + chatId + "\r\n");
                write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"document\"; filename=\""
                        + safeName + "\"\r\nContent-Type: " + mime + "\r\n\r\n");

                try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                    if (in == null) return false;
                    byte[] buffer = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                }

                write(out, "\r\n--" + boundary + "--\r\n");
                out.flush();
            }

            int code = conn.getResponseCode();
            InputStream response = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            if (response == null) return false;

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    response, java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            return code >= 200 && code < 300 && body.toString().contains("\"ok\":true");
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void write(OutputStream out, String value) throws Exception {
        out.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
