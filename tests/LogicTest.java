import com.zyro.phototools.FormPass;
import com.zyro.phototools.Logic;
import com.zyro.phototools.UpdateLogic;

/** Plain JVM tests for pure logic. Run: ./run-tests.sh */
public class LogicTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean cond) {
        if (cond) { passed++; }
        else { failed++; System.out.println("FAIL: " + name); }
    }

    static byte[] padTo(int size) {
        byte[] b = new byte[size];
        b[0] = (byte) 0xFF; b[1] = (byte) 0xD8;
        b[size - 2] = (byte) 0xFF; b[size - 1] = (byte) 0xD9; // EOI
        return b;
    }

    static void eq(String name, long a, long b) { check(name + " (" + a + "==" + b + ")", a == b); }

    public static void main(String[] args) {
        // File size formatting
        check("0 B", Logic.formatSize(0).equals("0 B"));
        check("512 B", Logic.formatSize(512).equals("512 B"));
        check("1.0 KB", Logic.formatSize(1024).equals("1.0 KB"));
        check("50 KB", Logic.formatSize(50 * 1024).equals("50 KB"));
        check("1.50 MB", Logic.formatSize(1536 * 1024).equals("1.50 MB"));
        check("unknown", Logic.formatSize(-1).equals("Unknown"));

        // Target-size planning
        eq("kbToBytes 50", Logic.kbToBytes(50), 51200);
        check("fits exact", Logic.fitsTarget(51200, 51200));
        check("fits under", Logic.fitsTarget(40000, 51200));
        check("not fits over", !Logic.fitsTarget(51201, 51200));
        check("not fits zero", !Logic.fitsTarget(0, 51200));
        int[] q = Logic.qualitySteps();
        check("quality descending", q[0] > q[q.length - 1] && q[q.length - 1] >= 10);
        double[] s = Logic.scaleSteps();
        check("scale starts 1.0", s[0] == 1.0);
        check("scale descending", s[s.length - 1] < 0.3);
        check("valid kb 20", Logic.validTargetKb(20));
        check("invalid kb 2", !Logic.validTargetKb(2));
        check("invalid kb 9999", !Logic.validTargetKb(9999));

        // Dimension / aspect math
        int[] f = Logic.fitInside(4000, 3000, 1000, 1000);
        eq("fit w", f[0], 1000); eq("fit h", f[1], 750);
        int[] f2 = Logic.fitInside(800, 600, 1000, 1000);
        eq("fit no upscale w", f2[0], 800); eq("fit no upscale h", f2[1], 600);
        eq("heightForWidth", Logic.heightForWidth(413, 531, 826), 1062);
        eq("widthForHeight", Logic.widthForHeight(413, 531, 1062), 826);
        check("sample 8000->2 for 4000", Logic.sampleSize(8000, 6000, 4000) == 2);
        check("sample small 1", Logic.sampleSize(1000, 800, 4000) == 1);
        // Decoded long side never exceeds the cap (OOM guard)
        check("sample cap exact 4000", Logic.sampleSize(4000, 3000, 4000) == 1);
        check("sample cap 4001 steps up", Logic.sampleSize(4001, 3000, 4000) == 2);
        check("sample cap 8001 ceil steps up",
                Logic.sampleSize(8001, 100, 4000) == 4);
        check("sample cap 12000->4", Logic.sampleSize(12000, 9000, 4000) == 4);
        check("sample cap decoded within maxDim",
                (12000 + Logic.sampleSize(12000, 9000, 4000) - 1)
                        / Logic.sampleSize(12000, 9000, 4000) <= 4000);
        check("sample cap huge photo", Logic.sampleSize(50000, 40000, 2000) == 32);
        check("sample cap bad input", Logic.sampleSize(0, 0, 4000) == 1
                && Logic.sampleSize(8000, 6000, 0) == 1);

        // PDF page sizing
        int[] a4 = Logic.pdfPageSize(0, 1000, 1500);
        eq("A4 portrait w", a4[0], 595); eq("A4 portrait h", a4[1], 842);
        int[] a4l = Logic.pdfPageSize(0, 1500, 1000);
        eq("A4 landscape w", a4l[0], 842); eq("A4 landscape h", a4l[1], 595);
        int[] letter = Logic.pdfPageSize(1, 1000, 1500);
        eq("Letter w", letter[0], 612); eq("Letter h", letter[1], 792);
        int[] fit = Logic.pdfPageSize(2, 2000, 1000);
        check("Fit capped", Math.max(fit[0], fit[1]) <= 842 && fit[0] > fit[1]);

        int[] r = Logic.pdfDrawRect(595, 842, 1000, 1000, 36);
        eq("draw square w", r[2], 523);
        eq("draw centred x", r[0], (595 - 523) / 2);
        check("draw inside page", r[1] >= 36 && r[1] + r[3] <= 842 - 36);
        int[] r0 = Logic.pdfDrawRect(595, 842, 595, 842, 0);
        eq("draw no margin w", r0[2], 595); eq("draw no margin h", r0[3], 842);

        eq("render 595pt@150dpi", Logic.pdfRenderWidth(595, 150, 3000), 1240);
        eq("render capped", Logic.pdfRenderWidth(2000, 300, 3000), 3000);

        // Passport sheet layout: 8 cells inside 1800x1200, no overlap
        boolean inside = true;
        for (int i = 0; i < 8; i++) {
            int[] c = Logic.sheetCell(i);
            if (c[0] < 0 || c[1] < 0
                    || c[0] + Logic.PASSPORT_W > Logic.SHEET_W
                    || c[1] + Logic.PASSPORT_H > Logic.SHEET_H) inside = false;
        }
        check("sheet cells inside", inside);
        int[] c0 = Logic.sheetCell(0), c1 = Logic.sheetCell(1), c4 = Logic.sheetCell(4);
        check("sheet cols advance", c1[0] > c0[0] && c1[1] == c0[1]);
        check("sheet rows advance", c4[1] > c0[1] && c4[0] == c0[0]);
        // symmetric margins
        int[] c7 = Logic.sheetCell(7);
        eq("sheet left margin = right margin", c0[0], Logic.SHEET_W - (c7[0] + Logic.PASSPORT_W));

        // Crop clamping
        check("clamp left", Logic.clampOffset(50, 600, 400) == 0);
        check("clamp right", Logic.clampOffset(-300, 600, 400) == -200);
        check("clamp inside", Logic.clampOffset(-100, 600, 400) == -100);
        check("clamp centre small", Logic.clampOffset(0, 300, 400) == 50);


        // ---- Form Pass presets / range targeting / checker ----
        check("7 presets", FormPass.PRESETS.length == 7);
        FormPass.Preset fpsc = FormPass.PRESETS[0];
        check("FPSC photo under 30KB", fpsc.items[0].maxKb == 30 && fpsc.items[0].minKb == 0);
        eq("FPSC target safe under max", fpsc.items[0].targetKb(), 26);
        FormPass.Preset ppsc = FormPass.PRESETS[1];
        check("PPSC has photo+CNIC", ppsc.items.length == 2
                && ppsc.items[1].key.equals("cnic") && ppsc.items[1].maxKb == 25);
        FormPass.Preset ibps = FormPass.PRESETS[4];
        eq("IBPS photo target middle 35", ibps.items[0].targetKb(), 35);
        eq("IBPS signature target middle 15", ibps.items[1].targetKb(), 15);
        check("IBPS dims", ibps.items[0].width == 200 && ibps.items[0].height == 230
                && ibps.items[1].width == 140 && ibps.items[1].height == 60);
        FormPass.Preset upsc = FormPass.PRESETS[6];
        eq("UPSC photo target middle 160", upsc.items[0].targetKb(), 160);
        FormPass.Preset custom = FormPass.customPreset(20, 50, 413, 531);
        eq("Custom target middle 35", custom.items[0].targetKb(), 35);
        for (FormPass.Preset pr : FormPass.PRESETS) {
            for (FormPass.ItemSpec it : pr.items) {
                int t = it.targetKb();
                check(pr.id + "/" + it.key + " target in range",
                        t <= it.maxKb && (it.minKb == 0 || t >= it.minKb));
            }
        }

        byte[] jpg = padTo(35 * 1024);
        jpg[2] = (byte) 0xFF;
        check("isJpeg true", FormPass.isJpeg(jpg));
        check("isJpeg false", !FormPass.isJpeg(new byte[]{1, 2, 3, 4}));
        check("IBPS checker pass",
                FormPass.allPass(FormPass.check(ibps.items[0], jpg, 200, 230)));
        byte[] tooSmall = padTo(10 * 1024);
        check("IBPS checker rejects too small",
                !FormPass.allPass(FormPass.check(ibps.items[0], tooSmall, 200, 230)));
        byte[] tooBig = padTo(60 * 1024);
        check("IBPS checker rejects too big",
                !FormPass.allPass(FormPass.check(ibps.items[0], tooBig, 200, 230)));
        check("checker rejects wrong dims",
                !FormPass.allPass(FormPass.check(ibps.items[0], jpg, 413, 531)));
        check("UPSC dims in range pass",
                FormPass.allPass(FormPass.check(upsc.items[0],
                        padTo(160 * 1024), 800, 800)));
        check("UPSC dims out of range fail",
                !FormPass.allPass(FormPass.check(upsc.items[0],
                        padTo(160 * 1024), 400, 400)));

        // JPEG padding lifts a too-small file into range, image bytes preserved
        byte[] small = new byte[8 * 1024];
        small[0] = (byte) 0xFF; small[1] = (byte) 0xD8; small[2] = (byte) 0xFF;
        small[small.length - 2] = (byte) 0xFF; small[small.length - 1] = (byte) 0xD9;
        byte[] padded = FormPass.padJpegTo(small, 35 * 1024L);
        eq("padded exact size", padded.length, 35 * 1024L);
        check("padded still jpeg", FormPass.isJpeg(padded));
        check("padded ends with EOI",
                (padded[padded.length - 2] & 0xFF) == 0xFF
                        && (padded[padded.length - 1] & 0xFF) == 0xD9);
        check("pad no-op when big enough",
                FormPass.padJpegTo(padded, 10 * 1024L).length == padded.length);
        check("padded passes IBPS checker",
                FormPass.allPass(FormPass.check(ibps.items[0], padded, 200, 230)));

        // Pad never overshoots the form maximum
        byte[] capped = FormPass.padJpegTo(small, 35 * 1024L, 20 * 1024L);
        eq("pad clamped to max exact", capped.length, 20 * 1024L);
        check("pad clamped still jpeg with EOI", FormPass.isJpeg(capped));
        byte[] nearMax = padTo(20 * 1024 - 2);
        byte[] nearPadded = FormPass.padJpegTo(nearMax, 35 * 1024L, 20 * 1024L);
        check("pad remainder under 4 never overshoots max",
                nearPadded.length <= 20 * 1024);
        byte[] exactFit = FormPass.padJpegTo(padTo(1000), 1004, 1004);
        eq("pad smallest segment exact", exactFit.length, 1004);

        // Checker requires EOI: truncated JPEG fails format
        byte[] truncated = padTo(35 * 1024);
        truncated[truncated.length - 1] = 0;
        check("isJpeg rejects missing EOI", !FormPass.isJpeg(truncated));
        check("checker rejects truncated jpg",
                !FormPass.allPass(FormPass.check(ibps.items[0], truncated, 200, 230)));

        // Custom preset validation / clamping
        FormPass.Preset wild = FormPass.customPreset(-5, 2, 99999, -1);
        check("custom max clamped up", wild.items[0].maxKb == 5);
        check("custom min clamped", wild.items[0].minKb == 0);
        check("custom width clamped", wild.items[0].width == 4000);
        check("custom height clamped", wild.items[0].height == 10);
        FormPass.Preset inverted = FormPass.customPreset(80, 50, 413, 531);
        check("custom min below max", inverted.items[0].minKb < inverted.items[0].maxKb);
        check("custom target in range",
                inverted.items[0].targetKb() >= inverted.items[0].minKb
                        && inverted.items[0].targetKb() <= inverted.items[0].maxKb);
        FormPass.Preset huge = FormPass.customPreset(0, 999999, 413, 531);
        check("custom max capped", huge.items[0].maxKb == 10240);


        // ---- Updater (v2.0.9): version compare, release parse, no-redownload ----
        check("version 2.0.9 < 2.1.0",
                UpdateLogic.compareVersions("2.0.9", "2.1.0") < 0);
        check("version v2.1.0 > 2.0.9",
                UpdateLogic.compareVersions("v2.1.0", "2.0.9") > 0);
        check("version equal",
                UpdateLogic.compareVersions("2.0.9", "v2.0.9") == 0);
        check("version 2.0.10 > 2.0.9",
                UpdateLogic.compareVersions("2.0.10", "2.0.9") > 0);

        String releaseJson = "{\"tag_name\":\"v2.1.0\","
                + "\"body\":\"Whats new\\nversionCode: 12\\nFixes\","
                + "\"assets\":[{\"name\":\"notes.txt\",\"size\":10,"
                + "\"browser_download_url\":\"https://example.com/notes.txt\"},"
                + "{\"name\":\"Zyro-Photo-PDF-Tools-v2.1.0.apk\",\"size\":250000,"
                + "\"browser_download_url\":\"https://github.com/ZyroPrimeTools/"
                + "zyro-photo-pdf-tools/releases/download/v2.1.0/"
                + "Zyro-Photo-PDF-Tools-v2.1.0.apk\"}]}";
        UpdateLogic.Release rel = UpdateLogic.parseRelease(releaseJson);
        check("release tag parsed", "v2.1.0".equals(rel.tag));
        check("release name parsed", "2.1.0".equals(rel.versionName));
        eq("release versionCode parsed", rel.versionCode, 12);
        check("release apk asset picked", rel.apkName.endsWith(".apk"));
        eq("release apk size parsed", rel.apkSize, 250000);
        check("release usable", rel.usable());
        check("empty release not usable",
                !UpdateLogic.parseRelease("{}").usable());
        check("release without versionCode not usable",
                !UpdateLogic.parseRelease("{\"tag_name\":\"v9.9.9\"}").usable());

        check("decide up to date",
                UpdateLogic.decide(11, 11, -1, false)
                        == UpdateLogic.Decision.UP_TO_DATE);
        check("decide older remote up to date",
                UpdateLogic.decide(11, 10, 10, true)
                        == UpdateLogic.Decision.UP_TO_DATE);
        check("decide download new",
                UpdateLogic.decide(11, 12, -1, false)
                        == UpdateLogic.Decision.DOWNLOAD);
        check("decide never redownload same update",
                UpdateLogic.decide(11, 12, 12, true)
                        == UpdateLogic.Decision.ALREADY_DOWNLOADED);
        check("decide redownload only if file invalid",
                UpdateLogic.decide(11, 12, 12, false)
                        == UpdateLogic.Decision.DOWNLOAD);
        check("decide newer than downloaded downloads",
                UpdateLogic.decide(11, 13, 12, true)
                        == UpdateLogic.Decision.DOWNLOAD);
        // update.json (raw, no API rate limit) parse + fallback decide
        String uj = "{\"versionCode\":15,\"versionName\":\"2.0.13\","
                + "\"tag\":\"v2.0.13\",\"apkUrl\":\"https://github.com/"
                + "ZyroPrimeTools/zyro-photo-pdf-tools/releases/download/"
                + "v2.0.13/Zyro-Photo-PDF-Tools.apk\",\"apkSize\":259735}";
        UpdateLogic.Release ur = UpdateLogic.parseUpdateJson(uj);
        check("update.json usable", ur.usable());
        eq("update.json versionCode", ur.versionCode, 15);
        check("update.json name", "2.0.13".equals(ur.versionName));
        check("update.json tag", "v2.0.13".equals(ur.tag));
        check("update.json apk name", "Zyro-Photo-PDF-Tools.apk".equals(ur.apkName));
        eq("update.json apk size", ur.apkSize, 259735);
        check("update.json empty not usable",
                !UpdateLogic.parseUpdateJson("{}").usable());
        check("fallback decide downloads newer from update.json",
                UpdateLogic.decide(14, ur.versionCode, -1, false)
                        == UpdateLogic.Decision.DOWNLOAD);
        check("fallback decide never redownloads",
                UpdateLogic.decide(14, ur.versionCode, 15, true)
                        == UpdateLogic.Decision.ALREADY_DOWNLOADED);
        check("auto check throttle blocks",
                !UpdateLogic.shouldAutoCheck(1000, 2000, 6 * 3600 * 1000L));
        check("auto check throttle allows",
                UpdateLogic.shouldAutoCheck(0, 2000, 6 * 3600 * 1000L));
        check("auto check 15 min allows after interval",
                UpdateLogic.shouldAutoCheck(1000, 1000 + 15 * 60 * 1000L,
                        15 * 60 * 1000L));
        check("auto check 15 min blocks before interval",
                !UpdateLogic.shouldAutoCheck(1000, 1000 + 14 * 60 * 1000L,
                        15 * 60 * 1000L));

        // Smooth download progress helpers
        check("progress percent half",
                UpdateLogic.progressPercent(50, 100) == 50);
        check("progress percent caps at 100",
                UpdateLogic.progressPercent(150, 100) == 100);
        check("progress percent unknown total",
                UpdateLogic.progressPercent(50, -1) == -1);
        check("format bytes KB",
                UpdateLogic.formatBytes(259735).equals("254 KB"));
        check("format speed",
                UpdateLogic.formatSpeed(820 * 1024).equals("820 KB/s"));
        check("notify progress first always",
                UpdateLogic.shouldNotifyProgress(0, -1, 0, 0));
        check("notify progress throttled",
                !UpdateLogic.shouldNotifyProgress(1000, 40, 1200, 41));
        check("notify progress after 500ms",
                UpdateLogic.shouldNotifyProgress(1000, 40, 1600, 41));
        check("notify progress big jump",
                UpdateLogic.shouldNotifyProgress(1000, 40, 1100, 46));
        check("notify progress final always",
                UpdateLogic.shouldNotifyProgress(1000, 99, 1050, 100));

        // Download host pin: github.com + *.githubusercontent.com only
        check("host pin github release ok", UpdateLogic.isAllowedDownloadUrl(
                "https://github.com/ZyroPrimeTools/zyro-photo-pdf-tools/"
                        + "releases/download/v2.0.18/Zyro-Photo-PDF-Tools.apk"));
        check("host pin objects redirect ok", UpdateLogic.isAllowedDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/x.apk"));
        check("host pin raw ok", UpdateLogic.isAllowedDownloadUrl(
                "https://raw.githubusercontent.com/ZyroPrimeTools/x/main/update.json"));
        check("host pin evil subdomain refused", !UpdateLogic.isAllowedDownloadUrl(
                "https://github.com.evil.example/x.apk"));
        check("host pin lookalike refused", !UpdateLogic.isAllowedDownloadUrl(
                "https://evilgithub.com/x.apk"));
        check("host pin bare githubusercontent refused",
                !UpdateLogic.isAllowedDownloadUrl(
                        "https://githubusercontent.com/x.apk"));
        check("host pin http refused", !UpdateLogic.isAllowedDownloadUrl(
                "http://github.com/x.apk"));
        check("host pin api not a download host",
                !UpdateLogic.isAllowedDownloadUrl(
                        "https://api.github.com/repos/x/y/releases/latest"));
        check("host pin api ok for metadata", UpdateLogic.isAllowedUpdateUrl(
                "https://api.github.com/repos/x/y/releases/latest"));
        check("host pin null refused", !UpdateLogic.isAllowedDownloadUrl(null));
        check("release on foreign host not usable",
                !UpdateLogic.parseUpdateJson("{\"versionCode\":99,"
                        + "\"versionName\":\"9.9.9\",\"tag\":\"v9.9.9\","
                        + "\"apkUrl\":\"https://evil.example/x.apk\","
                        + "\"apkSize\":123}").usable());

        System.out.println("Tests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
