package com.zyro.phototools;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * Calm mesh-gradient background (blue / violet / pink blobs over deep navy
 * in dark mode, pastel in light mode) so glass cards have colour to refract.
 * Drawn once per frame with radial gradients; no bitmaps, stays light.
 */
public class GlassBackground extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GlassBackground(Context c) { super(c); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return; // zero-size: nothing to paint yet
        canvas.drawColor(Ui.BG);
        if (Ui.dark) {
            blob(canvas, w * 0.08f, h * 0.04f, w * 0.85f, Color.argb(150, 30, 64, 175));
            blob(canvas, w * 1.02f, h * 0.34f, w * 0.8f, Color.argb(135, 91, 33, 182));
            blob(canvas, w * 0.25f, h * 1.02f, w * 0.9f, Color.argb(110, 131, 24, 93));
            blob(canvas, w * 0.95f, h * 0.92f, w * 0.6f, Color.argb(90, 8, 110, 160));
        } else {
            blob(canvas, w * 0.05f, h * 0.03f, w * 0.9f, Color.argb(200, 191, 219, 254));
            blob(canvas, w * 1.05f, h * 0.3f, w * 0.8f, Color.argb(190, 233, 213, 255));
            blob(canvas, w * 0.2f, h * 1.05f, w * 0.95f, Color.argb(190, 252, 231, 243));
            blob(canvas, w * 0.98f, h * 0.95f, w * 0.55f, Color.argb(150, 254, 240, 190));
        }
    }

    private void blob(Canvas canvas, float cx, float cy, float r, int color) {
        if (r <= 0) return;
        int transparent = color & 0x00FFFFFF;
        paint.setShader(new RadialGradient(cx, cy, r,
                new int[]{color, transparent}, new float[]{0f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r, paint);
        paint.setShader(null);
    }
}
