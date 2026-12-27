package com.zyro.phototools;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Form Pass: data-driven form presets + checker logic (pure Java, unit-tested).
 *
 * IMPORTANT: preset rules are a convenience snapshot of published guidance.
 * The official advertisement / notification rule ALWAYS wins. Update the
 * numbers in PRESETS below when a form changes its rule; nothing else needs
 * to change.
 *
 * Key idea: many forms reject a file that is too SMALL as well as too big
 * (e.g. IBPS photo 20-50 KB). So we target the safe middle of the allowed
 * range, not just "under the maximum".
 */
public final class FormPass {
    private FormPass() {}

    public static final class ItemSpec {
        public final String key;        // photo / signature / cnic
        public final String label;      // shown to the user
        public final int minKb;         // 0 = no minimum
        public final int maxKb;
        public final int width;         // exact output width px (0 = keep aspect)
        public final int height;        // exact output height px
        public final int minWidth;      // checker dimension range (0 = unused)
        public final int maxWidth;
        public final int minHeight;
        public final int maxHeight;
        public final String background; // reminder text

        ItemSpec(String key, String label, int minKb, int maxKb, int w, int h,
                 String background) {
            this(key, label, minKb, maxKb, w, h, 0, 0, 0, 0, background);
        }

        ItemSpec(String key, String label, int minKb, int maxKb, int w, int h,
                 int minW, int maxW, int minH, int maxH, String background) {
            this.key = key; this.label = label;
            this.minKb = minKb; this.maxKb = maxKb;
            this.width = w; this.height = h;
            this.minWidth = minW; this.maxWidth = maxW;
            this.minHeight = minH; this.maxHeight = maxH;
            this.background = background;
        }

        /** Safe target size in KB: middle of the range, or safely under a max-only cap. */
        public int targetKb() {
            if (minKb > 0 && maxKb > minKb) return (minKb + maxKb) / 2;
            if (maxKb >= 1024) return 600;              // generous cap (e.g. NTS 5 MB): stay light
            return Math.max(5, (int) Math.round(maxKb * 0.88));
        }

        public String ruleText() {
            String size = minKb > 0
                    ? minKb + "-" + maxKb + " KB"
                    : "under " + (maxKb >= 1024 ? (maxKb / 1024) + " MB" : maxKb + " KB");
            String dims = width > 0 ? ", " + width + " x " + height + " px" : "";
            return label + ": JPG, " + size + dims + ". " + background;
        }

        /** One clean spec line for the guide card, e.g. "JPG \u00b7 Under 25 KB \u00b7 413 \u00d7 531 px". */
        public String specLine() {
            String size;
            if (minKb > 0) size = minKb + " to " + maxKb + " KB";
            else if (maxKb >= 1024) size = "Under " + (maxKb / 1024) + " MB";
            else size = "Under " + maxKb + " KB";
            String dims;
            if (minWidth > 0) dims = minWidth + " to " + maxWidth + " px";
            else if (width > 0) dims = width + " \u00d7 " + height + " px";
            else dims = "Any size";
            return "JPG \u00b7 " + size + " \u00b7 " + dims;
        }
    }

    public static final class Preset {
        public final String id;
        public final String name;
        public final String note;
        public final ItemSpec[] items;

        Preset(String id, String name, String note, ItemSpec... items) {
            this.id = id; this.name = name; this.note = note; this.items = items;
        }
    }

    private static ItemSpec photo(int minKb, int maxKb, int w, int h, String bg) {
        return new ItemSpec("photo", "Photo", minKb, maxKb, w, h, bg);
    }

    private static ItemSpec signature(int minKb, int maxKb, int w, int h) {
        return new ItemSpec("signature", "Signature", minKb, maxKb, w, h,
                "Black pen on plain white paper.");
    }

    /** All presets in one place. Edit numbers here when official rules change. */
    public static final Preset[] PRESETS = {
        new Preset("fpsc", "FPSC",
                "Federal Public Service Commission.",
                photo(0, 30, 413, 531, "Recent passport-size photo, plain background.")),
        new Preset("ppsc", "PPSC",
                "Punjab Public Service Commission.",
                photo(0, 25, 413, 531, "White background, recent colour photo."),
                new ItemSpec("cnic", "CNIC front", 0, 25, 1016, 638,
                        "Clear photo of the CNIC front side.")),
        new Preset("nts", "NTS",
                "National Testing Service candidate portal.",
                photo(0, 5120, 413, 531, "Passport size, blue or white background.")),
        new Preset("passport", "Online Passport",
                "DGIP e-Services. Photo size 35 x 45 mm.",
                photo(0, 20, 413, 531, "Plain white background. Under 6 months old.")),
        new Preset("ibps", "IBPS / SBI",
                "Bank exams. Minimum size also applies.",
                photo(20, 50, 200, 230, "Plain light background. Face clearly visible."),
                signature(10, 20, 140, 60)),
        new Preset("ssc", "SSC Signature",
                "Photo is captured live. Signature uploads.",
                signature(10, 20, 709, 236)),
        new Preset("upsc", "UPSC",
                "Square photo and signature.",
                new ItemSpec("photo", "Photo", 20, 300, 800, 800, 550, 1000, 550, 1000,
                        "White background. Face fills most of frame."),
                new ItemSpec("signature", "Signature", 20, 300, 450, 450, 350, 500, 350, 500,
                        "Black pen on plain white paper.")),
    };

    /** Custom rule, validated and clamped so a bad input can never make
     *  an impossible spec (min below max, sane KB and pixel ranges). */
    public static Preset customPreset(int minKb, int maxKb, int w, int h) {
        int max = Math.max(5, Math.min(10240, maxKb));
        int min = Math.max(0, Math.min(minKb, max - 1));
        int cw = Math.max(10, Math.min(4000, w));
        int ch = Math.max(10, Math.min(4000, h));
        return new Preset("custom", "Custom",
                "Your own rule from the advertisement.",
                photo(min, max, cw, ch,
                        "Follow your advertisement background rule."));
    }

    // ---- Checker ----

    public static final class Check {
        public final String label;
        public final boolean pass;
        public final String detail;
        Check(String label, boolean pass, String detail) {
            this.label = label; this.pass = pass; this.detail = detail;
        }
    }

    /** Complete JPEG only: SOI at the start AND EOI (FF D9) at the end,
     *  so a truncated file can never pass the checker as a valid JPG. */
    public static boolean isJpeg(byte[] b) {
        return b != null && b.length > 3
                && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8
                && (b[b.length - 2] & 0xFF) == 0xFF
                && (b[b.length - 1] & 0xFF) == 0xD9;
    }

    /** Verify a produced file against its spec. Background stays a human reminder. */
    public static List<Check> check(ItemSpec spec, byte[] bytes, int w, int h) {
        List<Check> out = new ArrayList<>();
        long size = bytes == null ? 0 : bytes.length;
        boolean sizeOk = size > 0
                && (spec.minKb <= 0 || size >= spec.minKb * 1024L)
                && size <= spec.maxKb * 1024L;
        String range = spec.minKb > 0
                ? spec.minKb + "-" + spec.maxKb + " KB"
                : "under " + spec.maxKb + " KB";
        out.add(new Check("Size", sizeOk,
                Logic.formatSize(size) + " (rule: " + range + ")"));

        boolean dimsOk;
        String dimsRule;
        if (spec.minWidth > 0) {
            dimsOk = w >= spec.minWidth && w <= spec.maxWidth
                    && h >= spec.minHeight && h <= spec.maxHeight;
            dimsRule = spec.minWidth + "-" + spec.maxWidth + " px square-ish";
        } else if (spec.width > 0) {
            dimsOk = w == spec.width && h == spec.height;
            dimsRule = spec.width + " x " + spec.height + " px";
        } else {
            dimsOk = w > 0 && h > 0;
            dimsRule = "any";
        }
        out.add(new Check("Dimensions", dimsOk, w + " x " + h + " px (rule: " + dimsRule + ")"));

        boolean fmtOk = isJpeg(bytes);
        out.add(new Check("Format", fmtOk,
                fmtOk ? "JPG" : "Not a complete JPG file"));
        return out;
    }

    public static boolean allPass(List<Check> checks) {
        for (Check c : checks) if (!c.pass) return false;
        return true;
    }

    /**
     * Pad a JPEG to at least targetBytes by inserting standard COM (comment)
     * segments after the SOI marker. The image itself is untouched and every
     * decoder/form accepts the file; this is how a too-small file is lifted
     * into a form's minimum-size range without hurting quality.
     */
    public static byte[] padJpegTo(byte[] jpeg, long targetBytes) {
        return padJpegTo(jpeg, targetBytes, Long.MAX_VALUE);
    }

    /**
     * Pad toward targetBytes but NEVER past maxBytes: the effective target
     * is clamped to the form maximum, segments are sized to land exactly,
     * and a remainder under 4 bytes (smaller than the smallest legal COM
     * segment) is left unpadded instead of overshooting the maximum.
     */
    public static byte[] padJpegTo(byte[] jpeg, long targetBytes, long maxBytes) {
        if (!isJpeg(jpeg)) return jpeg;
        long target = Math.min(targetBytes, maxBytes);
        if (jpeg.length >= target) return jpeg;
        long remaining = target - jpeg.length;
        if (remaining < 4) return jpeg; // cannot pad exactly; stay under max
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg[0]); out.write(jpeg[1]); // SOI
        byte[] note = "Zyro Form Pass".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        while (remaining > 0) {
            // Each COM segment: FF FE + 2-byte length (includes length bytes) + payload.
            long segTotal = Math.min(remaining, 65535L);
            long left = remaining - segTotal;
            if (left > 0 && left < 4) segTotal -= (4 - left); // land exactly
            int payload = (int) segTotal - 4;
            out.write(0xFF); out.write(0xFE);
            int len = payload + 2;
            out.write((len >> 8) & 0xFF); out.write(len & 0xFF);
            for (int i = 0; i < payload; i++) out.write(note[i % note.length]);
            remaining -= segTotal;
        }
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    public static String presetSummary(Preset p) {
        StringBuilder sb = new StringBuilder();
        sb.append(p.note).append('\n');
        for (ItemSpec it : p.items) sb.append("• ").append(it.ruleText()).append('\n');
        sb.append("Official advertisement rule always wins.");
        return sb.toString();
    }

    public static String kbRangeLabel(ItemSpec s) {
        return s.minKb > 0
                ? String.format(Locale.US, "%d-%d KB", s.minKb, s.maxKb)
                : String.format(Locale.US, "under %d KB", s.maxKb);
    }
}
