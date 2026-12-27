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
    public static final long AUTO_INTERVAL_MS = 15L * 60 * 1000;
    public static final int NOTIFICATION_ID = 7001;
    private static final String CHANNEL = "updates";

    // Live update state, readable when Settings is opened mid-download.
    public enum State { IDLE, CHECKING, DOWNLOADING, READY, FAILED }
    private static volatile State state = State.IDLE;
    private static volatile int statePercent = -1;
    private static volatile long stateSpeed = 0;
    private static volatile String stateVersion = "";
    private static volatile String stateMessage = "";
    private static final java.util.concurrent.atomic.AtomicBoolean RUNNING =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public static State state() { return state; }
    public static int statePercent() { return statePercent; }
    public static long stateSpeed() { return stateSpeed; }
    public static String stateVersion() { return stateVersion; }
    public static String stateMessage() { return stateMessage; }
    public static boolean isRunning() { return RUNNING.get(); }

    private static void setState(State st, int pct, String version, String msg) {
        state = st; statePercent = pct;
        if (version != null) stateVersion = version;
        if (msg != null) stateMessage = msg;
        if (st != State.DOWNLOADING) stateSpeed = 0;
    }

    public interface Callback {
        void onStatus(String status);
        void onProgress(int percent); // -1 hides progress
        /** Live download detail for the Settings progress bar. */
        default void onDownloadProgress(int percent, long done, long total,
                                        long speedBps) { }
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
    /** Returns false when a check/download is already running (the caller,
     *  e.g. the background job, must then finish immediately). */
    public static boolean checkAndPrepare(Context ctx, boolean manual,
                                          Callback cb) {
        Context c = ctx.getApplicationContext();
        if (!RUNNING.compareAndSet(false, true)) {
            cb.onStatus(state == State.DOWNLOADING
                    ? "Update is already downloading... " + statePercent + "%"
                    : "Update check is already running...");
            return false;
        }
        new Thread(() -> {
            boolean downloadStarted = false;
            String dlVersion = "";
            File partFile = null;
            try {
                cleanupStaleUpdates(c);
                setState(State.CHECKING, -1, null, "Checking for updates...");
                cb.onStatus("Checking GitHub for updates...");
                UpdateLogic.Release rel = fetchRelease(cb);
                if (rel == null) return; // error already reported
                prefs(c).edit()
                        .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
                        .putInt(KEY_REMOTE_CODE, rel.versionCode)
                        .putString(KEY_REMOTE_NAME, rel.versionName)
                        .apply();
                if (!rel.usable()) {
                    setState(State.FAILED, -1, rel.versionName,
                            "Latest release is not a usable update yet.");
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
                    setState(State.IDLE, -1, rel.versionName,
                            "You are on the latest version.");
                    cancelNotification(c);
                    cb.onUpToDate(currentVersionName(c));
                    return;
                }
                if (d == UpdateLogic.Decision.ALREADY_DOWNLOADED) {
                    // The owner's rule: never download the same update again.
                    cb.onStatus("Update " + rel.versionName
                            + " is already downloaded. No need to download again.");
                    setState(State.READY, 100, rel.versionName,
                            "Update ready to install.");
                    notifyUpdateReady(c, rel.versionName);
                    cb.onReadyToInstall(updateFile(c, rel.versionCode),
                            rel.versionName);
                    return;
                }
                downloadStarted = true;
                dlVersion = rel.versionName;
                setState(State.DOWNLOADING, 0, rel.versionName,
                        "Downloading update " + rel.versionName + "...");
                notifyDownloading(c, rel.versionName, -1, 0, rel.apkSize, 0);
                cb.onStatus("Downloading update " + rel.versionName + "...");
                File target = updateFile(c, rel.versionCode);
                File part = new File(updateDir(c),
                        "update-" + rel.versionCode + ".part");
                partFile = part;
                download(c, rel.versionName, rel.apkUrl, part, rel.apkSize, cb);
                if (part.length() < 100_000) {
                    part.delete();
                    failDownload(c, dlVersion,
                            "Download was incomplete. Please try again.");
                    cb.onError("Download was incomplete. Please try again.");
                    return;
                }
                // apkSize from update.json is a hint only; package, version
                // and signing verification below is the real gate.
                String problem = verifyApk(c, part, rel.versionCode);
                if (problem != null) {
                    part.delete();
                    failDownload(c, dlVersion, problem);
                    cb.onError(problem);
                    return;
                }
                String sha = sha256(part);
                if (target.exists()) target.delete();
                if (!part.renameTo(target)) {
                    failDownload(c, dlVersion, "Could not save the update file.");
                    cb.onError("Could not save the update file.");
                    return;
                }
                deleteOlderUpdates(c, rel.versionCode);
                prefs(c).edit()
                        .putInt(KEY_DL_CODE, rel.versionCode)
                        .putString(KEY_DL_SHA, sha)
                        .putString(KEY_DL_NAME, rel.versionName)
                        .apply();
                cb.onProgress(100);
                setState(State.READY, 100, rel.versionName,
                        "Update ready to install.");
                cb.onStatus("Update " + rel.versionName + " downloaded and verified.");
                notifyUpdateReady(c, rel.versionName);
                cb.onReadyToInstall(target, rel.versionName);
            } catch (Exception e) {
                if (partFile != null) partFile.delete(); // no .part leftovers
                cb.onProgress(-1);
                String msg = manual
                        ? "No connection to GitHub. Check internet and try again."
                        : "Background update check could not reach GitHub.";
                if (downloadStarted) {
                    failDownload(c, dlVersion,
                            "Update download failed. Tap Retry to try again.");
                    msg = "Update download failed. Tap Retry to try again.";
                } else {
                    setState(State.FAILED, -1, dlVersion, msg);
                }
                cb.onError(msg);
            } finally {
                // Last-checked time is saved on failure too, so a failing
                // background check backs off instead of retrying hot.
                prefs(c).edit()
                        .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
                        .apply();
                RUNNING.set(false);
            }
        }).start();
        return true;
    }

    /**
     * Delete leftovers that can never be used again: partial downloads,
     * and a downloaded update that is no longer newer than the installed
     * app (the normal case right after installing it), with its prefs.
     * Safe to call when no download is running.
     */
    public static void cleanupStaleUpdates(Context ctx) {
        Context c = ctx.getApplicationContext();
        try {
            int current = currentVersionCode(c);
            int downloaded = prefs(c).getInt(KEY_DL_CODE, -1);
            if (downloaded >= 0 && downloaded <= current) {
                updateFile(c, downloaded).delete();
                prefs(c).edit()
                        .remove(KEY_DL_CODE)
                        .remove(KEY_DL_SHA)
                        .remove(KEY_DL_NAME)
                        .apply();
            }
            File[] files = updateDir(c).listFiles();
            if (files != null) {
                for (File f : files) {
                    String n = f.getName();
                    if (n.endsWith(".part")) {
                        f.delete();
                    } else if (n.startsWith("update-")
                            && n.endsWith(".apk")) {
                        try {
                            int code = Integer.parseInt(n.substring(7,
                                    n.length() - 4));
                            if (code <= current) f.delete();
                        } catch (Exception ignored) { }
                    }
                }
            }
        } catch (Exception ignored) { }
    }

    /**
     * Raw update.json first (no API rate limit), GitHub Releases API as
     * fallback. Returns null after reporting a friendly error.
     */
    private static UpdateLogic.Release fetchRelease(Callback cb) {
        HttpURLConnection conn = null;
        try {
            conn = open(UpdateLogic.UPDATE_JSON_URL);
            if (conn.getResponseCode() == 200) {
                UpdateLogic.Release rel = UpdateLogic.parseUpdateJson(
                        readAll(conn.getInputStream()));
                if (rel.usable()) return rel;
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        conn = null;
        try {
            conn = open(UpdateLogic.LATEST_API);
            int code = conn.getResponseCode();
            if (code == 403 || code == 429) {
                setState(State.FAILED, -1, null, "GitHub is busy right now.");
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
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        if (!UpdateLogic.isAllowedUpdateUrl(url)) {
            throw new java.io.IOException("Blocked update host");
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "ZyroPhotoPDFTools-Updater");
        conn.setInstanceFollowRedirects(true);
        return conn;
    }

    /**
     * Open the APK download following redirects MANUALLY, re-checking the
     * host pin on every hop (github.com redirects to
     * objects.githubusercontent.com; anything else is refused).
     */
    private static HttpURLConnection openDownload(String url) throws Exception {
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            if (!UpdateLogic.isAllowedDownloadUrl(current)) {
                throw new java.io.IOException("Blocked download host");
            }
            HttpURLConnection conn =
                    (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "ZyroPhotoPDFTools-Updater");
            conn.setInstanceFollowRedirects(false);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) {
                    throw new java.io.IOException("Redirect without location");
                }
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            return conn;
        }
        throw new java.io.IOException("Too many redirects");
    }

    /** Read a metadata body with a hard 1 MB cap (update.json and the
     *  release JSON are a few KB; anything bigger is not ours). */
    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) {
                if (sb.length() + n > 1024 * 1024) {
                    throw new java.io.IOException("Update data too large");
                }
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }

    // Hard ceiling for an update APK (the app is well under 1 MB today);
    // a stream past the cap aborts instead of filling the phone.
    private static final long MAX_DOWNLOAD_BYTES = 100L * 1024 * 1024;

    private static void download(Context c, String version, String url,
                                 File part, long expected,
                                 Callback cb) throws Exception {
        HttpURLConnection conn = openDownload(url);
        try {
        if (conn.getResponseCode() != 200) {
            throw new java.io.IOException("HTTP " + conn.getResponseCode());
        }
        long total = expected > 0 ? expected : conn.getContentLengthLong();
        long cap = expected > 0
                ? Math.min(MAX_DOWNLOAD_BYTES,
                        Math.max(expected * 2, expected + 5L * 1024 * 1024))
                : MAX_DOWNLOAD_BYTES;
        long done = 0;
        int lastPct = -1;
        int lastNotifiedPct = -1;
        long lastNotifyMs = 0;
        long lastUiMs = 0;
        long startMs = System.currentTimeMillis();
        long speed = 0;
        try (InputStream in = conn.getInputStream();
             FileOutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                done += n;
                if (done > cap) {
                    throw new java.io.IOException("Update download too large");
                }
                out.write(buf, 0, n);
                long now = System.currentTimeMillis();
                long elapsed = Math.max(1, now - startMs);
                long avg = done * 1000 / elapsed;
                speed = speed == 0 ? avg : (speed * 3 + avg) / 4;
                int pct = UpdateLogic.progressPercent(done, total);
                statePercent = pct;
                stateSpeed = speed;
                if (pct >= 0 && pct != lastPct && now - lastUiMs >= 200) {
                    lastUiMs = now;
                    cb.onProgress(pct);
                    cb.onDownloadProgress(pct, done, total, speed);
                }
                // Throttle against the last NOTIFIED percent, not the
                // last seen percent, so jump detection stays honest.
                if (UpdateLogic.shouldNotifyProgress(
                        lastNotifyMs, lastNotifiedPct, now, pct)) {
                    lastNotifyMs = now;
                    lastNotifiedPct = pct;
                    notifyDownloading(c, version, pct, done, total, speed);
                }
                if (pct >= 0) lastPct = pct;
            }
        }
        cb.onProgress(100);
        cb.onDownloadProgress(100, done, total > 0 ? total : done, speed);
        } finally {
            conn.disconnect();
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

    private static NotificationManager notificationManager(Context c) {
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                        CHANNEL, "App updates",
                        NotificationManager.IMPORTANCE_DEFAULT));
            }
            return nm;
        } catch (Exception e) { return null; }
    }

    private static PendingIntent openAppIntent(Context c, int requestCode,
                                               String extra) {
        Intent open = new Intent(c, MainActivity.class);
        open.putExtra("open_settings", true);
        if (extra != null) open.putExtra(extra, true);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, requestCode, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancelNotification(Context c) {
        try {
            NotificationManager nm = notificationManager(c);
            if (nm != null) nm.cancel(NOTIFICATION_ID);
        } catch (Exception ignored) { }
    }

    /**
     * Ongoing download progress, visible while the user is in other apps.
     * Same single notification ID as ready/failed, so it morphs in place
     * and never stacks duplicates. Only alerts once.
     */
    public static void notifyDownloading(Context c, String version, int pct,
                                         long done, long total, long speed) {
        try {
            NotificationManager nm = notificationManager(c);
            if (nm == null) return;
            String text = pct < 0
                    ? "Downloading version " + version + "..."
                    : "Downloading version " + version + "  \u2022  " + pct + "%"
                            + (total > 0 ? "  \u2022  "
                                    + UpdateLogic.formatBytes(done) + " of "
                                    + UpdateLogic.formatBytes(total) : "")
                            + (speed > 0 ? "  \u2022  "
                                    + UpdateLogic.formatSpeed(speed) : "");
            android.app.Notification.Builder b =
                    new android.app.Notification.Builder(c, CHANNEL)
                            .setSmallIcon(android.R.drawable.stat_sys_download)
                            .setContentTitle("Zyro update downloading")
                            .setContentText(text)
                            .setContentIntent(openAppIntent(c, 7, null))
                            .setOngoing(true)
                            .setOnlyAlertOnce(true)
                            // A stalled progress notification clears itself
                            // instead of sitting on the phone forever.
                            .setTimeoutAfter(30L * 60 * 1000)
                            .setAutoCancel(false);
            if (pct < 0) b.setProgress(0, 0, true);
            else b.setProgress(100, pct, false);
            nm.notify(NOTIFICATION_ID, b.build());
        } catch (Exception ignored) {
            // Notification permission denied: in-app progress still works.
        }
    }

    public static void notifyUpdateReady(Context c, String versionName) {
        try {
            NotificationManager nm = notificationManager(c);
            if (nm == null) return;
            android.app.Notification n =
                    new android.app.Notification.Builder(c, CHANNEL)
                            .setSmallIcon(android.R.drawable.stat_sys_download_done)
                            .setContentTitle("Zyro update ready")
                            .setContentText("Version " + versionName
                                    + " downloaded. Tap Install to update.")
                            .setContentIntent(openAppIntent(c, 7, "install_update"))
                            .addAction(new android.app.Notification.Action.Builder(
                                    android.R.drawable.stat_sys_download_done,
                                    "Install",
                                    openAppIntent(c, 8, "install_update"))
                                    .build())
                            .setAutoCancel(true)
                            .setOnlyAlertOnce(true)
                            .build();
            nm.notify(NOTIFICATION_ID, n);
        } catch (Exception ignored) { }
    }

    private static void failDownload(Context c, String version, String msg) {
        setState(State.FAILED, -1, version, msg);
        try {
            NotificationManager nm = notificationManager(c);
            if (nm == null) return;
            android.app.Notification n =
                    new android.app.Notification.Builder(c, CHANNEL)
                            .setSmallIcon(android.R.drawable.stat_notify_error)
                            .setContentTitle("Zyro update failed")
                            .setContentText(msg)
                            .setContentIntent(openAppIntent(c, 7, "retry_update"))
                            .addAction(new android.app.Notification.Action.Builder(
                                    android.R.drawable.ic_menu_rotate,
                                    "Retry",
                                    openAppIntent(c, 9, "retry_update"))
                                    .build())
                            .setAutoCancel(true)
                            .setOnlyAlertOnce(true)
                            .build();
            nm.notify(NOTIFICATION_ID, n);
        } catch (Exception ignored) { }
    }

    /** Schedule the periodic background check (every 15 minutes, the
     * JobScheduler minimum, network required). */
    public static void scheduleBackgroundCheck(Context c) {
        try {
            android.app.job.JobScheduler js = (android.app.job.JobScheduler)
                    c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!autoCheck(c)) { js.cancel(UpdateJobService.JOB_ID); return; }
            android.app.job.JobInfo job = new android.app.job.JobInfo.Builder(
                    UpdateJobService.JOB_ID,
                    new android.content.ComponentName(c, UpdateJobService.class))
                    .setPeriodic(15L * 60 * 1000, 5L * 60 * 1000)
                    .setRequiredNetworkType(
                            android.app.job.JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) { }
    }

    /**
     * App-start check, throttled so it never spams GitHub. All file
     * validation (hashing the downloaded APK) runs OFF the UI thread.
     * Also cleans stale leftovers and cancels a stale update
     * notification when no newer downloaded update is waiting.
     */
    public static void maybeAutoCheck(Context ctx, Callback cb) {
        Context c = ctx.getApplicationContext();
        new Thread(() -> {
            cleanupStaleUpdates(c);
            int downloaded = prefs(c).getInt(KEY_DL_CODE, -1);
            boolean ready = downloaded > currentVersionCode(c)
                    && downloadedFileValid(c, downloaded);
            if (!ready && state == State.IDLE && !RUNNING.get()) {
                cancelNotification(c); // stale "ready/progress" left over
            }
            if (!autoCheck(c)) {
                if (ready) {
                    cb.onReadyToInstall(updateFile(c, downloaded),
                            prefs(c).getString(KEY_DL_NAME, ""));
                }
                return;
            }
            long last = prefs(c).getLong(KEY_LAST_CHECK, 0);
            if (!UpdateLogic.shouldAutoCheck(last, System.currentTimeMillis(),
                    AUTO_INTERVAL_MS)) {
                // Still surface an already-downloaded update instantly.
                if (ready) {
                    cb.onReadyToInstall(updateFile(c, downloaded),
                            prefs(c).getString(KEY_DL_NAME, ""));
                }
                return;
            }
            checkAndPrepare(c, false, cb);
        }).start();
    }
}
