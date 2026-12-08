package com.soundup.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Checks the latest GitHub release for a newer SoundUP. This is the only
 * network call in the whole app: no ads, no analytics, no tracking.
 */
public final class UpdateChecker {

    /** Change this to the final repository after publishing it on GitHub. */
    public static final String REPO = "NoShaar/SoundUP";

    private static final String TAG = "SoundUpUpdate";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String KEY_LAST_CHECK = "last_update_check";
    private static final String KEY_LAST_NOTIFIED = "last_notified_version";
    private static final long CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;

    public interface Callback {
        void onResult(Result result);
    }

    public static final class Result {
        public boolean configured;
        public boolean success;
        public boolean hasUpdate;
        public String version = "";
        public String url = "";
        public String notes = "";
        public String error = "";
    }

    private UpdateChecker() {
    }

    public static boolean isConfigured() {
        return !REPO.contains("SEU_USUARIO");
    }

    public static void check(Context context, boolean manual, Callback callback) {
        Context app = context.getApplicationContext();
        Result immediate = new Result();
        immediate.configured = isConfigured();
        if (!immediate.configured) {
            post(callback, immediate);
            return;
        }
        if (!manual) {
            long last = Prefs.prefs(app).getLong(KEY_LAST_CHECK, 0L);
            if (System.currentTimeMillis() - last < CHECK_INTERVAL_MS) {
                return;
            }
        }
        new Thread(() -> {
            Result result = fetch(app);
            if (result.success) {
                Prefs.prefs(app).edit()
                        .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
                        .apply();
            }
            post(callback, result);
        }, "soundup-update").start();
    }

    public static boolean alreadyNotified(Context context, String version) {
        return version != null && version.equals(
                Prefs.prefs(context).getString(KEY_LAST_NOTIFIED, ""));
    }

    public static void markNotified(Context context, String version) {
        Prefs.prefs(context).edit().putString(KEY_LAST_NOTIFIED, version).apply();
    }

    private static Result fetch(Context context) {
        Result result = new Result();
        result.configured = true;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(API).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("User-Agent", "SoundUP");
            connection.setRequestProperty("Accept", "application/vnd.github+json");

            int code = connection.getResponseCode();
            InputStream stream = code >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            String payload = read(stream);
            if (code != 200) {
                result.error = "HTTP " + code;
                return result;
            }

            JSONObject json = new JSONObject(payload);
            String tag = json.optString("tag_name", "");
            String releaseUrl = json.optString("html_url", "");
            String notes = json.optString("body", "");

            String downloadUrl = releaseUrl;
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) {
                        continue;
                    }
                    String name = asset.optString("name", "");
                    if (name.toLowerCase().endsWith(".apk")) {
                        String candidate = asset.optString("browser_download_url", "");
                        if (!candidate.isEmpty()) {
                            downloadUrl = candidate;
                        }
                        break;
                    }
                }
            }

            result.success = true;
            result.version = tag;
            result.url = downloadUrl;
            result.notes = notes;
            result.hasUpdate = compareVersions(tag, currentVersion(context)) > 0;
        } catch (Throwable t) {
            Log.w(TAG, "Update check failed", t);
            result.error = t.getClass().getSimpleName();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        return result;
    }

    private static String currentVersion(Context context) {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            return info.versionName == null ? "0" : info.versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            return "0";
        }
    }

    /** Compares dotted numeric versions. Returns >0 when a is newer than b. */
    static int compareVersions(String a, String b) {
        String[] left = clean(a).split("\\.");
        String[] right = clean(b).split("\\.");
        int count = Math.max(left.length, right.length);
        for (int i = 0; i < count; i++) {
            int l = parsePart(left, i);
            int r = parsePart(right, i);
            if (l != r) {
                return Integer.compare(l, r);
            }
        }
        return 0;
    }

    private static String clean(String value) {
        if (value == null) {
            return "0";
        }
        String cleaned = value.replaceAll("[^0-9.]", "");
        return cleaned.isEmpty() ? "0" : cleaned;
    }

    private static int parsePart(String[] parts, int index) {
        if (index >= parts.length) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String read(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
        }
        return builder.toString();
    }

    private static void post(Callback callback, Result result) {
        if (callback == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> callback.onResult(result));
    }
}
