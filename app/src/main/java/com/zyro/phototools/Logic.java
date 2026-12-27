package com.zyro.phototools;

import java.util.Locale;

/** Pure logic (no Android imports) so it can be unit-tested on the JVM. */
public final class Logic {
    private Logic() {}

    public static String formatSize(long bytes) {
        if (bytes < 0) return "Unknown";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, kb < 10 ? "%.1f KB" : "%.0f KB", kb);
        double mb = kb / 1024.0;
        return String.format(Locale.US, "%.2f MB", mb);
    }

    public static long kbToBytes(int kb) { return kb * 1024L; }

    /** Quality steps tried from best to lowest when shrinking a JPEG. */
    public static int[] qualitySteps() {
        return new int[]{92, 85, 78, 70, 62, 54, 46, 38, 30, 22, 15};
    }

    /** Downscale factors tried from full size downwards. */
    public static double[] scaleSteps() {
        return new double[]{1.0, 0.9, 0.8, 0.7, 0.6, 0.5, 0.42, 0.34, 0.27, 0.2};
    }

    /** True when a result is at or under the target (small tolerance: none, exact). */
    public static boolean fitsTarget(long resultBytes, long targetBytes) {
        return resultBytes > 0 && resultBytes <= targetBytes;
    }

    /** Fit (w,h) inside (maxW,maxH) keeping aspect. Returns {w,h}, each at least 1. */
    public static int[] fitInside(int w, int h, int maxW, int maxH) {
        if (w <= 0 || h <= 0) return new int[]{1, 1};
        if (maxW <= 0) maxW = w;
        if (maxH <= 0) maxH = h;
        double s = Math.min((double) maxW / w, (double) maxH / h);
        if (s >= 1.0) return new int[]{w, h};
        return new int[]{Math.max(1, (int) Math.round(w * s)),
                         Math.max(1, (int) Math.round(h * s))};
    }

    /** Height that keeps aspect for a new width. */
    public static int heightForWidth(int origW, int origH, int newW) {
        if (origW <= 0) return Math.max(1, newW);
        return Math.max(1, (int) Math.round((double) origH * newW / origW));
    }

    public static int widthForHeight(int origW, int origH, int newH) {
        if (origH <= 0) return Math.max(1, newH);
        return Math.max(1, (int) Math.round((double) origW * newH / origH));
    }

    /**
     * Sample size (power of two) so the DECODED image is at most maxDim on
     * the long side (ceil division, so 8001px at sample 2 = 4001px decoded
     * still steps up). This caps decode memory and prevents OOM on huge
     * photos before the exact post-decode scale in ImageUtil.load.
     */
    public static int sampleSize(int w, int h, int maxDim) {
        if (w <= 0 || h <= 0 || maxDim <= 0) return 1;
        int longest = Math.max(w, h);
        int s = 1;
        while (s < 1024 && (longest + s - 1) / s > maxDim) s *= 2;
        return s;
    }

    // ---- PDF page sizing (points, 72 per inch) ----
    public static final int PAGE_A4_W = 595, PAGE_A4_H = 842;
    public static final int PAGE_LETTER_W = 612, PAGE_LETTER_H = 792;

    /** Page size for a mode; landscape images get a landscape page. mode: 0=A4 1=Letter 2=Fit */
    public static int[] pdfPageSize(int mode, int imgW, int imgH) {
        if (mode == 2) { // Fit image: cap the long side at A4 long side
            int[] f = fitInside(imgW, imgH, PAGE_A4_H, PAGE_A4_H);
            return f;
        }
        int pw = (mode == 1) ? PAGE_LETTER_W : PAGE_A4_W;
        int ph = (mode == 1) ? PAGE_LETTER_H : PAGE_A4_H;
        if (imgW > imgH) return new int[]{ph, pw};
        return new int[]{pw, ph};
    }

    /** Draw rect {x,y,w,h} for an image centred on a page with margin. */
    public static int[] pdfDrawRect(int pageW, int pageH, int imgW, int imgH, int margin) {
        int availW = Math.max(1, pageW - margin * 2);
        int availH = Math.max(1, pageH - margin * 2);
        double s = Math.min((double) availW / imgW, (double) availH / imgH);
        int dw = Math.max(1, (int) Math.round(imgW * s));
        int dh = Math.max(1, (int) Math.round(imgH * s));
        return new int[]{(pageW - dw) / 2, (pageH - dh) / 2, dw, dh};
    }

    /** Pixel width when rendering a PDF page (width in points) at a dpi, capped. */
    public static int pdfRenderWidth(int pageWidthPts, int dpi, int capPx) {
        int w = (int) Math.round(pageWidthPts * dpi / 72.0);
        return Math.max(1, Math.min(w, capPx));
    }

    // ---- Passport ----
    public static final int PASSPORT_W = 413, PASSPORT_H = 531; // 35x45mm @300dpi
    public static final int SHEET_W = 1800, SHEET_H = 1200;     // 4x6 inch @300dpi

    /** Top-left {x,y} of copy i (0..7) on the 4x6 sheet: 4 columns x 2 rows, centred. */
    public static int[] sheetCell(int i) {
        int cols = 4, rows = 2;
        double gapX = (double) (SHEET_W - cols * PASSPORT_W) / (cols + 1);
        double gapY = (double) (SHEET_H - rows * PASSPORT_H) / (rows + 1);
        int col = i % cols, row = i / cols;
        return new int[]{(int) Math.round(gapX + col * (PASSPORT_W + gapX)),
                         (int) Math.round(gapY + row * (PASSPORT_H + gapY))};
    }

    /** Clamp a crop offset so the image always covers the frame. */
    public static float clampOffset(float offset, float scaledImgSize, float frameSize) {
        float min = frameSize - scaledImgSize; // <= 0 when image covers frame
        if (min > 0) return min / 2f;          // image smaller: centre it
        if (offset > 0) return 0;
        if (offset < min) return min;
        return offset;
    }

    public static boolean validTargetKb(int kb) { return kb >= 5 && kb <= 5000; }
}
