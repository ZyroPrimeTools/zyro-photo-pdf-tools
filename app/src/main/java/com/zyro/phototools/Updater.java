package com.zyro.phototools;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * In-app updater from GitHub Releases (ZyroPrimeTools/zyro-photo-pdf-tools).
 *
 * Rules the owner asked for:
 * - checks in the background too (app start throttle + periodic job),
 * - a downloaded update is NEVER downloaded again: the file, its
 *   versionCode and its SHA-256 are kept in prefs, and a valid copy
 *   goes straight to the Install button,
 * - before install, the APK is verified: same package name, expected
 *   versionCode, and the same signing certificate as the running app.
 *
 * Internet is used only for this check/download. Tools stay offline.
 */
public final class Updater {
    private Updater() {}

    public static final String PREFS = "zyro_settings";
    public static final String KEY_AUTO = "auto_update_check";
    public static final String KEY_LAST_CHECK = "update_last_check";
    public static final String KEY_DL_CODE = "update_downloaded_code";
    public static final String KEY_DL_SHA = "update_downloaded_sha256";
    public static final String KEY_DL_NAME = "update_downloaded_name";
    public static final String KEY_REMOTE_CODE = "update_remote_code";
    public static final String KEY_REMOTE_NAME = "update_remote_name";
    public static final long AUTO_INTERVAL_MS = 6L * 60 * 60 * 1000;

    public interface Callback {
        void onStatus(String status);
        void onProgress(int percent); // -1 hides progress
        void onReadyToInstall(File apk, String versionName);
        void onUpToDate(String versionName);
        void onError(String message);
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean autoCheck(Context c) {
        return prefs(c).getBoolean(KEY_AUTO, true);
    }

    public static int currentVersionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0);
            return (int) pi.getLongVersionCode();
        } catch (Exception e) { return 0; }
    }

    public static String currentVersionName(Context c) {
        try {
            return c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) { return ""; }
    }

    public static File updateDir(Context c) {
        File d = new File(c.getCacheDir(), "updates");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File updateFile(Context c, int versionCode) {
        return new File(updateDir(c), "update-" + versionCode + ".apk");
    }

    /** Valid = file exists, hash matches prefs, package/version/signing match. */
    public static boolean downloadedFileValid(Context c, int versionCode) {
        File f = updateFile(c, versionCode);
        if (!f.isFile() || f.length() < 100_000) return false;
        String savedSha = prefs(c).getString(KEY_DL_SHA, "");
        if (savedSha == null || savedSha.isEmpty()) return false;
        try {
            if (!savedSha.equals(sha256(f))) return false;
        } catch (Exception e) { return false; }
        return verifyApk(c, f, versionCode) == null;
    }

    /** Returns null when the APK is safe to offer, else a plain reason. */
    public static String verifyApk(Context c, File apk, int expectedCode) {
        try {
            PackageManager pm = c.getPackageManager();
            int flags = PackageManager.GET_SIGNING_CERTIFICATES;
            PackageInfo archive = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (archive == null) return "Downloaded file is not a valid app package.";
            if (!c.getPackageName().equals(archive.packageName)) {
                return "Update package does not match this app.";
            }
            if ((int) archive.getLongVersionCode() != expectedCode) {
                return "Update version does not match the release.";
            }
            PackageInfo current = pm.getPackageInfo(c.getPackageName(), flags);
            String a = certHash(archive), b = certHash(current);
            if (a == null || !a.equals(b)) {
                return "Update is signed with a different key. Install blocked.";
            }
            return null;
        } catch (Exception e) {
            return "Could not verify the update file.";
        }
    }

    private static String certHash(PackageInfo pi) {
        try {
            Signature[] sigs = pi.signingInfo == null ? null
                    : pi.signingInfo.getApkContentsSigners();
            if (sigs == null || sigs.length == 0) return null;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(sigs[0].toByteArray()));
        } catch (Exception e) { return null; }
    }

    public static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        return hex(md.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private static void deleteOlderUpdates(Context c, int keepCode) {
        File[] files = updateDir(c).listFiles();
        if (files == null) return;
        for (File f : files) {
            if (!f.getName().equals("update-" + keepCode + ".apk")) f.delete();
        }
    }

    /**
     * Full flow on a background thread: check latest release, then either
     * report up to date, reuse the already-downloaded file (no download),
     * or download once with progress, verify, remember, and offer install.
     */
    public static void checkAndPrepare(Context ctx, boolean manual,
                                       Callback cb) {
        Context c = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                cb.onStatus("Checking GitHub for updates...");
                UpdateLogic.Release rel = fetchRelease(cb);
                if (rel == null) return; // error already reported
                prefs(c).edit()
                        .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
                        .putInt(KEY_REMOTE_CODE, rel.versionCode)
                        .putString(KEY_REMOTE_NAME, rel.versionName)
                        .apply();
                if (!rel.usable()) {
                    cb.onError("Latest release is not a usable update yet.");
                    return;
                }
                int current = currentVersionCode(c);
                int downloaded = prefs(c).getInt(KEY_DL_CODE, -1);
                boolean valid = downloaded == rel.versionCode
                        && downloadedFileValid(c, rel.versionCode);
                UpdateLogic.Decision d = UpdateLogic.decide(
                        current, rel.versionCode, downloaded, valid);
                if (d == UpdateLogic.Decision.UP_TO_DATE) {
                    cb.onUpToDate(currentVersionName(c));
                    return;
                }
                if (d == UpdateLogic.Decision.ALREADY_DOWNLOADED) {
                    // The owner's rule: never download the same update again.
                    cb.onStatus("Update " + rel.versionName
                            + " is already downloaded. No need to download again.");
                    cb.onReadyToInstall(updateFile(c, rel.versionCode),
                            rel.versionName);
                    return;
                }
                cb.onStatus("Downloading update " + rel.versionName + "...");
                File target = updateFile(c, rel.versionCode);
                File part = new File(updateDir(c),
                        "update-" + rel.versionCode + ".part");
                download(rel.apkUrl, part, rel.apkSize, cb);
                if (part.length() < 100_000) {
                    part.delete();
                    cb.onError("Download was incomplete. Please try again.");
                    return;
                }
                // apkSize from update.json is a hint only; package, version
                // and signing verification below is the real gate.
                String problem = verifyApk(c, part, rel.versionCode);
                if (problem != null) {
                    part.delete();
                    cb.onError(problem);
                    return;
                }
                String sha = sha256(part);
                if (target.exists()) target.delete();
                if (!part.renameTo(target)) {
                    cb.onError("Could not save the update file.");
                    return;
                }
                deleteOlderUpdates(c, rel.versionCode);
                prefs(c).edit()
                        .putInt(KEY_DL_CODE, rel.versionCode)
                        .putString(KEY_DL_SHA, sha)
                        .putString(KEY_DL_NAME, rel.versionName)
                        .apply();
                cb.onProgress(-1);
                cb.onStatus("Update " + rel.versionName + " downloaded and verified.");
                notifyUpdateReady(c, rel.versionName);
                cb.onReadyToInstall(target, rel.versionName);
            } catch (Exception e) {
                cb.onProgress(-1);
                cb.onError(manual
                        ? "No connection to GitHub. Check internet and try again."
                        : "Background update check could not reach GitHub.");
            }
        }).start();
    }

    /**
     * Raw update.json first (no API rate limit), GitHub Releases API as
     * fallback. Returns null after reporting a friendly error.
     */
    private static UpdateLogic.Release fetchRelease(Callback cb) {
        try {
            HttpURLConnection conn = open(UpdateLogic.UPDATE_JSON_URL);
            if (conn.getResponseCode() == 200) {
                UpdateLogic.Release rel = UpdateLogic.parseUpdateJson(
                        readAll(conn.getInputStream()));
                if (rel.usable()) return rel;
            }
        } catch (Exception ignored) { }
        try {
            HttpURLConnection conn = open(UpdateLogic.LATEST_API);
            int code = conn.getResponseCode();
            if (code == 403 || code == 429) {
                cb.onError("GitHub is busy right now (rate limit). "
                        + "Please try again in a little while.");
                return null;
            }
            if (code == 404) {
                cb.onError("Update server not ready yet. "
                        + "The GitHub repo has no release so far.");
                return null;
            }
            if (code != 200) {
                cb.onError("Update check failed. Please try again later.");
                return null;
            }
            return UpdateLogic.parseRelease(readAll(conn.getInputStream()));
        } catch (Exception e) {
            cb.onError("No connection to GitHub. Check internet and try again.");
            return null;
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "ZyroPhotoPDFTools-Updater");
        conn.setInstanceFollowRedirects(true);
        return conn;
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static void download(String url, File part, long expected,
                                 Callback cb) throws Exception {
        HttpURLConnection conn = open(url);
        if (conn.getResponseCode() != 200) {
            throw new java.io.IOException("HTTP " + conn.getResponseCode());
        }
        long total = expected > 0 ? expected : conn.getContentLengthLong();
        long done = 0;
        int lastPct = -1;
        try (InputStream in = conn.getInputStream();
             FileOutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) (done * 100 / total);
                    if (pct != lastPct) { lastPct = pct; cb.onProgress(pct); }
                }
            }
        }
    }

    /** True when Android will let this app start an install. */
    public static boolean canInstall(Context c) {
        return Build.VERSION.SDK_INT < 26
                || c.getPackageManager().canRequestPackageInstalls();
    }

    public static Intent installIntent(Context c, File apk) {
        Uri uri = UpdateFileProvider.uriFor(c, apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    public static Intent installPermissionIntent(Context c) {
        Intent i = new Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + c.getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    public static void notifyUpdateReady(Context c, String versionName) {
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                        "updates", "App updates",
                        NotificationManager.IMPORTANCE_DEFAULT));
            }
            Intent open = new Intent(c, MainActivity.class);
            open.putExtra("open_settings", true);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 7, open,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification n =
                    new android.app.Notification.Builder(c, "updates")
                            .setSmallIcon(android.R.drawable.stat_sys_download_done)
                            .setContentTitle("Zyro update ready")
                            .setContentText("Version " + versionName
                                    + " is downloaded. Tap to install.")
                            .setContentIntent(pi)
                            .setAutoCancel(true)
                            .build();
            nm.notify(7001, n);
        } catch (Exception ignored) {
            // Notification permission denied: the in-app button still works.
        }
    }

    /** Schedule the periodic background check (about every 12 hours). */
    public static void scheduleBackgroundCheck(Context c) {
        try {
            android.app.job.JobScheduler js = (android.app.job.JobScheduler)
                    c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!autoCheck(c)) { js.cancel(UpdateJobService.JOB_ID); return; }
            android.app.job.JobInfo job = new android.app.job.JobInfo.Builder(
                    UpdateJobService.JOB_ID,
                    new android.content.ComponentName(c, UpdateJobService.class))
                    .setPeriodic(12L * 60 * 60 * 1000)
                    .setRequiredNetworkType(
                            android.app.job.JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) { }
    }

    /** App-start check, throttled so it never spams GitHub. */
    public static void maybeAutoCheck(Context c, Callback cb) {
        if (!autoCheck(c)) return;
        long last = prefs(c).getLong(KEY_LAST_CHECK, 0);
        if (!UpdateLogic.shouldAutoCheck(last, System.currentTimeMillis(),
                AUTO_INTERVAL_MS)) {
            // Still surface an already-downloaded update instantly.
            int downloaded = prefs(c).getInt(KEY_DL_CODE, -1);
            if (downloaded > currentVersionCode(c)
                    && downloadedFileValid(c, downloaded)) {
                cb.onReadyToInstall(updateFile(c, downloaded),
                        prefs(c).getString(KEY_DL_NAME, ""));
            }
            return;
        }
        checkAndPrepare(c, false, cb);
    }
}
