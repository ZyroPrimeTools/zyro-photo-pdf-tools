package com.zyro.phototools;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure update rules (no Android imports, unit tested on the JVM):
 * GitHub Releases parsing, version comparison and the
 * never-download-the-same-update-twice decision.
 *
 * Release format (see README + .github/workflows/build-release.yml):
 * tag "v2.1.0", body contains a line "versionCode: 12", and one .apk asset.
 */
public final class UpdateLogic {
    private UpdateLogic() {}

    public static final String REPO = "ZyroPrimeTools/zyro-photo-pdf-tools";
    public static final String LATEST_API =
            "https://api.github.com/repos/" + REPO + "/releases/latest";
    // Primary source: raw file, no GitHub API rate limit (the API 403s
    // unauthenticated users once the hourly quota is used up).
    public static final String UPDATE_JSON_URL =
            "https://raw.githubusercontent.com/" + REPO + "/main/update.json";

    public static final class Release {
        public String tag = "";        // v2.1.0
        public String versionName = ""; // 2.1.0
        public int versionCode = -1;
        public String apkUrl = "";
        public String apkName = "";
        public long apkSize = -1;
        public String notes = "";

        public boolean usable() {
            return versionCode > 0 && isAllowedDownloadUrl(apkUrl)
                    && apkName.toLowerCase().endsWith(".apk");
        }
    }

    /**
     * Host pin for the APK download: https on github.com or any
     * *.githubusercontent.com host (release assets redirect there).
     * Anything else, including lookalikes such as evilgithub.com or
     * github.com.evil.example, is refused before a byte is fetched.
     */
    public static boolean isAllowedDownloadUrl(String url) {
        String host = httpsHost(url);
        return host != null && (host.equals("github.com")
                || host.endsWith(".githubusercontent.com"));
    }

    /** Host pin for update metadata: download hosts plus api.github.com. */
    public static boolean isAllowedUpdateUrl(String url) {
        String host = httpsHost(url);
        return host != null && (host.equals("api.github.com")
                || isAllowedDownloadUrl(url));
    }

    private static String httpsHost(String url) {
        if (url == null) return null;
        try {
            java.net.URI u = new java.net.URI(url.trim());
            if (!"https".equalsIgnoreCase(u.getScheme())) return null;
            String host = u.getHost();
            return host == null ? null : host.toLowerCase(java.util.Locale.US);
        } catch (Exception e) {
            return null;
        }
    }

    public enum Decision {
        UP_TO_DATE,       // remote is not newer
        DOWNLOAD,         // newer and not downloaded yet
        ALREADY_DOWNLOADED // newer, same file already on the phone: install, never re-download
    }

    /** The no-redownload rule in one place. */
    public static Decision decide(int currentCode, int remoteCode,
                                  int downloadedCode, boolean downloadedFileValid) {
        if (remoteCode <= currentCode) return Decision.UP_TO_DATE;
        if (downloadedCode == remoteCode && downloadedFileValid) {
            return Decision.ALREADY_DOWNLOADED;
        }
        return Decision.DOWNLOAD;
    }

    /** Compare dotted versions: negative, zero or positive. Leading v allowed. */
    public static int compareVersions(String a, String b) {
        int[] pa = parts(a), pb = parts(b);
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int x = i < pa.length ? pa[i] : 0;
            int y = i < pb.length ? pb[i] : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    private static int[] parts(String v) {
        if (v == null) return new int[0];
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        String[] bits = s.split("\\.");
        int[] out = new int[bits.length];
        for (int i = 0; i < bits.length; i++) {
            try { out[i] = Integer.parseInt(bits[i].replaceAll("[^0-9]", "")); }
            catch (Exception e) { out[i] = 0; }
        }
        return out;
    }

    /** Parse the GitHub "latest release" JSON without a JSON library. */
    public static Release parseRelease(String json) {
        Release r = new Release();
        if (json == null) return r;
        r.tag = jsonString(json, "tag_name");
        r.versionName = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        String body = jsonString(json, "body");
        r.notes = body;
        Matcher m = Pattern.compile("versionCode\\s*[:=]\\s*(\\d+)")
                .matcher(body);
        if (m.find()) {
            try { r.versionCode = Integer.parseInt(m.group(1)); }
            catch (Exception ignored) { }
        }
        // Walk asset objects; take the first .apk asset.
        Matcher assets = Pattern.compile(
                "\"name\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?"
                        + "\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(json);
        while (assets.find()) {
            String name = unescape(assets.group(1));
            if (name.toLowerCase().endsWith(".apk")) {
                r.apkName = name;
                r.apkUrl = unescape(assets.group(2));
                break;
            }
        }
        if (!r.apkName.isEmpty()) {
            // Size of that asset: the "size" number before its download URL.
            int urlAt = json.indexOf(r.apkUrl.replace("/", "\\/"));
            if (urlAt < 0) urlAt = json.indexOf(r.apkUrl);
            if (urlAt > 0) {
                Matcher sizes = Pattern.compile("\"size\"\\s*:\\s*(\\d+)")
                        .matcher(json.substring(0, urlAt));
                long last = -1;
                while (sizes.find()) {
                    try { last = Long.parseLong(sizes.group(1)); }
                    catch (Exception ignored) { }
                }
                r.apkSize = last;
            }
        }
        return r;
    }

    /** Parse the repo update.json: {versionCode, versionName, tag, apkUrl, apkSize}. */
    public static Release parseUpdateJson(String json) {
        Release r = new Release();
        if (json == null) return r;
        r.tag = jsonString(json, "tag");
        r.versionName = jsonString(json, "versionName");
        if (r.versionName.isEmpty() && r.tag.startsWith("v")) {
            r.versionName = r.tag.substring(1);
        }
        if (r.tag.isEmpty() && !r.versionName.isEmpty()) {
            r.tag = "v" + r.versionName;
        }
        Matcher code = Pattern.compile("\"versionCode\"\\s*:\\s*(\\d+)").matcher(json);
        if (code.find()) {
            try { r.versionCode = Integer.parseInt(code.group(1)); }
            catch (Exception ignored) { }
        }
        r.apkUrl = jsonString(json, "apkUrl");
        int slash = r.apkUrl.lastIndexOf('/');
        r.apkName = slash >= 0 ? r.apkUrl.substring(slash + 1) : r.apkUrl;
        Matcher size = Pattern.compile("\"apkSize\"\\s*:\\s*(\\d+)").matcher(json);
        if (size.find()) {
            try { r.apkSize = Long.parseLong(size.group(1)); }
            catch (Exception ignored) { }
        }
        return r;
    }

    static String jsonString(String json, String key) {
        Matcher m = Pattern.compile(
                "\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
                .matcher(json);
        return m.find() ? unescape(m.group(1)) : "";
    }

    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        if (i + 4 < s.length()) {
                            try {
                                out.append((char) Integer.parseInt(
                                        s.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (Exception e) { out.append('u'); }
                        } else out.append('u');
                        break;
                    default: out.append(n);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    // ---- Smooth download progress (pure, unit tested) ----

    /** Percent 0..100, or -1 when total is unknown. Never above 100. */
    public static int progressPercent(long done, long total) {
        if (total <= 0) return -1;
        if (done <= 0) return 0;
        long pct = done * 100 / total;
        return pct > 100 ? 100 : (int) pct;
    }

    /** Human size: "254 KB", "1.2 MB". */
    public static String formatBytes(long bytes) {
        if (bytes < 0) return "?";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return Math.round(bytes / 1024.0) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB",
                bytes / (1024.0 * 1024.0));
    }

    /** Human speed: "820 KB/s", "2.4 MB/s", "" when unknown. */
    public static String formatSpeed(long bytesPerSecond) {
        if (bytesPerSecond <= 0) return "";
        return formatBytes(bytesPerSecond) + "/s";
    }

    /**
     * Notification progress throttle: refresh at most every 500 ms,
     * always on the first and the final (100%) update, and whenever the
     * percent jumps by 5 or more so it never looks stuck.
     */
    public static boolean shouldNotifyProgress(long lastMs, int lastPct,
                                               long nowMs, int pct) {
        if (lastPct < 0 || pct >= 100) return true;
        if (pct - lastPct >= 5) return true;
        return nowMs - lastMs >= 500 && pct != lastPct;
    }

    /** Background auto-check throttle: at most once per interval. */
    public static boolean shouldAutoCheck(long lastCheckMs, long nowMs,
                                          long intervalMs) {
        return lastCheckMs <= 0 || nowMs - lastCheckMs >= intervalMs;
    }
}
