package com.zyro.phototools;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Liquid Glass design system (v2): translucent glass cards with a bright rim
 * over a calm mesh-gradient background, dark + light following the system.
 * No green anywhere. Call Ui.init(context) before building any screen.
 */
public final class Ui {
    private Ui() {}

    public static boolean dark = true;
    public static int BG, TEXT, MUTED, GLASS, GLASS_STRONG, RIM, DANGER;
    public static int BTN_FILL, BTN_BORDER, BTN_TEXT;
    public static int PRIMARY_FILL, PRIMARY_TEXT, INK;
    public static int FIELD_FILL, FIELD_BORDER, DIVIDER, ACCENT_TEXT;
    public static int DISABLED_FILL, DISABLED_TEXT;
    public static final int ACCENT = Color.parseColor("#007AFF");   // Apple blue
    public static final int VIOLET = Color.parseColor("#AF52DE");
    public static final int PINK = Color.parseColor("#FF2D55");
    public static final int ORANGE = Color.parseColor("#FF9500");
    public static final int CYAN = Color.parseColor("#32ADE6");
    public static final int AMBER = Color.parseColor("#FFCC00");

    /** Appearance setting: 0 = System, 1 = Light, 2 = Dark (Settings). */
    public static int appearance(Context c) {
        return c.getSharedPreferences("zyro_settings", Context.MODE_PRIVATE)
                .getInt("appearance", 0);
    }

    public static void init(Context c) {
        int mode = c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        dark = mode == Configuration.UI_MODE_NIGHT_YES;
        int appearance = appearance(c);
        if (appearance == 1) dark = false;
        else if (appearance == 2) dark = true;
        if (dark) {
            BG = Color.parseColor("#0A0C1E");
            TEXT = Color.WHITE;
            MUTED = Color.parseColor("#B9C4E8");
            GLASS = Color.argb(38, 255, 255, 255);
            GLASS_STRONG = Color.argb(72, 255, 255, 255);
            RIM = Color.argb(90, 255, 255, 255);
            DANGER = Color.parseColor("#FF9FAB");
            INK = Color.parseColor("#0B1026");
            PRIMARY_FILL = Color.WHITE;
            PRIMARY_TEXT = INK;
            BTN_FILL = Color.argb(46, 255, 255, 255);
            BTN_BORDER = Color.argb(175, 255, 255, 255);
            BTN_TEXT = Color.WHITE;
            FIELD_FILL = Color.argb(54, 255, 255, 255);
            FIELD_BORDER = Color.argb(130, 255, 255, 255);
            DIVIDER = Color.argb(85, 255, 255, 255);
            ACCENT_TEXT = Color.WHITE;
            DISABLED_FILL = Color.parseColor("#343845");
            DISABLED_TEXT = Color.parseColor("#AEB4C2");
        } else {
            BG = Color.parseColor("#EDF2FF");
            TEXT = Color.parseColor("#14141A");
            MUTED = Color.parseColor("#5A648C");
            GLASS = Color.argb(165, 255, 255, 255);
            GLASS_STRONG = Color.argb(215, 255, 255, 255);
            RIM = Color.argb(175, 180, 186, 202);
            DANGER = Color.parseColor("#D70015");
            INK = Color.parseColor("#101736");
            PRIMARY_FILL = INK;
            PRIMARY_TEXT = Color.WHITE;
            BTN_FILL = Color.parseColor("#ECEEF4");
            BTN_BORDER = Color.parseColor("#8A90A6");
            BTN_TEXT = INK;
            FIELD_FILL = Color.argb(238, 255, 255, 255);
            FIELD_BORDER = Color.parseColor("#B4B9C6");
            DIVIDER = Color.parseColor("#D3D7E2");
            ACCENT_TEXT = INK;
            DISABLED_FILL = Color.parseColor("#D8DBE3");
            DISABLED_TEXT = Color.parseColor("#6B7180");
        }
    }

    /**
     * Status + navigation bar colours AND icon appearance from the current
     * mode: light mode gets dark bar icons (light-bar flags), dark mode
     * gets light icons. Call after init() and on every appearance change,
     * otherwise light mode shows white icons on a pale bar.
     */
    public static void applyBarAppearance(android.app.Activity a) {
        if (a == null) return;
        a.getWindow().setStatusBarColor(BG);
        a.getWindow().setNavigationBarColor(BG);
        int flags = a.getWindow().getDecorView().getSystemUiVisibility();
        int lightBars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if (dark) flags &= ~lightBars;
        else flags |= lightBars;
        a.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    /**
     * ZYRO / Developer word gradient stops. Dark mode keeps the bright
     * sky-violet-pink; light mode uses darker stops of the same
     * blue-violet-pink identity so the word stays readable on pale glass.
     */
    public static int[] titleGradientColors() {
        if (dark) {
            return new int[]{Color.parseColor("#38BDF8"),
                    Color.parseColor("#A855F7"), Color.parseColor("#FF2D55")};
        }
        return new int[]{Color.parseColor("#0369A1"),
                Color.parseColor("#6D28D9"), Color.parseColor("#BE123C")};
    }

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable rounded(int fill, int stroke, float radiusDp, Context c) {
        return rounded(fill, stroke, radiusDp, 1f, c);
    }

    public static GradientDrawable rounded(int fill, int stroke, float radiusDp,
                                           float strokeDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, (int) radiusDp));
        if (stroke != 0) d.setStroke(Math.max(1, Math.round(strokeDp
                * c.getResources().getDisplayMetrics().density)), stroke);
        return d;
    }

    /**
     * Secondary button surface: tinted fill + clearly visible border in
     * BOTH modes, so it always reads as a button (never white on white).
     */
    public static GradientDrawable secondaryBackground(Context c, float radiusDp) {
        return rounded(BTN_FILL, BTN_BORDER, radiusDp, 1.5f, c);
    }

    /** Text field / search surface: visible fill edge in both modes. */
    public static GradientDrawable fieldBackground(Context c, float radiusDp) {
        return rounded(FIELD_FILL, FIELD_BORDER, radiusDp, 1.5f, c);
    }

    /** Glass panel: translucent fill + bright rim (Liquid Glass approximation). */
    public static GradientDrawable glass(Context c, float radiusDp) {
        return rounded(GLASS, RIM, radiusDp, c);
    }

    public static GradientDrawable glassStrong(Context c, float radiusDp) {
        return rounded(GLASS_STRONG, RIM, radiusDp, c);
    }

    /** Meta-style flowing gradient (blue -> violet -> pink). Ends are
     *  deepened so small white hero/premium text keeps real contrast. */
    public static GradientDrawable accentGradient(Context c, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#0066D6"), Color.parseColor("#6D28D9"),
                          Color.parseColor("#D61C4E")});
        d.setCornerRadius(dp(c, (int) radiusDp));
        return d;
    }

    public static GradientDrawable solid(int color, float radiusDp, Context c) {
        return rounded(color, 0, radiusDp, c);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** Pressed/focused feedback without redesign: same shape, a clearly
     *  stronger fill while pressed or keyboard-focused. */
    public static StateListDrawable pressable(Drawable normal, Drawable pressed) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{android.R.attr.state_focused}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    public static Drawable primaryBackground(Context c) {
        return pressable(solid(PRIMARY_FILL, 26, c),
                solid(dark ? Color.parseColor("#D8DEEE")
                           : Color.parseColor("#2A3468"), 26, c));
    }

    public static Drawable secondaryBackgroundState(Context c) {
        return pressable(secondaryBackground(c, 26),
                rounded(GLASS_STRONG, BTN_BORDER, 26, 1.5f, c));
    }

    /** Premium monochrome primary: white on dark, deep ink navy on light. */
    public static Button primary(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(PRIMARY_TEXT);
        b.setBackground(primaryBackground(c));
        b.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        b.setMinHeight(dp(c, 54));
        b.setElevation(dp(c, 4));
        return b;
    }

    public static Button secondary(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(BTN_TEXT);
        b.setBackground(secondaryBackgroundState(c));
        b.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        b.setMinHeight(dp(c, 48));
        return b;
    }

    public static Button chip(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setPadding(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6));
        b.setMinHeight(dp(c, 42));
        setChipSelected(c, b, false);
        return b;
    }

    public static void setChipSelected(Context c, Button b, boolean selected) {
        if (selected) {
            b.setBackground(pressable(solid(PRIMARY_FILL, 21, c),
                    solid(dark ? Color.parseColor("#D8DEEE")
                               : Color.parseColor("#2A3468"), 21, c)));
            b.setTextColor(PRIMARY_TEXT);
            b.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            b.setBackground(pressable(secondaryBackground(c, 21),
                    rounded(GLASS_STRONG, BTN_BORDER, 21, 1.5f, c)));
            b.setTextColor(BTN_TEXT);
            b.setTypeface(Typeface.DEFAULT_BOLD);
        }
    }

    /**
     * Disabled primary stays clearly visible as a button (solid muted
     * fill, readable text) while plainly reading as disabled. Replaces
     * the old whole-view alpha fade, which washed text out in light mode.
     */
    public static void setPrimaryEnabled(Context c, Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setAlpha(1f);
        if (enabled) {
            b.setBackground(primaryBackground(c));
            b.setTextColor(PRIMARY_TEXT);
        } else {
            b.setBackground(rounded(DISABLED_FILL, BTN_BORDER, 26, 1.5f, c));
            b.setTextColor(DISABLED_TEXT);
        }
    }

    public static void setSecondaryEnabled(Context c, Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setAlpha(1f);
        if (enabled) {
            b.setBackground(secondaryBackgroundState(c));
            b.setTextColor(BTN_TEXT);
        } else {
            b.setBackground(rounded(DISABLED_FILL, BTN_BORDER, 26, 1.5f, c));
            b.setTextColor(DISABLED_TEXT);
        }
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(glass(c, 26));
        l.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16));
        l.setElevation(dp(c, 3));
        return l;
    }

    /**
     * Small coloured tile with a premium vector icon (Icons set, v2.0.16).
     * Same 44dp tile and colours as before; glyph is now a drawn line icon
     * with contrast picked from the tile colour luminance.
     */
    public static android.widget.FrameLayout iconChip(Context c, int icon, int color) {
        double lum = (0.299 * Color.red(color) + 0.587 * Color.green(color)
                + 0.114 * Color.blue(color)) / 255.0;
        int fg = lum > 0.42 ? Color.parseColor("#14141A") : Color.WHITE;
        android.widget.FrameLayout tile = new android.widget.FrameLayout(c);
        tile.setBackground(solid(color, 14, c));
        int s = dp(c, 44);
        tile.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        View glyph = Icons.view(c, icon, fg, 27);
        android.widget.FrameLayout.LayoutParams gp =
                new android.widget.FrameLayout.LayoutParams(dp(c, 27), dp(c, 27));
        gp.gravity = Gravity.CENTER;
        tile.addView(glyph, gp);
        return tile;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams weight1() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    public static LinearLayout.LayoutParams withTop(LinearLayout.LayoutParams p, Context c, int topDp) {
        p.topMargin = dp(c, topDp);
        return p;
    }
}
