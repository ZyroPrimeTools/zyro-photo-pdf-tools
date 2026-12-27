package com.zyro.phototools;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * Portrait passport crop frame. Drag to position, pinch or slider to zoom.
 * The bitmap always covers the frame; output renders exactly what is framed.
 */
public class CropView extends View {
    private Bitmap bitmap;
    private float zoom = 1f;          // 1 = just covers the frame
    private float offsetX, offsetY;   // image top-left relative to frame, <= 0
    private float lastX, lastY;
    private final ScaleGestureDetector scaleDetector;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CropView(Context c) {
        super(c);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Ui.dp(c, 2));
        border.setColor(Color.WHITE);
        scaleDetector = new ScaleGestureDetector(c,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector d) {
                        setZoom(zoom * d.getScaleFactor());
                        return true;
                    }
                });
    }

    public void setBitmap(Bitmap b) {
        bitmap = b;
        zoom = 1f;
        centre();
        invalidate();
    }

    public boolean hasBitmap() { return bitmap != null; }
    public float getZoom() { return zoom; }

    public void setZoom(float z) {
        float old = zoom;
        zoom = Math.max(1f, Math.min(4f, z));
        if (bitmap != null && getWidth() > 0 && old > 0) {
            // Zoom around the frame centre.
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float k = zoom / old;
            offsetX = cx - (cx - offsetX) * k;
            offsetY = cy - (cy - offsetY) * k;
            clamp();
        }
        invalidate();
    }

    private float baseScale() {
        if (bitmap == null || getWidth() == 0) return 1f;
        return Math.max((float) getWidth() / bitmap.getWidth(),
                        (float) getHeight() / bitmap.getHeight());
    }

    private void centre() {
        if (bitmap == null) return;
        float s = baseScale() * zoom;
        offsetX = (getWidth() - bitmap.getWidth() * s) / 2f;
        offsetY = (getHeight() - bitmap.getHeight() * s) / 2f;
        clamp();
    }

    private void clamp() {
        if (bitmap == null) return;
        float s = baseScale() * zoom;
        offsetX = Logic.clampOffset(offsetX, bitmap.getWidth() * s, getWidth());
        offsetY = Logic.clampOffset(offsetY, bitmap.getHeight() * s, getHeight());
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (bitmap != null && ow > 0 && oh > 0 && (w != ow || h != oh)) {
            // Preserve the user's pan across a resize (rotation, font or
            // window change) instead of snapping back to centre.
            offsetX *= (float) w / ow;
            offsetY *= (float) h / oh;
            clamp();
        } else {
            centre();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.parseColor("#10142E"));
        if (bitmap != null) {
            float s = baseScale() * zoom;
            RectF dst = new RectF(offsetX, offsetY,
                    offsetX + bitmap.getWidth() * s,
                    offsetY + bitmap.getHeight() * s);
            canvas.drawBitmap(bitmap, null, dst, paint);
        } else {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.parseColor("#C9D4FF")); // frame is dark in both modes
            p.setTextSize(Ui.dp(getContext(), 15));
            p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Pick a photo to position it here",
                    getWidth() / 2f, getHeight() / 2f, p);
        }
        canvas.drawRect(1, 1, getWidth() - 1, getHeight() - 1, border);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaleDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX(); lastY = e.getY();
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() == 1 && bitmap != null) {
                    offsetX += e.getX() - lastX;
                    offsetY += e.getY() - lastY;
                    clamp();
                    invalidate();
                }
                lastX = e.getX(); lastY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                performClick();
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() { return super.performClick(); }

    /** Render exactly the framed area at outW x outH. Null if no photo. */
    public Bitmap renderOutput(int outW, int outH) {
        if (bitmap == null || getWidth() == 0) return null;
        float s = baseScale() * zoom;
        // Source rect currently visible in the frame.
        float srcX = -offsetX / s;
        float srcY = -offsetY / s;
        float srcW = getWidth() / s;
        float srcH = getHeight() / s;
        int x = Math.max(0, Math.round(srcX));
        int y = Math.max(0, Math.round(srcY));
        int w = Math.min(bitmap.getWidth() - x, Math.round(srcW));
        int h = Math.min(bitmap.getHeight() - y, Math.round(srcH));
        if (w <= 0 || h <= 0) return null;
        Bitmap region = Bitmap.createBitmap(bitmap, x, y, w, h);
        Bitmap out = Bitmap.createScaledBitmap(region, outW, outH, true);
        if (region != bitmap && region != out) region.recycle();
        return out;
    }
}
