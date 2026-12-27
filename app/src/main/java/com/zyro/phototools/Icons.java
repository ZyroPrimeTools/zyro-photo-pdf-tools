package com.zyro.phototools;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Premium vector icon set (v2.0.16): clean Font Awesome style line glyphs
 * drawn with Canvas paths on a 24 unit grid, one consistent stroke weight,
 * rounded caps and joins. No letters, no emoji, crisp at any size.
 */
public final class Icons {
    private Icons() {}

    public static final int FORM_PASS = 1;
    public static final int PHOTO_SIZE = 2;
    public static final int PASSPORT = 3;
    public static final int IMAGE_PDF = 4;
    public static final int PDF_IMAGES = 5;
    public static final int RESIZE = 6;
    public static final int PORTRAIT = 7;
    public static final int SIGNATURE = 8;
    public static final int CNIC = 9;
    public static final int CHECK = 10;
    public static final int TARGET = 11;
    public static final int PACK = 12;
    public static final int HISTORY = 13;
    public static final int SEARCH = 14;
    public static final int APPEARANCE = 15;
    public static final int UPDATE = 16;
    public static final int STAR = 17;
    public static final int SHIELD = 18;
    public static final int OFFLINE = 19;
    public static final int GRID = 20;
    public static final int GEAR = 21;
    public static final int CLOCK = 22;
    public static final int INFO = 23;
    public static final int FOLDER = 24;
    public static final int SHARE = 25;

    /** Standalone icon view (tab bar, settings rows). */
    public static View view(Context c, int icon, int color, int sizeDp) {
        IconView v = new IconView(c, icon, color);
        int s = Ui.dp(c, sizeDp);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(s, s));
        return v;
    }

    static final class IconView extends View {
        private final int icon;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context c, int icon, int color) {
            super(c);
            this.icon = icon;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(color);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight());
            if (size <= 0) return;
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24f, size / 24f);
            stroke.setStrokeWidth(1.9f);
            drawIcon(canvas, icon, stroke, fill);
            canvas.restore();
        }
    }

    private static void line(Canvas c, Paint p, float x1, float y1, float x2, float y2) {
        c.drawLine(x1, y1, x2, y2, p);
    }

    private static void rrect(Canvas c, Paint p, float l, float t, float r, float b, float rad) {
        c.drawRoundRect(new RectF(l, t, r, b), rad, rad, p);
    }

    private static void person(Canvas c, Paint s, Paint f, float cx, float cy, float headR) {
        c.drawCircle(cx, cy, headR, s);
        Path shoulders = new Path();
        shoulders.moveTo(cx - headR * 1.9f, cy + headR * 3.1f);
        shoulders.cubicTo(cx - headR * 1.9f, cy + headR * 1.7f,
                cx - headR * 0.9f, cy + headR * 1.25f, cx, cy + headR * 1.25f);
        shoulders.cubicTo(cx + headR * 0.9f, cy + headR * 1.25f,
                cx + headR * 1.9f, cy + headR * 1.7f,
                cx + headR * 1.9f, cy + headR * 3.1f);
        c.drawPath(shoulders, s);
    }

    private static void imageGlyph(Canvas c, Paint s, Paint f,
                                   float l, float t, float r, float b) {
        rrect(c, s, l, t, r, b, 2f);
        c.drawCircle(l + (r - l) * 0.3f, t + (b - t) * 0.32f, 1.5f, f);
        Path m = new Path();
        m.moveTo(l + 1.2f, b - 1.2f);
        m.lineTo(l + (r - l) * 0.42f, t + (b - t) * 0.52f);
        m.lineTo(l + (r - l) * 0.62f, t + (b - t) * 0.72f);
        m.lineTo(l + (r - l) * 0.76f, t + (b - t) * 0.58f);
        m.lineTo(r - 1.2f, b - 1.2f);
        c.drawPath(m, s);
    }

    private static void docGlyph(Canvas c, Paint s, float l, float t, float r, float b) {
        Path d = new Path();
        float fold = (r - l) * 0.32f;
        d.moveTo(l, t);
        d.lineTo(r - fold, t);
        d.lineTo(r, t + fold);
        d.lineTo(r, b);
        d.lineTo(l, b);
        d.close();
        c.drawPath(d, s);
        Path corner = new Path();
        corner.moveTo(r - fold, t);
        corner.lineTo(r - fold, t + fold);
        corner.lineTo(r, t + fold);
        c.drawPath(corner, s);
    }

    static void drawIcon(Canvas c, int icon, Paint s, Paint f) {
        switch (icon) {
            case FORM_PASS: {
                // Badge with check
                Path badge = new Path();
                badge.moveTo(12, 3);
                badge.lineTo(19.5f, 5.5f);
                badge.lineTo(19.5f, 12);
                badge.cubicTo(19.5f, 16.5f, 16.2f, 19.4f, 12, 21);
                badge.cubicTo(7.8f, 19.4f, 4.5f, 16.5f, 4.5f, 12);
                badge.lineTo(4.5f, 5.5f);
                badge.close();
                c.drawPath(badge, s);
                Path tick = new Path();
                tick.moveTo(8.6f, 12.2f);
                tick.lineTo(11.1f, 14.7f);
                tick.lineTo(15.6f, 9.6f);
                c.drawPath(tick, s);
                break;
            }
            case PHOTO_SIZE: {
                // Image with shrink arrows pointing inward
                imageGlyph(c, s, f, 3.5f, 4f, 16.5f, 15f);
                line(c, s, 20.5f, 20.5f, 15.8f, 15.8f);
                Path ah = new Path();
                ah.moveTo(15.8f, 19.6f);
                ah.lineTo(15.8f, 15.8f);
                ah.lineTo(19.6f, 15.8f);
                c.drawPath(ah, s);
                break;
            }
            case PASSPORT: {
                // ID card with person and lines
                rrect(c, s, 2.8f, 5f, 21.2f, 19f, 2.6f);
                person(c, s, f, 8.2f, 10.2f, 2.1f);
                line(c, s, 13.6f, 9.4f, 18.4f, 9.4f);
                line(c, s, 13.6f, 12.6f, 18.4f, 12.6f);
                line(c, s, 13.6f, 15.8f, 16.6f, 15.8f);
                break;
            }
            case IMAGE_PDF: {
                // Image turning into a document
                imageGlyph(c, s, f, 2.8f, 3.5f, 13.5f, 12.5f);
                docGlyph(c, s, 12.5f, 9.5f, 21.2f, 20.8f);
                line(c, s, 15f, 16.4f, 18.8f, 16.4f);
                line(c, s, 15f, 18.8f, 18.8f, 18.8f);
                break;
            }
            case PDF_IMAGES: {
                // Document turning into image tiles
                docGlyph(c, s, 3f, 3.2f, 13.5f, 16.5f);
                line(c, s, 5.6f, 10.6f, 11f, 10.6f);
                line(c, s, 5.6f, 13.4f, 11f, 13.4f);
                rrect(c, s, 13.8f, 12.8f, 21f, 20.8f, 1.8f);
                c.drawCircle(16f, 15.2f, 1.15f, f);
                Path m = new Path();
                m.moveTo(14.6f, 19.8f);
                m.lineTo(17.2f, 16.8f);
                m.lineTo(18.6f, 18.4f);
                m.lineTo(19.6f, 17.4f);
                m.lineTo(20.4f, 19.8f);
                c.drawPath(m, s);
                break;
            }
            case RESIZE: {
                // Expand corners with convert arrows
                Path tl = new Path();
                tl.moveTo(9.5f, 4f); tl.lineTo(4f, 4f); tl.lineTo(4f, 9.5f);
                c.drawPath(tl, s);
                Path br = new Path();
                br.moveTo(14.5f, 20f); br.lineTo(20f, 20f); br.lineTo(20f, 14.5f);
                c.drawPath(br, s);
                line(c, s, 4.6f, 4.6f, 10.2f, 10.2f);
                line(c, s, 19.4f, 19.4f, 13.8f, 13.8f);
                break;
            }
            case PORTRAIT: {
                rrect(c, s, 4.5f, 3f, 19.5f, 21f, 2.6f);
                person(c, s, f, 12f, 9.6f, 3f);
                break;
            }
            case SIGNATURE: {
                // Pen over a signature curve
                Path curve = new Path();
                curve.moveTo(3.5f, 18.5f);
                curve.cubicTo(6.5f, 12.5f, 8.5f, 20.5f, 11f, 15f);
                curve.cubicTo(12.6f, 11.6f, 14.5f, 17.5f, 17f, 15.8f);
                c.drawPath(curve, s);
                line(c, s, 3.5f, 21.2f, 20.5f, 21.2f);
                Path pen = new Path();
                pen.moveTo(15.2f, 10.8f);
                pen.lineTo(19.8f, 4.6f);
                pen.lineTo(21.6f, 6.2f);
                pen.lineTo(17.2f, 12.2f);
                pen.lineTo(14.6f, 12.8f);
                pen.close();
                c.drawPath(pen, s);
                break;
            }
            case CNIC: {
                // Card with chip and lines
                rrect(c, s, 2.8f, 5.5f, 21.2f, 18.5f, 2.6f);
                rrect(c, s, 5.4f, 8.6f, 10.2f, 12.4f, 1.2f);
                line(c, s, 5.4f, 10.5f, 10.2f, 10.5f);
                line(c, s, 12.8f, 9.2f, 18.6f, 9.2f);
                line(c, s, 12.8f, 12.2f, 18.6f, 12.2f);
                line(c, s, 5.4f, 15.8f, 13.5f, 15.8f);
                break;
            }
            case CHECK: {
                c.drawCircle(12, 12, 8.6f, s);
                Path tick = new Path();
                tick.moveTo(8.2f, 12.4f);
                tick.lineTo(11f, 15.2f);
                tick.lineTo(16f, 9.4f);
                c.drawPath(tick, s);
                break;
            }
            case TARGET: {
                c.drawCircle(12, 12, 8.6f, s);
                c.drawCircle(12, 12, 4.9f, s);
                c.drawCircle(12, 12, 1.7f, f);
                break;
            }
            case PACK:
            case FOLDER: {
                Path folder = new Path();
                folder.moveTo(3.2f, 6.5f);
                folder.lineTo(9.5f, 6.5f);
                folder.lineTo(11.5f, 9f);
                folder.lineTo(20.8f, 9f);
                folder.lineTo(20.8f, 18.8f);
                folder.lineTo(3.2f, 18.8f);
                folder.close();
                c.drawPath(folder, s);
                if (icon == PACK) {
                    Path tick = new Path();
                    tick.moveTo(9.2f, 14.2f);
                    tick.lineTo(11.4f, 16.2f);
                    tick.lineTo(15.2f, 12.2f);
                    c.drawPath(tick, s);
                }
                break;
            }
            case HISTORY:
            case CLOCK: {
                c.drawCircle(12, 12, 8.6f, s);
                Path hands = new Path();
                hands.moveTo(12, 7.4f);
                hands.lineTo(12, 12.2f);
                hands.lineTo(15.6f, 14.2f);
                c.drawPath(hands, s);
                break;
            }
            case SEARCH: {
                c.drawCircle(10.6f, 10.6f, 6.4f, s);
                line(c, s, 15.4f, 15.4f, 20.6f, 20.6f);
                break;
            }
            case APPEARANCE: {
                c.drawCircle(12, 12, 8.6f, s);
                Path half = new Path();
                half.addArc(new RectF(3.4f, 3.4f, 20.6f, 20.6f), -90, 180);
                half.close();
                c.drawPath(half, f);
                break;
            }
            case UPDATE: {
                Path arc = new Path();
                arc.addArc(new RectF(4.2f, 4.2f, 19.8f, 19.8f), -55, 275);
                c.drawPath(arc, s);
                Path ah = new Path();
                ah.moveTo(19.9f, 3.6f);
                ah.lineTo(19.7f, 8.6f);
                ah.lineTo(15f, 7.2f);
                c.drawPath(ah, s);
                break;
            }
            case STAR: {
                Path star = new Path();
                double cx = 12, cy = 12.4, outer = 8.8, inner = 3.9;
                for (int i = 0; i < 10; i++) {
                    double r = (i % 2 == 0) ? outer : inner;
                    double a = Math.toRadians(-90 + i * 36);
                    float x = (float) (cx + r * Math.cos(a));
                    float y = (float) (cy + r * Math.sin(a));
                    if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
                }
                star.close();
                c.drawPath(star, s);
                break;
            }
            case SHIELD: {
                Path shield = new Path();
                shield.moveTo(12, 3);
                shield.lineTo(19.5f, 5.5f);
                shield.lineTo(19.5f, 12);
                shield.cubicTo(19.5f, 16.5f, 16.2f, 19.4f, 12, 21);
                shield.cubicTo(7.8f, 19.4f, 4.5f, 16.5f, 4.5f, 12);
                shield.lineTo(4.5f, 5.5f);
                shield.close();
                c.drawPath(shield, s);
                c.drawCircle(12, 10.4f, 2.2f, s);
                line(c, s, 12, 12.6f, 12, 16.4f);
                break;
            }
            case OFFLINE: {
                // Cloud with slash
                Path cloud = new Path();
                cloud.moveTo(7, 18.5f);
                cloud.cubicTo(4.2f, 18.5f, 3, 16.4f, 3.6f, 14.2f);
                cloud.cubicTo(4.1f, 12.3f, 5.8f, 11.2f, 7.6f, 11.4f);
                cloud.cubicTo(8.6f, 8.6f, 11.2f, 6.8f, 14.2f, 7.4f);
                cloud.cubicTo(17.2f, 8f, 19.2f, 10.2f, 19.4f, 13);
                cloud.cubicTo(20.8f, 13.8f, 21.2f, 15.8f, 20.4f, 17.2f);
                cloud.cubicTo(19.8f, 18.2f, 18.6f, 18.5f, 17.4f, 18.5f);
                cloud.close();
                c.drawPath(cloud, s);
                line(c, s, 4f, 4f, 20f, 20f);
                break;
            }
            case GRID: {
                rrect(c, s, 4f, 4f, 10.6f, 10.6f, 2f);
                rrect(c, s, 13.4f, 4f, 20f, 10.6f, 2f);
                rrect(c, s, 4f, 13.4f, 10.6f, 20f, 2f);
                rrect(c, s, 13.4f, 13.4f, 20f, 20f, 2f);
                break;
            }
            case GEAR: {
                c.drawCircle(12, 12, 3.4f, s);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    float x1 = (float) (12 + 5.6 * Math.cos(a));
                    float y1 = (float) (12 + 5.6 * Math.sin(a));
                    float x2 = (float) (12 + 8.4 * Math.cos(a));
                    float y2 = (float) (12 + 8.4 * Math.sin(a));
                    line(c, s, x1, y1, x2, y2);
                }
                break;
            }
            case INFO: {
                c.drawCircle(12, 12, 8.6f, s);
                c.drawCircle(12, 8.2f, 1.35f, f);
                line(c, s, 12, 11.4f, 12, 16.6f);
                break;
            }
            case SHARE: {
                c.drawCircle(6.5f, 12, 2.7f, s);
                c.drawCircle(17.5f, 5.5f, 2.7f, s);
                c.drawCircle(17.5f, 18.5f, 2.7f, s);
                line(c, s, 8.9f, 10.7f, 15.1f, 6.8f);
                line(c, s, 8.9f, 13.3f, 15.1f, 17.2f);
                break;
            }
            default: {
                c.drawCircle(12, 12, 8.6f, s);
                break;
            }
        }
    }
}
