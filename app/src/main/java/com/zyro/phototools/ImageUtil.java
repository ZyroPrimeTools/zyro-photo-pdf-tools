package com.zyro.phototools;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class ImageUtil {
    private ImageUtil() {}

    public static final class Picked {
        public Bitmap bitmap;
        public int origW, origH;
        public long origBytes;
        public String name;
    }

    public static String displayName(Context c, Uri uri) {
        try (Cursor cur = c.getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null && n.length() > 0) return n;
            }
        } catch (Exception ignored) { }
        String seg = uri.getLastPathSegment();
        return seg != null ? seg : "file";
    }

    public static long displaySize(Context c, Uri uri) {
        try (Cursor cur = c.getContentResolver().query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cur != null && cur.moveToFirst() && !cur.isNull(0)) return cur.getLong(0);
        } catch (Exception ignored) { }
        return -1;
    }

    /** Decode an image (EXIF rotation applied), long side capped at maxDim. */
    public static Picked load(Context c, Uri uri, int maxDim) throws IOException {
        ContentResolver cr = c.getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open file");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("This file is not a readable image");
        }
        int rotation = 0;
        try (InputStream in = cr.openInputStream(uri)) {
            if (in != null) {
                ExifInterface exif = new ExifInterface(in);
                int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
            }
        } catch (Exception ignored) { }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = Logic.sampleSize(bounds.outWidth, bounds.outHeight, maxDim);
        Bitmap bmp;
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open file");
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new IOException("This file is not a readable image");
        if (rotation != 0) {
            Matrix m = new Matrix();
            m.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rotated != bmp) bmp.recycle();
            bmp = rotated;
        }
        // Exact cap (sample size is power-of-two, so this trims the remainder).
        if (Math.max(bmp.getWidth(), bmp.getHeight()) > maxDim) {
            int[] f = Logic.fitInside(bmp.getWidth(), bmp.getHeight(), maxDim, maxDim);
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, f[0], f[1], true);
            if (scaled != bmp) bmp.recycle();
            bmp = scaled;
        }
        Picked p = new Picked();
        p.bitmap = bmp;
        boolean swapped = rotation == 90 || rotation == 270;
        p.origW = swapped ? bounds.outHeight : bounds.outWidth;
        p.origH = swapped ? bounds.outWidth : bounds.outHeight;
        p.origBytes = displaySize(c, uri);
        p.name = displayName(c, uri);
        return p;
    }

    public static byte[] compress(Bitmap bmp, Bitmap.CompressFormat fmt, int quality)
            throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!bmp.compress(fmt, quality, out)) throw new IOException("Encoding failed");
        return out.toByteArray();
    }

    public static Bitmap.CompressFormat webpFormat() {
        if (Build.VERSION.SDK_INT >= 30) return Bitmap.CompressFormat.WEBP_LOSSY;
        return Bitmap.CompressFormat.WEBP; // Android 10 fallback
    }

    /** Centre-crop to the target aspect, then scale to exact w x h. */
    public static Bitmap cropToExact(Bitmap src, int w, int h) {
        double targetAspect = (double) w / h;
        double srcAspect = (double) src.getWidth() / src.getHeight();
        int cw, ch;
        if (srcAspect > targetAspect) {
            ch = src.getHeight();
            cw = (int) Math.round(ch * targetAspect);
        } else {
            cw = src.getWidth();
            ch = (int) Math.round(cw / targetAspect);
        }
        int x = (src.getWidth() - cw) / 2;
        int y = (src.getHeight() - ch) / 2;
        Bitmap cropped = Bitmap.createBitmap(src, x, y, cw, ch);
        Bitmap scaled = Bitmap.createScaledBitmap(cropped, w, h, true);
        if (cropped != src && cropped != scaled) cropped.recycle();
        return scaled;
    }

    public static final class Saved {
        public Uri uri;
        public String name, path;
        public long size;
    }

    /** Save image bytes to Pictures/ZyroTools via MediaStore. */
    public static Saved saveImage(Context c, byte[] bytes, String baseName, String ext, String mime)
            throws IOException {
        String name = baseName + "_" + System.currentTimeMillis() % 100000000L + "." + ext;
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        v.put(MediaStore.Images.Media.MIME_TYPE, mime);
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ZyroTools");
        v.put(MediaStore.Images.Media.IS_PENDING, 1);
        ContentResolver cr = c.getContentResolver();
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("Could not create file in Pictures");
        writeBytes(cr, uri, bytes);
        ContentValues done = new ContentValues();
        done.put(MediaStore.Images.Media.IS_PENDING, 0);
        cr.update(uri, done, null, null);
        Saved s = new Saved();
        s.uri = uri; s.name = name; s.path = "Pictures/ZyroTools/" + name; s.size = bytes.length;
        return s;
    }


    /**
     * Save image bytes with an EXACT display name into a chosen relative
     * folder (used by Form Pass packs, e.g. Pictures/ZyroTools/FormPack_FPSC_123).
     */
    public static Saved saveImageExact(Context c, byte[] bytes, String fileName,
                                       String mime, String relativePath) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
        v.put(MediaStore.Images.Media.MIME_TYPE, mime);
        v.put(MediaStore.Images.Media.RELATIVE_PATH, relativePath);
        v.put(MediaStore.Images.Media.IS_PENDING, 1);
        ContentResolver cr = c.getContentResolver();
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("Could not create file in " + relativePath);
        writeBytes(cr, uri, bytes);
        ContentValues done = new ContentValues();
        done.put(MediaStore.Images.Media.IS_PENDING, 0);
        cr.update(uri, done, null, null);
        Saved s = new Saved();
        s.uri = uri; s.name = fileName;
        s.path = relativePath + "/" + fileName; s.size = bytes.length;
        return s;
    }

    /** Save a PDF to Documents/ZyroTools, falling back to Downloads/ZyroTools. */
    public static Saved savePdf(Context c, byte[] bytes, String baseName) throws IOException {
        String name = baseName + "_" + System.currentTimeMillis() % 100000000L + ".pdf";
        ContentResolver cr = c.getContentResolver();
        String[] paths = {"Documents/ZyroTools", "Downloads/ZyroTools"};
        IOException last = null;
        for (String path : paths) {
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, path);
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = cr.insert(MediaStore.Files.getContentUri("external"), v);
                if (uri == null) throw new IOException("insert failed");
                writeBytes(cr, uri, bytes);
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                cr.update(uri, done, null, null);
                Saved s = new Saved();
                s.uri = uri; s.name = name; s.path = path + "/" + name; s.size = bytes.length;
                return s;
            } catch (Exception e) {
                last = e instanceof IOException ? (IOException) e : new IOException(e);
            }
        }
        throw last != null ? last : new IOException("Could not save PDF");
    }

    private static void writeBytes(ContentResolver cr, Uri uri, byte[] bytes) throws IOException {
        try (OutputStream out = cr.openOutputStream(uri)) {
            if (out == null) throw new IOException("Could not open output");
            out.write(bytes);
        }
    }
}
