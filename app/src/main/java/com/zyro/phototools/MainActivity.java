package com.zyro.phototools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_REDUCER = 1, REQ_PASSPORT = 2, REQ_RESIZE = 3,
            REQ_IMG_PDF = 4, REQ_PDF_IMG = 5, REQ_FORM_BASE = 10;

    private String screen = "home";
    private boolean busy = false;
    private ScrollView pageScroll;
    private int pendingScrollY = -1;

    // Photo Size Reducer state
    private ImageUtil.Picked red;
    private int redTargetKb = 50;
    private int redDim = 0;
    private String redResult;
    private ImageUtil.Saved redSaved;

    // Passport state
    private ImageUtil.Picked pass;
    private CropView cropView;
    private String passResult;
    private ImageUtil.Saved passSaved, sheetSaved;
    private float passZoom = 1f;

    // Resize state
    private ImageUtil.Picked res;
    private int resFormat = 0; // 0 JPG 1 PNG 2 WebP
    private int resQuality = 90;
    private boolean resKeepAspect = true;
    private String resResult;
    private ImageUtil.Saved resSaved;
    private String resSavedMime = "image/jpeg";

    // Image to PDF state
    private final List<Uri> pdfUris = new ArrayList<>();
    private int pdfPageMode = 0; // 0 A4 1 Letter 2 Fit
    private boolean pdfMargin = true;
    private String pdfResult;
    private ImageUtil.Saved pdfSaved;

    // PDF to Images state
    private Uri pdfInUri;
    private String pdfInName;
    private int pdfInPages = -1;
    private int pdfDpi = 150;
    private String pdfImgResult;
    private final List<ImageUtil.Saved> pdfImgSaved = new ArrayList<>();

    // Form Pass state
    private int fpPreset = 0; // index into PRESETS, or PRESETS.length = Custom
    private final java.util.Map<String, ImageUtil.Picked> fpPicked = new java.util.HashMap<>();
    private String fpResult;
    private final List<ImageUtil.Saved> fpSaved = new ArrayList<>();
    private int fpCustomMin = 20, fpCustomMax = 50, fpCustomW = 413, fpCustomH = 531;
    private LinearLayout fpBody; // content under the preset chips, refilled in place

    // Settings / updater state
    private TextView updateStatusView;
    private ProgressBar updateProgressBar;
    private Button updateActionBtn;
    private java.io.File readyUpdateFile;
    private String readyUpdateName = "";
    private boolean foreground = false;
    private boolean pendingInstallAfterPermission = false;
    private String installDialogShownFor = "";
    private boolean updateFailed = false;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.init(this);
        Ui.applyBarAppearance(this);
        showHome();
        // Background updates: periodic job + throttled app-start check.
        // A downloaded update is never downloaded again (see Updater).
        Updater.scheduleBackgroundCheck(this);
        Updater.maybeAutoCheck(this, updateCallback());
        handleUpdateIntent(getIntent());
    }

    /**
     * System dark/light, font scale, locale and friends arrive here
     * (manifest configChanges) instead of recreating the activity, so the
     * session, picked photos and typed values are never wiped. Only a
     * real dark/light flip re-themes, in place, keeping screen + scroll.
     */
    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean wasDark = Ui.dark;
        Ui.init(this);
        Ui.applyBarAppearance(this);
        if (Ui.dark != wasDark) {
            pendingScrollY = pageScroll == null ? -1 : pageScroll.getScrollY();
            showCurrentScreen();
        }
        // fontScale/locale only: sp text rescales itself, nothing rebuilt.
    }

    private void showCurrentScreen() {
        switch (screen) {
            case "reducer": showReducer(); break;
            case "passport": showPassport(); break;
            case "resize": showResize(); break;
            case "imgpdf": showImageToPdf(); break;
            case "pdfimg": showPdfToImages(); break;
            case "formpass": showFormPass(); break;
            case "history": showHistory(); break;
            case "premium": showPremium(); break;
            case "settings": showSettings(); break;
            case "privacy": showPrivacy(); break;
            case "about": showAbout(); break;
            default: showHome(); break;
        }
    }

    /** Monochrome dialog in the current mode (never blue buttons). */
    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this,
                Ui.dark ? R.style.AppDialogDark : R.style.AppDialogLight);
    }

    /** Show only while the activity is alive (worker/update callbacks). */
    private void showSafe(AlertDialog.Builder b) {
        if (!isFinishing() && !isDestroyed()) b.show();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleUpdateIntent(intent);
    }

    /** Notification taps: Install goes straight to the installer,
     *  Retry starts a fresh check, plain tap opens Settings. */
    private void handleUpdateIntent(Intent intent) {
        if (intent == null) return;
        boolean install = intent.getBooleanExtra("install_update", false);
        boolean retry = intent.getBooleanExtra("retry_update", false);
        boolean settings = intent.getBooleanExtra("open_settings", false);
        if (!install && !retry && !settings) return;
        intent.removeExtra("install_update");
        intent.removeExtra("retry_update");
        intent.removeExtra("open_settings");
        showSettings();
        if (install) {
            if (readyUpdateFile != null && readyUpdateFile.isFile()) {
                startInstall();
            } else {
                Updater.checkAndPrepare(this, true, updateCallback());
            }
        } else if (retry) {
            onUpdateButton();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        foreground = true;
        // Back from the install-permission screen: resume automatically.
        if (pendingInstallAfterPermission && Updater.canInstall(this)
                && readyUpdateFile != null && readyUpdateFile.isFile()) {
            pendingInstallAfterPermission = false;
            startInstall();
        }
        refreshUpdateUiFromState();
    }

    @Override protected void onPause() {
        foreground = false;
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (screen.equals("about") || screen.equals("privacy")) showSettings();
        else if (!screen.equals("home")) showHome();
        else super.onBackPressed();
    }

    // ---------- layout scaffolding ----------

    private LinearLayout page(String title, String subtitle, boolean back) {
        FrameLayout root = new FrameLayout(this);
        root.addView(new GlassBackground(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout shell = Ui.column(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        pageScroll = scroll;
        if (pendingScrollY >= 0) {
            final int y = pendingScrollY;
            pendingScrollY = -1;
            scroll.post(() -> scroll.scrollTo(0, y));
        }
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 28));
        scroll.addView(col);
        shell.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(bottomNav());
        root.addView(shell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        if (back) {
            Button b = Ui.secondary(this, "\u2039  Tools");
            b.setOnClickListener(v -> showHome());
            col.addView(b, Ui.wrapWrap());
            col.addView(Ui.spacer(this, 14));
        }
        if (title != null) {
            col.addView(Ui.text(this, title, 30, Ui.TEXT, true));
            if (subtitle != null) {
                col.addView(Ui.text(this, subtitle, 15, Ui.MUTED, false),
                        Ui.withTop(Ui.matchWrap(), this, 4));
            }
            col.addView(Ui.spacer(this, 18));
        }
        return col;
    }

    private View bottomNav() {
        LinearLayout wrap = Ui.column(this);
        wrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 10));
        LinearLayout nav = Ui.row(this);
        nav.setBackground(Ui.glassStrong(this, 24));
        nav.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        nav.setElevation(Ui.dp(this, 6));
        String[][] items = {{"home", "Tools"},
                            {"history", "History"},
                            {"premium", "Premium"},
                            {"settings", "Settings"}};
        int[] tabIcons = {Icons.GRID, Icons.HISTORY, Icons.STAR, Icons.GEAR};
        for (int i = 0; i < items.length; i++) {
            String[] it = items[i];
            boolean active = screen.equals(it[0])
                    || (it[0].equals("home") && !screen.equals("history")
                        && !screen.equals("premium")
                        && !screen.equals("settings")
                        && !screen.equals("privacy")
                        && !screen.equals("about"))
                    || (it[0].equals("settings")
                        && (screen.equals("privacy")
                            || screen.equals("about")));
            LinearLayout b = Ui.column(this);
            b.setGravity(Gravity.CENTER_HORIZONTAL);
            b.setClickable(true);
            b.setFocusable(true);
            b.setContentDescription(it[1] + " tab");
            int fg = active ? Ui.BTN_TEXT : Ui.MUTED;
            View tabIcon = Icons.view(this, tabIcons[i], fg, 20);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 20), Ui.dp(this, 20));
            iconLp.gravity = Gravity.CENTER_HORIZONTAL;
            b.addView(tabIcon, iconLp);
            TextView tabLabel = Ui.text(this, it[1], 11.5f, fg, active);
            tabLabel.setGravity(Gravity.CENTER);
            b.addView(tabLabel, Ui.withTop(Ui.matchWrap(), this, 2));
            if (active) b.setBackground(Ui.secondaryBackground(this, 18));
            b.setMinimumHeight(Ui.dp(this, 44));
            b.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            final String target = it[0];
            b.setOnClickListener(v -> {
                if (target.equals("home")) showHome();
                else if (target.equals("history")) showHistory();
                else if (target.equals("settings")) showSettings();
                else showPremium();
            });
            LinearLayout.LayoutParams p = Ui.weight1();
            p.leftMargin = Ui.dp(this, 3);
            p.rightMargin = Ui.dp(this, 3);
            nav.addView(b, p);
        }
        wrap.addView(nav, Ui.matchWrap());
        return wrap;
    }

    private TextView label(String s) {
        TextView t = Ui.text(this, s, 13, Ui.MUTED, true);
        t.setAllCaps(true);
        return t;
    }

    private interface IndexClick { void onClick(int index); }

    /**
     * Chip strip with IN-PLACE selection: tapping a chip only restyles the
     * chips in this same row and runs the callback, which updates content
     * below the row. The screen and this HorizontalScrollView are never
     * rebuilt, so the strip cannot jump back to the start or flicker.
     */
    private View chipRow(String[] labels, int selected, IndexClick click) {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        List<Button> chips = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            Button b = Ui.chip(this, labels[i]);
            Ui.setChipSelected(this, b, i == selected);
            chips.add(b);
            final int idx = i;
            b.setOnClickListener(v -> {
                if (busy) { toast("Please wait, work is in progress"); return; }
                for (int j = 0; j < chips.size(); j++) {
                    Ui.setChipSelected(this, chips.get(j), j == idx);
                }
                click.onClick(idx);
            });
            LinearLayout.LayoutParams p = Ui.wrapWrap();
            p.rightMargin = Ui.dp(this, 8);
            row.addView(b, p);
        }
        hsv.addView(row);
        return hsv;
    }

    /** Restyle a chip row in place (e.g. deselect all for a custom value). */
    private void setChipSelection(View chipRowView, int selected) {
        LinearLayout row = (LinearLayout) ((HorizontalScrollView) chipRowView).getChildAt(0);
        for (int i = 0; i < row.getChildCount(); i++) {
            Ui.setChipSelected(this, (Button) row.getChildAt(i), i == selected);
        }
    }

    private ImageView preview(Bitmap bmp, int heightDp) {
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackground(Ui.fieldBackground(this, 24));
        iv.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        iv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, heightDp)));
        return iv;
    }

    private EditText numberInput(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.MUTED);
        e.setTextSize(16);
        e.setBackground(Ui.fieldBackground(this, 16));
        e.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        e.setMinHeight(Ui.dp(this, 50));
        e.setSelectAllOnFocus(true);
        return e;
    }

    private CheckBox check(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(Ui.TEXT);
        cb.setTextSize(15);
        cb.setChecked(checked);
        cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
        return cb;
    }

    private void toast(String s) {
        if (isFinishing() || isDestroyed()) return;
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void share(Uri uri, String mime) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(mime);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) { toast("No app found to share with"); }
    }

    private void openFile(Uri uri, String mime) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Exception e) { toast("No app found to open this file"); }
    }

    private View savedActions(ImageUtil.Saved s, String mime) {
        LinearLayout row = Ui.row(this);
        Button open = Ui.secondary(this, "Open");
        open.setOnClickListener(v -> openFile(s.uri, mime));
        Button share = Ui.secondary(this, "Share");
        share.setOnClickListener(v -> share(s.uri, mime));
        LinearLayout.LayoutParams p1 = Ui.weight1();
        p1.rightMargin = Ui.dp(this, 8);
        row.addView(open, p1);
        row.addView(share, Ui.weight1());
        return row;
    }

    private void addResult(LinearLayout col, String result, ImageUtil.Saved saved, String mime) {
        if (result == null) return;
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, result, 15, Ui.TEXT, false));
        col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
        if (saved != null) {
            col.addView(savedActions(saved, mime), Ui.withTop(Ui.matchWrap(), this, 10));
            View ad = AdsManager.bannerView(this, AdsManager.Placement.AFTER_RESULT);
            if (ad != null) col.addView(ad, Ui.withTop(Ui.matchWrap(), this, 12));
        }
    }

    // ---------- picking ----------

    private void pickImage(int req, boolean multiple) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        if (multiple) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(Intent.createChooser(i, "Pick image"), req);
        } catch (Exception e) { toast("No gallery app found"); }
    }

    private void pickPdf() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("application/pdf");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PDF_IMG);
        } catch (Exception e) { toast("No file picker found"); }
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null) return;
        if (req == REQ_IMG_PDF) {
            List<Uri> uris = new ArrayList<>();
            ClipData cd = data.getClipData();
            if (cd != null) {
                for (int i = 0; i < cd.getItemCount(); i++) uris.add(cd.getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) {
                pdfUris.addAll(uris);
                pdfResult = null; pdfSaved = null;
            }
            if (screen.equals("imgpdf")) showImageToPdf();
            else toast("Photos added to Image to PDF");
            return;
        }
        Uri uri = data.getData();
        if (uri == null) return;
        if (req == REQ_PDF_IMG) {
            pdfInUri = uri;
            pdfInName = ImageUtil.displayName(this, uri);
            pdfInPages = -1;
            pdfImgResult = null;
            pdfImgSaved.clear();
            countPdfPages();
            if (screen.equals("pdfimg")) showPdfToImages();
            else toast("PDF loaded in PDF to Images");
            return;
        }
        loadPicked(req, uri);
    }

    private void loadPicked(int req, Uri uri) {
        toast("Loading photo...");
        new Thread(() -> {
            try {
                ImageUtil.Picked p = ImageUtil.load(this, uri, 4000);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    // Rebuild only if the user is still on that screen;
                    // otherwise keep their place and just tell them.
                    if (req == REQ_REDUCER) {
                        red = p; redResult = null; redSaved = null;
                        if (screen.equals("reducer")) showReducer();
                        else toast("Photo loaded in Photo Size");
                    } else if (req == REQ_PASSPORT) {
                        pass = p; passResult = null; passSaved = null; sheetSaved = null;
                        passZoom = 1f;
                        if (screen.equals("passport")) showPassport();
                        else toast("Photo loaded in Passport Photo");
                    } else if (req == REQ_RESIZE) {
                        res = p; resResult = null; resSaved = null;
                        if (screen.equals("resize")) showResize();
                        else toast("Photo loaded in Resize & Convert");
                    } else if (req >= REQ_FORM_BASE) {
                        FormPass.Preset preset = currentPreset();
                        int slot = req - REQ_FORM_BASE;
                        if (slot >= 0 && slot < preset.items.length) {
                            fpPicked.put(preset.id + ":" + preset.items[slot].key, p);
                        }
                        fpResult = null; fpSaved.clear();
                        if (screen.equals("formpass")) refreshFormPassBody();
                        else toast("Photo loaded in Form Pass");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast("Could not open this image. Try another photo."));
            }
        }).start();
    }

    /** One locked single line: never wraps; font shrinks just enough to fit. */
    private TextView heroLine(String s) {
        TextView t = Ui.text(this, s, 14, Color.WHITE, false);
        t.setSingleLine(true);
        t.setEllipsize(null);
        float availDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density - 84; // page + card padding
        android.graphics.Paint paint = new android.graphics.Paint(t.getPaint());
        float sp = 14f;
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        while (sp > 10f && paint.measureText(s)
                > availDp * getResources().getDisplayMetrics().density) {
            sp -= 0.5f;
            paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        }
        t.setTextSize(sp);
        return t;
    }

    private Typeface orbitronCache;

    /** Orbitron Bold (OFL, assets/fonts/Orbitron-Bold.ttf), safe fallback. */
    private Typeface orbitron() {
        if (orbitronCache == null) {
            try {
                orbitronCache = Typeface.createFromAsset(getAssets(),
                        "fonts/Orbitron-Bold.ttf");
            } catch (Exception e) {
                orbitronCache = Typeface.DEFAULT_BOLD;
            }
        }
        return orbitronCache;
    }

    /** Futuristic Orbitron title, exact center, single line, auto-shrinks.
     *  gradient=true paints the app blue -> violet -> pink gradient. */
    private TextView styledTitle(String s, float maxSp, float letterSpacing,
                                 boolean gradient) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Ui.TEXT);
        t.setTypeface(orbitron());
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(letterSpacing);
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setIncludeFontPadding(false);
        float availDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density - 40;
        Paint paint = new Paint(t.getPaint());
        float sp = maxSp;
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        while (sp > 16f && paint.measureText(s)
                + letterSpacing * paint.getTextSize() * s.length()
                > availDp * getResources().getDisplayMetrics().density) {
            sp -= 1f;
            paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        }
        t.setTextSize(sp);
        if (gradient) {
            // Pin the view to the exact measured word width (letter
            // spacing included) so the gradient always spans blue at the
            // first letter to pink at the last, in light and dark mode.
            Paint mp = new Paint(t.getPaint());
            mp.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
            float textW = mp.measureText(s)
                    + letterSpacing * mp.getTextSize() * Math.max(0, s.length() - 1);
            t.setWidth((int) Math.ceil(textW) + Ui.dp(this, 2));
            t.addOnLayoutChangeListener((v, l, top, r, b, ol, ot, orr, ob) -> {
                t.getPaint().setShader(new LinearGradient(0, 0,
                        Math.max(1, t.getWidth()), 0,
                        Ui.titleGradientColors(),
                        null, Shader.TileMode.CLAMP));
                t.invalidate();
            });
        }
        return t;
    }

    // ---------- Home ----------

    private void showHome() {
        screen = "home";
        LinearLayout col = page(null, null, false);

        // Header (Style 1 Futuristic, owner-confirmed): "ZYRO" exact
        // center in Orbitron with the app blue -> violet -> pink gradient,
        // "Photo & PDF" exact center below it on the same axis, search
        // exact below. No logo, no Premium pill here (Premium tab stays).
        LinearLayout head = Ui.column(this);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams zyroLp = Ui.wrapWrap();
        zyroLp.gravity = Gravity.CENTER_HORIZONTAL;
        zyroLp.topMargin = Ui.dp(this, 14);
        head.addView(styledTitle("ZYRO", 34f, 0.12f, true), zyroLp);
        LinearLayout.LayoutParams subLp = Ui.wrapWrap();
        subLp.gravity = Gravity.CENTER_HORIZONTAL;
        subLp.topMargin = Ui.dp(this, 8);
        head.addView(styledTitle("Photo & PDF", 29f, 0.02f, false), subLp);
        col.addView(head, Ui.matchWrap());

        // Search exact below the name: glass pill, filters tools in place.
        EditText search = new EditText(this);
        search.setHint("Search tools");
        search.setSingleLine(true);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setTextSize(16);
        search.setBackground(Ui.fieldBackground(this, 28));
        search.setPadding(Ui.dp(this, 50), Ui.dp(this, 14),
                Ui.dp(this, 22), Ui.dp(this, 14));
        search.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        FrameLayout searchBox = new FrameLayout(this);
        searchBox.addView(search, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        View searchIcon = Icons.view(this, Icons.SEARCH, Ui.MUTED, 21);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 21), Ui.dp(this, 21));
        iconLp.gravity = Gravity.CENTER_VERTICAL;
        iconLp.leftMargin = Ui.dp(this, 18);
        searchBox.addView(searchIcon, iconLp);
        col.addView(searchBox, Ui.withTop(Ui.matchWrap(), this, 16));

        // Form Pass hero (headline feature)
        LinearLayout hero = Ui.card(this);
        hero.setBackground(Ui.accentGradient(this, 28));
        hero.addView(Ui.text(this, "Form Pass", 24, Color.WHITE, true));
        hero.addView(heroLine("Exact size, checked before you upload."),
                Ui.withTop(Ui.matchWrap(), this, 6));
        hero.addView(heroLine("Other apps shrink photos. Zyro passes forms."),
                Ui.withTop(Ui.matchWrap(), this, 2));
        Button go = Ui.secondary(this, "Open Form Pass");
        go.setTextColor(Ui.INK);
        go.setBackground(Ui.solid(Color.WHITE, 24, this));
        go.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        go.setOnClickListener(v -> showFormPass());
        hero.addView(go, Ui.withTop(Ui.matchWrap(), this, 14));
        col.addView(hero, Ui.withTop(Ui.matchWrap(), this, 20));

        // Microsoft grid: 2x2 tiles + wide Resize tile (all 5 tools)
        LinearLayout gridBox = Ui.column(this);
        col.addView(gridBox, Ui.withTop(Ui.matchWrap(), this, 16));
        renderToolGrid(gridBox, "");
        // Typing filters in place only: page, focus and scroll stay put.
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a,
                    int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a,
                    int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.US);
                hero.setVisibility(q.isEmpty() ? View.VISIBLE : View.GONE);
                renderToolGrid(gridBox, q);
            }
        });

        TextView note = Ui.text(this,
                "Tools offline · No account · No tracking\n"
                        + "Your files are never uploaded.",
                13, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(0, 1.3f);
        col.addView(note, Ui.withTop(Ui.matchWrap(), this, 18));

        View ad = AdsManager.bannerView(this, AdsManager.Placement.HOME_BOTTOM);
        if (ad != null) col.addView(ad, Ui.withTop(Ui.matchWrap(), this, 12));
    }

    // id, (unused), title, subtitle, hidden search keywords
    private static final String[][] TOOLS = {
        {"formpass", "", "Form Pass", "FPSC · PPSC · IBPS · UPSC ready",
         "compress signature sign cnic passport fpsc ppsc nts ibps ssc "
                 + "upsc dgip form photo kb size checker pack job exam"},
        {"reducer", "", "Photo Size", "Exact KB for any form",
         "compress compression shrink reduce smaller kb size form photo"},
        {"passport", "", "Passport Photo", "Print-ready sheet",
         "passport photo id visa print sheet 35x45 crop"},
        {"imgpdf", "", "Image to PDF", "A4 · Letter · Fit",
         "jpg jpeg png image photo to pdf convert document merge"},
        {"pdfimg", "", "PDF to Images", "Every page",
         "pdf to jpg jpeg image photo pages convert extract"},
        {"resize", "", "Resize & Convert", "JPG, PNG, WebP",
         "resize convert jpg png webp dimensions width height scale format"},
    };

    private int toolIcon(String id) {
        switch (id) {
            case "formpass": return Icons.FORM_PASS;
            case "reducer": return Icons.PHOTO_SIZE;
            case "passport": return Icons.PASSPORT;
            case "imgpdf": return Icons.IMAGE_PDF;
            case "pdfimg": return Icons.PDF_IMAGES;
            default: return Icons.RESIZE;
        }
    }

    private void renderToolGrid(LinearLayout box, String query) {
        box.removeAllViews();
        List<String[]> shown = new ArrayList<>();
        for (String[] t : TOOLS) {
            String hay = (t[2] + " " + t[3] + " " + t[4])
                    .toLowerCase(Locale.US);
            boolean match = true;
            for (String word : query.split("\\s+")) {
                if (!word.isEmpty() && !hay.contains(word)) match = false;
            }
            if (query.isEmpty() || match) shown.add(t);
        }
        if (shown.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "No tool matches \"" + query + "\".",
                    15, Ui.MUTED, false));
            box.addView(card, Ui.matchWrap());
            return;
        }
        boolean fullGrid = query.isEmpty();
        if (fullGrid) shown.remove(0); // Form Pass already has the hero card
        int tiles = fullGrid ? 4 : shown.size();
        for (int i = 0; i < tiles; i += 2) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.TOP);
            for (int j = i; j < Math.min(i + 2, tiles); j++) {
                LinearLayout card = toolCard(shown.get(j));
                LinearLayout.LayoutParams p = Ui.weight1();
                if (j == i) p.rightMargin = Ui.dp(this, 12);
                row.addView(card, p);
            }
            box.addView(row, Ui.withTop(Ui.matchWrap(), this, i == 0 ? 0 : 12));
        }
        if (fullGrid) {
            // Wide fifth tile: Resize & Convert
            String[] t = TOOLS[5];
            LinearLayout wide = Ui.card(this);
            LinearLayout rowIn = Ui.row(this);
            rowIn.addView(Ui.iconChip(this, toolIcon(t[0]), toolColor(t[0])));
            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, t[2], 17, Ui.TEXT, true));
            texts.addView(Ui.text(this, t[3], 13, Ui.MUTED, false),
                    Ui.withTop(Ui.matchWrap(), this, 2));
            LinearLayout.LayoutParams tp = Ui.weight1();
            tp.leftMargin = Ui.dp(this, 14);
            rowIn.addView(texts, tp);
            rowIn.addView(Ui.text(this, "›", 26, Ui.MUTED, false));
            wide.addView(rowIn, Ui.matchWrap());
            wide.setFocusable(true);
            wide.setContentDescription(t[2] + ". " + t[3]);
            wide.setBackground(Ui.pressable(Ui.glass(this, 26),
                    Ui.glassStrong(this, 26)));
            wide.setOnClickListener(v -> openTool(t[0]));
            box.addView(wide, Ui.withTop(Ui.matchWrap(), this, 12));
        }
    }

    private int toolColor(String id) {
        switch (id) {
            case "formpass": return Ui.PINK;
            case "reducer": return Ui.ACCENT;
            case "passport": return Ui.VIOLET;
            case "imgpdf": return Ui.PINK;
            case "pdfimg": return Ui.ORANGE;
            default: return Ui.CYAN;
        }
    }

    private void openTool(String id) {
        switch (id) {
            case "formpass": showFormPass(); break;
            case "reducer": showReducer(); break;
            case "passport": showPassport(); break;
            case "resize": showResize(); break;
            case "imgpdf": showImageToPdf(); break;
            default: showPdfToImages(); break;
        }
    }

    private LinearLayout toolCard(String[] t) {
        LinearLayout card = Ui.card(this);
        card.setMinimumHeight(Ui.dp(this, 138));
        card.addView(Ui.iconChip(this, toolIcon(t[0]), toolColor(t[0])));
        card.addView(Ui.text(this, t[2], 16, Ui.TEXT, true),
                Ui.withTop(Ui.matchWrap(), this, 12));
        card.addView(Ui.text(this, t[3], 13, Ui.MUTED, false),
                Ui.withTop(Ui.matchWrap(), this, 3));
        card.setFocusable(true);
        card.setContentDescription(t[2] + ". " + t[3]);
        card.setBackground(Ui.pressable(Ui.glass(this, 26),
                Ui.glassStrong(this, 26)));
        card.setOnClickListener(v -> openTool(t[0]));
        return card;
    }

    // ---------- 1. Photo Size Reducer ----------

    private void showReducer() {
        screen = "reducer";
        LinearLayout col = page("Photo Size Reducer",
                "Make a photo small enough for online forms, jobs and admissions.", true);

        Button pick = Ui.primary(this, red == null ? "Pick Photo" : "Pick Another Photo");
        Ui.setPrimaryEnabled(this, pick, !busy);
        pick.setOnClickListener(v -> pickImage(REQ_REDUCER, false));
        col.addView(pick, Ui.matchWrap());

        if (red != null) {
            col.addView(preview(red.bitmap, 210), Ui.withTop(Ui.matchWrap(), this, 14));
            String info = red.name + "\nOriginal: " + Logic.formatSize(red.origBytes)
                    + "  •  " + red.origW + " x " + red.origH + " px";
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, info, 14, Ui.TEXT, false));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 12));
        }

        // Created up front so chip taps can update them in place (no rebuild).
        final Button run = Ui.primary(this, "Reduce to " + redTargetKb + " KB and Save");
        Ui.setPrimaryEnabled(this, run, red != null && !busy);
        run.setOnClickListener(v -> runReducer(run));

        col.addView(label("Target size"), Ui.withTop(Ui.matchWrap(), this, 18));
        int[] presets = {20, 50, 100, 200};
        int sel = -1;
        for (int i = 0; i < presets.length; i++) if (presets[i] == redTargetKb) sel = i;
        final EditText custom = numberInput("Custom KB (e.g. 35)",
                sel == -1 ? String.valueOf(redTargetKb) : "");
        final View[] targetChips = new View[1];
        targetChips[0] = chipRow(new String[]{"20 KB", "50 KB", "100 KB", "200 KB"}, sel, idx -> {
            redTargetKb = presets[idx];
            custom.setText("");
            run.setText("Reduce to " + redTargetKb + " KB and Save");
        });
        col.addView(targetChips[0], Ui.withTop(Ui.matchWrap(), this, 8));

        LinearLayout customRow = Ui.row(this);
        Button useCustom = Ui.secondary(this, "Use");
        useCustom.setOnClickListener(v -> {
            try {
                int kb = Integer.parseInt(custom.getText().toString().trim());
                if (!Logic.validTargetKb(kb)) {
                    toast("Enter a size between 5 KB and 5000 KB");
                    return;
                }
                redTargetKb = kb;
                setChipSelection(targetChips[0], -1);
                run.setText("Reduce to " + redTargetKb + " KB and Save");
            } catch (Exception e) { toast("Enter a number, for example 35"); }
        });
        LinearLayout.LayoutParams cp = Ui.weight1();
        cp.rightMargin = Ui.dp(this, 8);
        customRow.addView(custom, cp);
        customRow.addView(useCustom, Ui.wrapWrap());
        col.addView(customRow, Ui.withTop(Ui.matchWrap(), this, 10));

        col.addView(label("Photo dimensions"), Ui.withTop(Ui.matchWrap(), this, 18));
        col.addView(chipRow(
                new String[]{"Keep original", "413 x 531", "600 x 600", "800 x 800"},
                redDim, idx -> redDim = idx),
                Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(Ui.text(this,
                "413 x 531 is the common passport/form photo size. "
                        + "Fixed sizes centre-crop the photo.",
                13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 6));

        col.addView(run, Ui.withTop(Ui.matchWrap(), this, 20));

        addResult(col, redResult, redSaved, "image/jpeg");
    }

    private void runReducer(Button run) {
        if (red == null || busy) return;
        busy = true;
        Ui.setPrimaryEnabled(this, run, false);
        run.setText("Working...");
        final int targetKb = redTargetKb;
        final int dim = redDim;
        final ImageUtil.Picked src = red; // result always matches this photo
        new Thread(() -> {
            try {
                Bitmap base = src.bitmap;
                boolean cropped = false;
                if (dim == 1) { base = ImageUtil.cropToExact(src.bitmap, 413, 531); cropped = true; }
                else if (dim == 2) { base = ImageUtil.cropToExact(src.bitmap, 600, 600); cropped = true; }
                else if (dim == 3) { base = ImageUtil.cropToExact(src.bitmap, 800, 800); cropped = true; }

                long target = Logic.kbToBytes(targetKb);
                byte[] best = null;
                int bestW = base.getWidth(), bestH = base.getHeight();
                boolean reached = false;
                outer:
                for (double scale : Logic.scaleSteps()) {
                    int w = Math.max(1, (int) Math.round(base.getWidth() * scale));
                    int h = Math.max(1, (int) Math.round(base.getHeight() * scale));
                    Bitmap scaled = (scale == 1.0) ? base
                            : Bitmap.createScaledBitmap(base, w, h, true);
                    for (int q : Logic.qualitySteps()) {
                        byte[] bytes = ImageUtil.compress(scaled,
                                Bitmap.CompressFormat.JPEG, q);
                        if (best == null || bytes.length < best.length) {
                            best = bytes; bestW = w; bestH = h;
                        }
                        if (Logic.fitsTarget(bytes.length, target)) {
                            best = bytes; bestW = w; bestH = h;
                            reached = true;
                            if (scaled != base) scaled.recycle();
                            break outer;
                        }
                    }
                    if (scaled != base) scaled.recycle();
                }
                if (cropped) base.recycle();
                if (best == null) throw new IOException("Compression failed");

                ImageUtil.Saved saved = ImageUtil.saveImage(this, best,
                        "Zyro_" + targetKb + "KB", "jpg", "image/jpeg");
                HistoryStore.add(this, saved.uri, saved.name, "Photo Size Reducer",
                        saved.size, saved.path);
                final boolean ok = reached;
                final int fw = bestW, fh = bestH;
                runOnUiThread(() -> {
                    busy = false;
                    redSaved = saved;
                    redResult = (ok
                            ? "Done. Saved under " + targetKb + " KB."
                            : "Could not reach " + targetKb + " KB with this photo. "
                              + "Saved the smallest result possible.")
                            + "\nBefore: " + Logic.formatSize(src.origBytes)
                            + " (" + src.origW + " x " + src.origH + ")"
                            + "\nAfter: " + Logic.formatSize(saved.size)
                            + " (" + fw + " x " + fh + ")"
                            + "\nSaved to " + saved.path;
                    if (screen.equals("reducer")) showReducer();
                    else toast("Photo saved under " + targetKb + " KB");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    toast("Something went wrong. Please try again.");
                    if (screen.equals("reducer")) showReducer();
                });
            }
        }).start();
    }

    // ---------- 2. Passport Photo ----------

    private void showPassport() {
        screen = "passport";
        LinearLayout col = page("Passport Photo",
                "Drag to position your face. Pinch or use the slider to zoom.", true);

        Button pick = Ui.primary(this, pass == null ? "Pick Photo" : "Pick Another Photo");
        Ui.setPrimaryEnabled(this, pick, !busy);
        pick.setOnClickListener(v -> pickImage(REQ_PASSPORT, false));
        col.addView(pick, Ui.matchWrap());

        cropView = new CropView(this);
        int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 36);
        int cw = Math.min(w, Ui.dp(this, 320));
        int ch = Math.round(cw * (float) Logic.PASSPORT_H / Logic.PASSPORT_W);
        LinearLayout.LayoutParams cropP = new LinearLayout.LayoutParams(cw, ch);
        cropP.gravity = Gravity.CENTER_HORIZONTAL;
        cropP.topMargin = Ui.dp(this, 16);
        col.addView(cropView, cropP);
        if (pass != null) { cropView.setBitmap(pass.bitmap); cropView.setZoom(passZoom); }

        col.addView(label("Zoom"), Ui.withTop(Ui.matchWrap(), this, 14));
        SeekBar zoom = new SeekBar(this);
        zoom.setMax(300);
        zoom.setProgress(Math.round((passZoom - 1f) * 100));
        zoom.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
        zoom.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Ui.DIVIDER));
        zoom.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
        zoom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (user && cropView != null) { passZoom = 1f + p / 100f; cropView.setZoom(passZoom); }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        col.addView(zoom, Ui.matchWrap());
        col.addView(Ui.text(this,
                "Output: 413 x 531 JPG (35 x 45 mm at 300 dpi). "
                        + "Use a plain background photo for best results. "
                        + "This tool does not remove backgrounds.",
                13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 4));

        Button saveOne = Ui.primary(this, "Save Passport Photo");
        Ui.setPrimaryEnabled(this, saveOne, pass != null && !busy);
        saveOne.setOnClickListener(v -> savePassport(false, saveOne));
        col.addView(saveOne, Ui.withTop(Ui.matchWrap(), this, 18));

        Button saveSheet = Ui.secondary(this, "Save 4 x 6 Sheet (8 Photos)");
        Ui.setSecondaryEnabled(this, saveSheet, pass != null && !busy);
        saveSheet.setOnClickListener(v -> savePassport(true, saveSheet));
        col.addView(saveSheet, Ui.withTop(Ui.matchWrap(), this, 10));

        if (passResult != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, passResult, 15, Ui.TEXT, false));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
            // Only the latest saved file gets Open/Share, labelled clearly.
            ImageUtil.Saved latest = sheetSaved != null ? sheetSaved : passSaved;
            if (latest != null) {
                col.addView(Ui.text(this,
                        sheetSaved != null ? "Sheet file" : "Passport photo file",
                        13, Ui.MUTED, true),
                        Ui.withTop(Ui.matchWrap(), this, 10));
                col.addView(savedActions(latest, "image/jpeg"),
                        Ui.withTop(Ui.matchWrap(), this, 6));
            }
        }
    }

    private void savePassport(boolean sheet, Button btn) {
        if (pass == null || cropView == null || busy) return;
        passZoom = cropView.getZoom();
        Bitmap one = cropView.renderOutput(Logic.PASSPORT_W, Logic.PASSPORT_H);
        if (one == null) { toast("Pick a photo first"); return; }
        busy = true;
        Ui.setPrimaryEnabled(this, btn, false);
        btn.setText("Working...");
        new Thread(() -> {
            try {
                Bitmap out = one;
                if (sheet) {
                    out = Bitmap.createBitmap(Logic.SHEET_W, Logic.SHEET_H,
                            Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(out);
                    canvas.drawColor(Color.WHITE);
                    Paint line = new Paint();
                    line.setColor(Color.parseColor("#CCCCCC"));
                    line.setStyle(Paint.Style.STROKE);
                    line.setStrokeWidth(2f);
                    for (int i = 0; i < 8; i++) {
                        int[] cell = Logic.sheetCell(i);
                        canvas.drawBitmap(one, cell[0], cell[1], null);
                        canvas.drawRect(cell[0], cell[1],
                                cell[0] + Logic.PASSPORT_W,
                                cell[1] + Logic.PASSPORT_H, line);
                    }
                }
                byte[] bytes = ImageUtil.compress(out, Bitmap.CompressFormat.JPEG, 92);
                ImageUtil.Saved saved = ImageUtil.saveImage(this, bytes,
                        sheet ? "Zyro_Passport_Sheet" : "Zyro_Passport",
                        "jpg", "image/jpeg");
                HistoryStore.add(this, saved.uri, saved.name,
                        sheet ? "Passport Sheet" : "Passport Photo",
                        saved.size, saved.path);
                if (out != one) out.recycle();
                one.recycle();
                runOnUiThread(() -> {
                    busy = false;
                    if (sheet) { sheetSaved = saved; passSaved = null; }
                    else { passSaved = saved; sheetSaved = null; }
                    passResult = (sheet
                            ? "Sheet saved: 8 passport photos on a 4 x 6 inch sheet."
                            : "Passport photo saved: 413 x 531 JPG.")
                            + "\nSize: " + Logic.formatSize(saved.size)
                            + "\nSaved to " + saved.path;
                    if (screen.equals("passport")) showPassport();
                    else toast(sheet ? "Passport sheet saved"
                            : "Passport photo saved");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    toast("Something went wrong. Please try again.");
                    if (screen.equals("passport")) showPassport();
                });
            }
        }).start();
    }

    // ---------- 3. Resize & Convert ----------

    private void showResize() {
        screen = "resize";
        LinearLayout col = page("Resize & Convert",
                "Change photo size and format: JPG, PNG or WebP.", true);

        Button pick = Ui.primary(this, res == null ? "Pick Photo" : "Pick Another Photo");
        Ui.setPrimaryEnabled(this, pick, !busy);
        pick.setOnClickListener(v -> pickImage(REQ_RESIZE, false));
        col.addView(pick, Ui.matchWrap());

        EditText wIn = null, hIn = null;
        if (res != null) {
            col.addView(preview(res.bitmap, 200), Ui.withTop(Ui.matchWrap(), this, 14));
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, res.name + "\nOriginal: "
                    + Logic.formatSize(res.origBytes) + "  •  "
                    + res.origW + " x " + res.origH + " px", 14, Ui.TEXT, false));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 12));

            col.addView(label("New size (pixels)"), Ui.withTop(Ui.matchWrap(), this, 18));
            LinearLayout sizeRow = Ui.row(this);
            wIn = numberInput("Width", String.valueOf(res.bitmap.getWidth()));
            hIn = numberInput("Height", String.valueOf(res.bitmap.getHeight()));
            LinearLayout.LayoutParams wp = Ui.weight1();
            wp.rightMargin = Ui.dp(this, 6);
            sizeRow.addView(wIn, wp);
            sizeRow.addView(Ui.text(this, "x", 16, Ui.MUTED, true));
            LinearLayout.LayoutParams hp = Ui.weight1();
            hp.leftMargin = Ui.dp(this, 6);
            sizeRow.addView(hIn, hp);
            col.addView(sizeRow, Ui.withTop(Ui.matchWrap(), this, 8));

            CheckBox keep = check("Keep aspect ratio (fit inside this size)", resKeepAspect);
            keep.setOnCheckedChangeListener((b, checked) -> resKeepAspect = checked);
            col.addView(keep, Ui.withTop(Ui.matchWrap(), this, 6));
        }

        col.addView(label("Format"), Ui.withTop(Ui.matchWrap(), this, 18));
        final LinearLayout qualityBox = Ui.column(this);
        final LinearLayout resultBox = Ui.column(this);
        col.addView(chipRow(new String[]{"JPG", "PNG", "WebP"}, resFormat, idx -> {
            resFormat = idx;
            fillResizeQuality(qualityBox);
            fillResizeResult(resultBox);
        }), Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(qualityBox, Ui.matchWrap());
        fillResizeQuality(qualityBox);

        Button run = Ui.primary(this, "Convert and Save");
        Ui.setPrimaryEnabled(this, run, res != null && !busy);
        final EditText fw = wIn, fh = hIn;
        run.setOnClickListener(v -> runResize(run, fw, fh));
        col.addView(run, Ui.withTop(Ui.matchWrap(), this, 20));

        col.addView(resultBox, Ui.matchWrap());
        fillResizeResult(resultBox);
    }

    /** Quality slider / PNG note, refilled in place under the format chips. */
    private void fillResizeQuality(LinearLayout box) {
        box.removeAllViews();
        if (resFormat != 1) {
            TextView qLabel = label("Quality: " + resQuality);
            box.addView(qLabel, Ui.withTop(Ui.matchWrap(), this, 16));
            SeekBar q = new SeekBar(this);
            q.setMax(90);
            q.setProgress(resQuality - 10);
            q.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
            q.setProgressBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(Ui.DIVIDER));
            q.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
            q.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                    resQuality = p + 10;
                    qLabel.setText("QUALITY: " + resQuality);
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            box.addView(q, Ui.matchWrap());
        } else {
            box.addView(Ui.text(this, "PNG is lossless, so there is no quality setting. "
                    + "PNG files are usually larger.", 13, Ui.MUTED, false),
                    Ui.withTop(Ui.matchWrap(), this, 8));
        }
    }

    private void fillResizeResult(LinearLayout box) {
        box.removeAllViews();
        // Use the saved file's own format, not the currently picked chip.
        addResult(box, resResult, resSaved, resSavedMime);
    }

    private void runResize(Button run, EditText wIn, EditText hIn) {
        if (res == null || busy || wIn == null) return;
        int tw, th;
        try {
            tw = Integer.parseInt(wIn.getText().toString().trim());
            th = Integer.parseInt(hIn.getText().toString().trim());
        } catch (Exception e) {
            toast("Enter width and height in pixels");
            return;
        }
        if (tw < 1 || th < 1 || tw > 8000 || th > 8000) {
            toast("Size must be between 1 and 8000 pixels");
            return;
        }
        busy = true;
        Ui.setPrimaryEnabled(this, run, false);
        run.setText("Working...");
        final int format = resFormat, quality = resQuality;
        final boolean keepAspect = resKeepAspect;
        final ImageUtil.Picked src = res; // result matches this photo
        new Thread(() -> {
            try {
                int outW = tw, outH = th;
                if (keepAspect) {
                    double s = Math.min((double) tw / src.bitmap.getWidth(),
                            (double) th / src.bitmap.getHeight());
                    outW = Math.max(1, (int) Math.round(src.bitmap.getWidth() * s));
                    outH = Math.max(1, (int) Math.round(src.bitmap.getHeight() * s));
                }
                Bitmap out = Bitmap.createScaledBitmap(src.bitmap, outW, outH, true);
                Bitmap.CompressFormat fmt;
                String ext, mime;
                if (format == 1) { fmt = Bitmap.CompressFormat.PNG; ext = "png"; mime = "image/png"; }
                else if (format == 2) { fmt = ImageUtil.webpFormat(); ext = "webp"; mime = "image/webp"; }
                else { fmt = Bitmap.CompressFormat.JPEG; ext = "jpg"; mime = "image/jpeg"; }
                byte[] bytes = ImageUtil.compress(out, fmt, quality);
                if (out != src.bitmap) out.recycle();
                ImageUtil.Saved saved = ImageUtil.saveImage(this, bytes,
                        "Zyro_" + outW + "x" + outH, ext, mime);
                HistoryStore.add(this, saved.uri, saved.name, "Resize & Convert",
                        saved.size, saved.path);
                final int fw2 = outW, fh2 = outH;
                runOnUiThread(() -> {
                    busy = false;
                    resSaved = saved;
                    resSavedMime = mime;
                    resResult = "Done. Saved " + fw2 + " x " + fh2 + " " + ext.toUpperCase(Locale.US)
                            + ".\nBefore: " + Logic.formatSize(src.origBytes)
                            + "\nAfter: " + Logic.formatSize(saved.size)
                            + "\nSaved to " + saved.path;
                    if (screen.equals("resize")) showResize();
                    else toast("Resized photo saved");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    toast("Something went wrong. Please try again.");
                    if (screen.equals("resize")) showResize();
                });
            }
        }).start();
    }

    // ---------- 4. Image to PDF ----------

    private void showImageToPdf() {
        screen = "imgpdf";
        LinearLayout col = page("Image to PDF",
                "Pick photos and turn them into one PDF file.", true);

        Button pick = Ui.primary(this,
                pdfUris.isEmpty() ? "Pick Photos" : "Add More Photos");
        Ui.setPrimaryEnabled(this, pick, !busy);
        pick.setOnClickListener(v -> pickImage(REQ_IMG_PDF, true));
        col.addView(pick, Ui.matchWrap());

        if (!pdfUris.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this,
                    pdfUris.size() + (pdfUris.size() == 1 ? " photo" : " photos")
                            + " selected = " + pdfUris.size()
                            + (pdfUris.size() == 1 ? " page" : " pages"),
                    16, Ui.TEXT, true));
            int show = Math.min(pdfUris.size(), 6);
            for (int i = 0; i < show; i++) {
                card.addView(Ui.text(this, (i + 1) + ". "
                        + ImageUtil.displayName(this, pdfUris.get(i)),
                        13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 4));
            }
            if (pdfUris.size() > show) {
                card.addView(Ui.text(this, "...and " + (pdfUris.size() - show) + " more",
                        13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 4));
            }
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));

            LinearLayout row = Ui.row(this);
            Button removeLast = Ui.secondary(this, "Remove Last");
            Ui.setSecondaryEnabled(this, removeLast, !busy);
            removeLast.setOnClickListener(v -> {
                if (!pdfUris.isEmpty()) pdfUris.remove(pdfUris.size() - 1);
                pdfResult = null; pdfSaved = null;
                showImageToPdf();
            });
            Button clear = Ui.secondary(this, "Clear All");
            Ui.setSecondaryEnabled(this, clear, !busy);
            clear.setOnClickListener(v -> {
                pdfUris.clear();
                pdfResult = null; pdfSaved = null;
                showImageToPdf();
            });
            LinearLayout.LayoutParams rp = Ui.weight1();
            rp.rightMargin = Ui.dp(this, 8);
            row.addView(removeLast, rp);
            row.addView(clear, Ui.weight1());
            col.addView(row, Ui.withTop(Ui.matchWrap(), this, 10));
        }

        col.addView(label("Page size"), Ui.withTop(Ui.matchWrap(), this, 18));
        col.addView(chipRow(new String[]{"A4", "Letter", "Fit image"}, pdfPageMode,
                idx -> pdfPageMode = idx), Ui.withTop(Ui.matchWrap(), this, 8));

        CheckBox margin = check("White margin around each photo", pdfMargin);
        margin.setOnCheckedChangeListener((b, checked) -> pdfMargin = checked);
        col.addView(margin, Ui.withTop(Ui.matchWrap(), this, 10));

        Button run = Ui.primary(this, "Create PDF and Save");
        Ui.setPrimaryEnabled(this, run, !pdfUris.isEmpty() && !busy);
        run.setOnClickListener(v -> runImageToPdf(run));
        col.addView(run, Ui.withTop(Ui.matchWrap(), this, 20));

        addResult(col, pdfResult, pdfSaved, "application/pdf");
    }

    private void runImageToPdf(Button run) {
        if (pdfUris.isEmpty() || busy) return;
        busy = true;
        Ui.setPrimaryEnabled(this, run, false);
        run.setText("Creating PDF...");
        final List<Uri> uris = new ArrayList<>(pdfUris);
        final int mode = pdfPageMode;
        final int margin = pdfMargin ? 36 : 0;
        new Thread(() -> {
            PdfDocument doc = new PdfDocument();
            try {
                for (Uri uri : uris) {
                    ImageUtil.Picked p = ImageUtil.load(this, uri, 2000);
                    int[] page = Logic.pdfPageSize(mode, p.bitmap.getWidth(), p.bitmap.getHeight());
                    PdfDocument.PageInfo info = new PdfDocument.PageInfo
                            .Builder(page[0], page[1], doc.getPages().size() + 1).create();
                    PdfDocument.Page pg = doc.startPage(info);
                    Canvas canvas = pg.getCanvas();
                    canvas.drawColor(Color.WHITE);
                    int[] r = Logic.pdfDrawRect(page[0], page[1],
                            p.bitmap.getWidth(), p.bitmap.getHeight(), margin);
                    canvas.drawBitmap(p.bitmap, null,
                            new Rect(r[0], r[1], r[0] + r[2], r[1] + r[3]),
                            new Paint(Paint.FILTER_BITMAP_FLAG));
                    doc.finishPage(pg);
                    p.bitmap.recycle();
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                doc.writeTo(out);
                byte[] bytes = out.toByteArray();
                ImageUtil.Saved saved = ImageUtil.savePdf(this, bytes, "Zyro_PDF");
                HistoryStore.add(this, saved.uri, saved.name, "Image to PDF",
                        saved.size, saved.path);
                runOnUiThread(() -> {
                    busy = false;
                    pdfSaved = saved;
                    pdfResult = "PDF created: " + uris.size()
                            + (uris.size() == 1 ? " page" : " pages")
                            + ", " + Logic.formatSize(saved.size)
                            + "\nSaved to " + saved.path;
                    if (screen.equals("imgpdf")) showImageToPdf();
                    else toast("PDF created and saved");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    toast("Could not create the PDF. One photo may be damaged.");
                    if (screen.equals("imgpdf")) showImageToPdf();
                });
            } finally {
                doc.close();
            }
        }).start();
    }

    // ---------- 5. PDF to Images ----------

    private void countPdfPages() {
        final Uri uri = pdfInUri;
        new Thread(() -> {
            int count = -2;
            try (ParcelFileDescriptor fd =
                         getContentResolver().openFileDescriptor(uri, "r")) {
                if (fd != null) {
                    PdfRenderer renderer = new PdfRenderer(fd);
                    count = renderer.getPageCount();
                    renderer.close();
                }
            } catch (Exception e) {
                count = -2;
            }
            final int c = count;
            runOnUiThread(() -> {
                if (uri.equals(pdfInUri)) {
                    pdfInPages = c;
                    if (screen.equals("pdfimg")) showPdfToImages();
                }
            });
        }).start();
    }

    private void showPdfToImages() {
        screen = "pdfimg";
        LinearLayout col = page("PDF to Images",
                "Turn every page of a PDF into a JPG photo.", true);

        Button pick = Ui.primary(this, pdfInUri == null ? "Pick PDF" : "Pick Another PDF");
        Ui.setPrimaryEnabled(this, pick, !busy);
        pick.setOnClickListener(v -> pickPdf());
        col.addView(pick, Ui.matchWrap());

        if (pdfInUri != null) {
            LinearLayout card = Ui.card(this);
            String pages = pdfInPages == -1 ? "Reading pages..."
                    : pdfInPages == -2 ? "This PDF could not be opened. "
                            + "It may be password protected or damaged."
                    : pdfInPages + (pdfInPages == 1 ? " page" : " pages");
            card.addView(Ui.text(this, pdfInName, 15, Ui.TEXT, true));
            card.addView(Ui.text(this, pages, 14,
                    pdfInPages == -2 ? Ui.DANGER : Ui.MUTED, false),
                    Ui.withTop(Ui.matchWrap(), this, 4));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
        }

        col.addView(label("Image quality"), Ui.withTop(Ui.matchWrap(), this, 18));
        col.addView(chipRow(new String[]{"150 dpi (smaller)", "200 dpi (sharper)"},
                pdfDpi == 200 ? 1 : 0,
                idx -> pdfDpi = idx == 1 ? 200 : 150),
                Ui.withTop(Ui.matchWrap(), this, 8));

        Button run = Ui.primary(this, "Convert Pages and Save");
        boolean ready = pdfInUri != null && pdfInPages > 0 && !busy;
        Ui.setPrimaryEnabled(this, run, ready);
        run.setOnClickListener(v -> runPdfToImages(run));
        col.addView(run, Ui.withTop(Ui.matchWrap(), this, 20));

        if (pdfImgResult != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, pdfImgResult, 15, Ui.TEXT, false));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
            if (!pdfImgSaved.isEmpty()) {
                LinearLayout row = Ui.row(this);
                Button openFirst = Ui.secondary(this, "Open First");
                openFirst.setOnClickListener(v ->
                        openFile(pdfImgSaved.get(0).uri, "image/jpeg"));
                Button shareAll = Ui.secondary(this,
                        pdfImgSaved.size() == 1 ? "Share" : "Share All");
                shareAll.setOnClickListener(v -> sharePdfImages());
                LinearLayout.LayoutParams op = Ui.weight1();
                op.rightMargin = Ui.dp(this, 8);
                row.addView(openFirst, op);
                row.addView(shareAll, Ui.weight1());
                col.addView(row, Ui.withTop(Ui.matchWrap(), this, 10));
            }
        }
    }

    private void sharePdfImages() {
        try {
            if (pdfImgSaved.size() == 1) {
                share(pdfImgSaved.get(0).uri, "image/jpeg");
                return;
            }
            ArrayList<Uri> uris = new ArrayList<>();
            for (ImageUtil.Saved s : pdfImgSaved) uris.add(s.uri);
            Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE);
            i.setType("image/jpeg");
            i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share pages"));
        } catch (Exception e) { toast("No app found to share with"); }
    }

    private void runPdfToImages(Button run) {
        if (pdfInUri == null || busy) return;
        busy = true;
        Ui.setPrimaryEnabled(this, run, false);
        run.setText("Converting...");
        final Uri uri = pdfInUri;
        final int dpi = pdfDpi;
        new Thread(() -> {
            List<ImageUtil.Saved> saved = new ArrayList<>();
            String error = null;
            try (ParcelFileDescriptor fd =
                         getContentResolver().openFileDescriptor(uri, "r")) {
                if (fd == null) throw new IOException("Cannot open PDF");
                PdfRenderer renderer = new PdfRenderer(fd);
                int count = renderer.getPageCount();
                for (int i = 0; i < count; i++) {
                    PdfRenderer.Page page = renderer.openPage(i);
                    int w = Logic.pdfRenderWidth(page.getWidth(), dpi, 3000);
                    int h = Math.max(1, Math.round(
                            (float) page.getHeight() * w / page.getWidth()));
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(Color.WHITE);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    page.close();
                    byte[] bytes = ImageUtil.compress(bmp,
                            Bitmap.CompressFormat.JPEG, 90);
                    bmp.recycle();
                    ImageUtil.Saved s = ImageUtil.saveImage(this, bytes,
                            "Zyro_Page_" + (i + 1), "jpg", "image/jpeg");
                    HistoryStore.add(this, s.uri, s.name, "PDF to Images",
                            s.size, s.path);
                    saved.add(s);
                }
                renderer.close();
            } catch (SecurityException e) {
                error = "This PDF is password protected, so its pages cannot be converted.";
            } catch (Exception e) {
                error = "This PDF could not be read. It may be damaged or password protected.";
            }
            final String err = error;
            runOnUiThread(() -> {
                busy = false;
                if (err != null && saved.isEmpty()) {
                    pdfImgResult = err;
                    pdfImgSaved.clear();
                } else {
                    pdfImgSaved.clear();
                    pdfImgSaved.addAll(saved);
                    pdfImgResult = "Done. Saved " + saved.size()
                            + (saved.size() == 1 ? " page" : " pages")
                            + " as JPG photos in Pictures/ZyroTools."
                            + (err != null ? "\nStopped early: " + err : "");
                }
                if (screen.equals("pdfimg")) showPdfToImages();
                else toast(err != null && saved.isEmpty()
                        ? err : "PDF pages saved as photos");
            });
        }).start();
    }


    // ---------- Form Pass (headline feature) ----------

    private FormPass.Preset currentPreset() {
        if (fpPreset >= FormPass.PRESETS.length) {
            return FormPass.customPreset(fpCustomMin, fpCustomMax, fpCustomW, fpCustomH);
        }
        return FormPass.PRESETS[fpPreset];
    }

    private void showFormPass() {
        screen = "formpass";
        LinearLayout col = page("Form Pass",
                "Pick your form. We set the exact size and check size, "
                        + "dimensions and format before you upload.", true);

        col.addView(label("Your form"), Ui.matchWrap());
        String[] names = new String[FormPass.PRESETS.length + 1];
        for (int i = 0; i < FormPass.PRESETS.length; i++) names[i] = FormPass.PRESETS[i].name;
        names[FormPass.PRESETS.length] = "Custom";
        final LinearLayout body = Ui.column(this);
        fpBody = body;
        col.addView(chipRow(names, fpPreset, idx -> {
            fpPreset = idx;
            fpResult = null; fpSaved.clear();
            fillFormPassBody(body); // only below the chips; strip never moves
        }), Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(body, Ui.matchWrap());
        fillFormPassBody(body);
    }

    /** Everything under the Form Pass preset chips, rebuilt in place. */
    private void fillFormPassBody(LinearLayout col) {
        col.removeAllViews();
        FormPass.Preset preset = currentPreset();

        if (fpPreset >= FormPass.PRESETS.length) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "Your rule (from the advertisement)",
                    16, Ui.TEXT, true));
            LinearLayout r1 = Ui.row(this);
            EditText minIn = numberInput("Min KB", String.valueOf(fpCustomMin));
            EditText maxIn = numberInput("Max KB", String.valueOf(fpCustomMax));
            LinearLayout.LayoutParams a = Ui.weight1(); a.rightMargin = Ui.dp(this, 8);
            r1.addView(minIn, a); r1.addView(maxIn, Ui.weight1());
            card.addView(r1, Ui.withTop(Ui.matchWrap(), this, 10));
            LinearLayout r2 = Ui.row(this);
            EditText wIn = numberInput("Width px", String.valueOf(fpCustomW));
            EditText hIn = numberInput("Height px", String.valueOf(fpCustomH));
            LinearLayout.LayoutParams b = Ui.weight1(); b.rightMargin = Ui.dp(this, 8);
            r2.addView(wIn, b); r2.addView(hIn, Ui.weight1());
            card.addView(r2, Ui.withTop(Ui.matchWrap(), this, 8));
            Button apply = Ui.secondary(this, "Apply Rule");
            apply.setOnClickListener(v -> {
                try {
                    int mn = Integer.parseInt(minIn.getText().toString().trim());
                    int mx = Integer.parseInt(maxIn.getText().toString().trim());
                    int w = Integer.parseInt(wIn.getText().toString().trim());
                    int h = Integer.parseInt(hIn.getText().toString().trim());
                    if (mx < 5 || mn < 0 || mn >= mx || w < 10 || h < 10
                            || w > 4000 || h > 4000) {
                        toast("Check the rule: max KB must be bigger than min KB");
                        return;
                    }
                    fpCustomMin = mn; fpCustomMax = mx; fpCustomW = w; fpCustomH = h;
                    fpResult = null; fpSaved.clear();
                    fillFormPassBody(col);
                } catch (Exception e) {
                    toast("Enter numbers for KB and pixels");
                }
            });
            card.addView(apply, Ui.withTop(Ui.matchWrap(), this, 10));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
            preset = currentPreset();
        }

        col.addView(ruleGuideCard(preset),
                Ui.withTop(Ui.matchWrap(), this, 14));

        boolean allPicked = true;
        for (int i = 0; i < preset.items.length; i++) {
            FormPass.ItemSpec spec = preset.items[i];
            ImageUtil.Picked picked = fpPicked.get(preset.id + ":" + spec.key);
            if (picked == null) allPicked = false;
            LinearLayout card = Ui.card(this);
            LinearLayout headRow = Ui.row(this);
            headRow.addView(Ui.iconChip(this,
                    spec.key.equals("photo") ? Icons.PORTRAIT
                            : spec.key.equals("signature") ? Icons.SIGNATURE
                            : Icons.CNIC,
                    spec.key.equals("photo") ? Ui.ACCENT
                            : spec.key.equals("signature") ? Ui.VIOLET : Ui.ORANGE));
            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, spec.label, 17, Ui.TEXT, true));
            texts.addView(oneLine(spec.specLine(), 13.5f, 10.5f, Ui.TEXT, true, 134),
                    Ui.withTop(Ui.matchWrap(), this, 3));
            texts.addView(oneLine(spec.background, 12.5f, 10f, Ui.MUTED, false, 134),
                    Ui.withTop(Ui.matchWrap(), this, 2));
            LinearLayout.LayoutParams tp = Ui.weight1();
            tp.leftMargin = Ui.dp(this, 14);
            headRow.addView(texts, tp);
            card.addView(headRow, Ui.matchWrap());
            if (picked != null) {
                card.addView(preview(picked.bitmap, 150),
                        Ui.withTop(Ui.matchWrap(), this, 12));
                card.addView(Ui.text(this, picked.name + "  •  "
                        + Logic.formatSize(picked.origBytes) + "  •  "
                        + picked.origW + " x " + picked.origH + " px",
                        13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 8));
            }
            Button pick = picked == null
                    ? Ui.primary(this, "Pick " + spec.label)
                    : Ui.secondary(this, "Pick Another " + spec.label);
            if (picked == null) Ui.setPrimaryEnabled(this, pick, !busy);
            else Ui.setSecondaryEnabled(this, pick, !busy);
            final int slot = i;
            pick.setOnClickListener(v -> pickImage(REQ_FORM_BASE + slot, false));
            card.addView(pick, Ui.withTop(Ui.matchWrap(), this, 12));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 12));
        }

        Button run = Ui.primary(this, "Make My Form Pack");
        boolean ready = allPicked && !busy;
        Ui.setPrimaryEnabled(this, run, ready);
        run.setOnClickListener(v -> runFormPass(run));
        col.addView(run, Ui.withTop(Ui.matchWrap(), this, 20));
        col.addView(Ui.text(this,
                "Files save together in Pictures/ZyroTools/FormPack. "
                        + "Nothing is uploaded; checking happens on this phone.",
                13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 8));

        if (fpResult != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, fpResult, 15, Ui.TEXT, false));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 14));
            if (!fpSaved.isEmpty()) {
                LinearLayout row = Ui.row(this);
                Button openFirst = Ui.secondary(this, "Open Photo");
                openFirst.setOnClickListener(v ->
                        openFile(fpSaved.get(0).uri, "image/jpeg"));
                Button sharePack = Ui.secondary(this,
                        fpSaved.size() == 1 ? "Share" : "Share Pack");
                sharePack.setOnClickListener(v -> shareFormPack());
                LinearLayout.LayoutParams op = Ui.weight1();
                op.rightMargin = Ui.dp(this, 8);
                row.addView(openFirst, op);
                row.addView(sharePack, Ui.weight1());
                col.addView(row, Ui.withTop(Ui.matchWrap(), this, 10));
                View ad = AdsManager.bannerView(this, AdsManager.Placement.AFTER_RESULT);
                if (ad != null) col.addView(ad, Ui.withTop(Ui.matchWrap(), this, 12));
            }
        }
    }

    /** Single line that shrinks its font just enough to fit, never wraps. */
    private TextView oneLine(String s, float maxSp, float minSp,
                             int color, boolean bold) {
        return oneLine(s, maxSp, minSp, color, bold, 76);
    }

    private TextView oneLine(String s, float maxSp, float minSp,
                             int color, boolean bold, int insetDp) {
        TextView t = Ui.text(this, s, maxSp, color, bold);
        t.setSingleLine(true);
        t.setEllipsize(null);
        float availDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density - insetDp;
        Paint paint = new Paint(t.getPaint());
        float sp = maxSp;
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        while (sp > minSp && paint.measureText(s)
                > availDp * getResources().getDisplayMetrics().density) {
            sp -= 0.5f;
            paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        }
        t.setTextSize(sp);
        return t;
    }

    private View guideDivider() {
        View v = new View(this);
        v.setBackgroundColor(Ui.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1)));
        lp.topMargin = Ui.dp(this, 14);
        lp.bottomMargin = Ui.dp(this, 14);
        v.setLayoutParams(lp);
        return v;
    }

    /**
     * Form Pass rule guide, four-company style: Apple grouped rows with
     * hairline dividers, Google clear labels, Microsoft clean structure,
     * Meta friendly chips. Each item is a label chip, one spec line, and
     * one note line. Nothing wraps ragged.
     */
    private LinearLayout ruleGuideCard(FormPass.Preset preset) {
        LinearLayout card = Ui.card(this);
        LinearLayout titleRow = Ui.row(this);
        LinearLayout.LayoutParams titleLp = Ui.weight1();
        titleRow.addView(Ui.text(this, preset.name + " rule", 17, Ui.TEXT, true),
                titleLp);
        TextView guideChip = Ui.text(this, "Guide", 12, Ui.BTN_TEXT, true);
        guideChip.setGravity(Gravity.CENTER);
        guideChip.setBackground(Ui.secondaryBackground(this, 14));
        guideChip.setPadding(Ui.dp(this, 12), Ui.dp(this, 5),
                Ui.dp(this, 12), Ui.dp(this, 5));
        titleRow.addView(guideChip, Ui.wrapWrap());
        card.addView(titleRow, Ui.matchWrap());
        card.addView(oneLine(preset.note, 13.5f, 11.5f, Ui.MUTED, false),
                Ui.withTop(Ui.matchWrap(), this, 4));
        card.addView(guideDivider());
        for (int i = 0; i < preset.items.length; i++) {
            FormPass.ItemSpec spec = preset.items[i];
            if (i > 0) card.addView(guideDivider());
            TextView chip = Ui.text(this, spec.label, 12, Ui.PRIMARY_TEXT, true);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(Ui.solid(Ui.PRIMARY_FILL, 14, this));
            chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 5),
                    Ui.dp(this, 12), Ui.dp(this, 5));
            card.addView(chip, Ui.wrapWrap());
            card.addView(oneLine(spec.specLine(), 15f, 11.5f, Ui.TEXT, true),
                    Ui.withTop(Ui.matchWrap(), this, 8));
            card.addView(oneLine(spec.background, 13f, 11f, Ui.MUTED, false),
                    Ui.withTop(Ui.matchWrap(), this, 3));
        }
        card.addView(guideDivider());
        card.addView(oneLine("\u24d8  Official advertisement rule always wins.",
                12.5f, 11f, Ui.MUTED, false), Ui.matchWrap());
        return card;
    }

    private void refreshFormPassBody() {
        if (screen.equals("formpass") && fpBody != null) {
            fillFormPassBody(fpBody);
        }
        // Elsewhere: leave the user where they are; callers toast.
    }

    private void shareFormPack() {
        try {
            if (fpSaved.size() == 1) {
                share(fpSaved.get(0).uri, "image/jpeg");
                return;
            }
            ArrayList<Uri> uris = new ArrayList<>();
            for (ImageUtil.Saved sv : fpSaved) uris.add(sv.uri);
            Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE);
            i.setType("image/jpeg");
            i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share Form Pack"));
        } catch (Exception e) { toast("No app found to share with"); }
    }

    /** Encode one item into its rule: exact dimensions, safe-middle KB. */
    private byte[] encodeForSpec(Bitmap src, FormPass.ItemSpec spec) throws Exception {
        Bitmap base;
        boolean recycleBase = false;
        if (spec.width > 0 && spec.height > 0) {
            base = ImageUtil.cropToExact(src, spec.width, spec.height);
            recycleBase = base != src;
        } else {
            base = src;
        }
        long minBytes = spec.minKb * 1024L;
        long maxBytes = spec.maxKb * 1024L;
        long targetBytes = spec.targetKb() * 1024L;
        byte[] bestInRange = null;
        long bestDist = Long.MAX_VALUE;
        byte[] smallest = null;
        byte[] largestUnderMax = null;
        for (int q = 96; q >= 5; q -= 3) {
            byte[] bytes = ImageUtil.compress(base, Bitmap.CompressFormat.JPEG, q);
            if (smallest == null || bytes.length < smallest.length) smallest = bytes;
            if (bytes.length <= maxBytes
                    && (largestUnderMax == null || bytes.length > largestUnderMax.length)) {
                largestUnderMax = bytes;
            }
            if (bytes.length >= minBytes && bytes.length <= maxBytes) {
                long dist = Math.abs(bytes.length - targetBytes);
                if (dist < bestDist) { bestDist = dist; bestInRange = bytes; }
            }
        }
        if (recycleBase) base.recycle();
        if (bestInRange != null) {
            // Lift a low result toward the safe middle when a minimum exists.
            if (spec.minKb > 0 && bestInRange.length < targetBytes) {
                return FormPass.padJpegTo(bestInRange, targetBytes, maxBytes);
            }
            return bestInRange;
        }
        if (largestUnderMax != null && spec.minKb > 0) {
            // Everything encoded below the minimum: pad up into the range,
            // never past the form maximum.
            return FormPass.padJpegTo(largestUnderMax, targetBytes, maxBytes);
        }
        if (largestUnderMax != null) return largestUnderMax;
        return smallest; // still over max at exact dimensions: checker will FAIL honestly
    }

    private void runFormPass(Button run) {
        if (busy) return;
        FormPass.Preset preset = currentPreset();
        for (FormPass.ItemSpec spec : preset.items) {
            if (fpPicked.get(preset.id + ":" + spec.key) == null) {
                toast("Pick your " + spec.label + " first");
                return;
            }
        }
        busy = true;
        Ui.setPrimaryEnabled(this, run, false);
        run.setText("Checking size and format...");
        // Snapshot: the pack is built from exactly these picked files,
        // even if the user navigates around while it runs.
        final java.util.Map<String, ImageUtil.Picked> pickedSnapshot =
                new java.util.HashMap<>(fpPicked);
        new Thread(() -> {
            try {
                String folder = "Pictures/ZyroTools/FormPack_"
                        + preset.name.replaceAll("[^A-Za-z0-9]+", "")
                        + "_" + (System.currentTimeMillis() % 100000000L);
                List<ImageUtil.Saved> saved = new ArrayList<>();
                StringBuilder report = new StringBuilder();
                boolean everythingPass = true;
                for (FormPass.ItemSpec spec : preset.items) {
                    ImageUtil.Picked picked =
                            pickedSnapshot.get(preset.id + ":" + spec.key);
                    byte[] bytes = encodeForSpec(picked.bitmap, spec);
                    int outW = spec.width > 0 ? spec.width : picked.bitmap.getWidth();
                    int outH = spec.height > 0 ? spec.height : picked.bitmap.getHeight();
                    ImageUtil.Saved sv = ImageUtil.saveImageExact(this, bytes,
                            spec.key + ".jpg", "image/jpeg", folder);
                    HistoryStore.add(this, sv.uri, sv.name,
                            "Form Pass " + preset.name, sv.size, sv.path);
                    saved.add(sv);
                    List<FormPass.Check> checks = FormPass.check(spec, bytes, outW, outH);
                    boolean pass = FormPass.allPass(checks);
                    everythingPass = everythingPass && pass;
                    report.append(spec.label).append(pass ? "  ✓ PASS" : "  ✗ CHECK")
                            .append('\n');
                    for (FormPass.Check c : checks) {
                        report.append("   ").append(c.pass ? "✓" : "✗").append(' ')
                                .append(c.label).append(": ").append(c.detail).append('\n');
                    }
                    report.append("   Background reminder (check yourself, "
                            + "not verified by the app): ")
                            .append(spec.background).append('\n');
                }
                final String head = everythingPass
                        ? "✓ Form Pack ready. Size, dimensions and format "
                                + "passed.\n"
                        : "Form Pack saved, but check the ✗ lines below before uploading.\n";
                final String text = head + "\n" + report
                        + "\nSaved in " + folder
                        + "\nConfirm the rule in your official advertisement before submitting.";
                runOnUiThread(() -> {
                    busy = false;
                    fpSaved.clear();
                    fpSaved.addAll(saved);
                    fpResult = text;
                    if (screen.equals("formpass")) refreshFormPassBody();
                    else toast("Form Pack ready in Pictures/ZyroTools");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    toast("Something went wrong. Please try again.");
                    if (screen.equals("formpass")) refreshFormPassBody();
                });
            }
        }).start();
    }

    // ---------- 6. History ----------

    private void showHistory() {
        screen = "history";
        LinearLayout col = page("History",
                "Files created by this app on this phone.", false);
        List<HistoryStore.Item> items = HistoryStore.load(this);
        if (items.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "Nothing here yet.", 16, Ui.TEXT, true));
            card.addView(Ui.text(this,
                    "Files you create with the tools will appear here.",
                    14, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 4));
            col.addView(card, Ui.matchWrap());
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("d MMM, h:mm a", Locale.US);
        for (HistoryStore.Item it : items) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, it.name, 15, Ui.TEXT, true));
            card.addView(Ui.text(this, it.kind + "  •  " + Logic.formatSize(it.size)
                    + "  •  " + fmt.format(new Date(it.time)),
                    13, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 3));
            if (it.path != null && it.path.length() > 0) {
                card.addView(Ui.text(this, it.path, 12, Ui.MUTED, false),
                        Ui.withTop(Ui.matchWrap(), this, 2));
            }
            String mime = it.name.toLowerCase(Locale.US).endsWith(".pdf")
                    ? "application/pdf"
                    : it.name.toLowerCase(Locale.US).endsWith(".png") ? "image/png"
                    : it.name.toLowerCase(Locale.US).endsWith(".webp") ? "image/webp"
                    : "image/jpeg";
            Uri uri = Uri.parse(it.uri);
            LinearLayout row = Ui.row(this);
            Button open = Ui.secondary(this, "Open");
            open.setOnClickListener(v -> {
                if (historyFileExists(uri)) openFile(uri, mime);
                else toast("This file was deleted or moved. "
                        + "It is no longer on the phone.");
            });
            Button share = Ui.secondary(this, "Share");
            share.setOnClickListener(v -> {
                if (historyFileExists(uri)) share(uri, mime);
                else toast("This file was deleted or moved. "
                        + "It is no longer on the phone.");
            });
            Button delete = Ui.secondary(this, "Delete");
            delete.setTextColor(Ui.DANGER);
            delete.setOnClickListener(v -> confirmDelete(it));
            LinearLayout.LayoutParams p1 = Ui.weight1(); p1.rightMargin = Ui.dp(this, 6);
            LinearLayout.LayoutParams p2 = Ui.weight1(); p2.rightMargin = Ui.dp(this, 6);
            row.addView(open, p1);
            row.addView(share, p2);
            row.addView(delete, Ui.weight1());
            card.addView(row, Ui.withTop(Ui.matchWrap(), this, 10));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 10));
        }
    }

    private boolean historyFileExists(Uri uri) {
        try (java.io.InputStream in =
                     getContentResolver().openInputStream(uri)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    private void confirmDelete(HistoryStore.Item it) {
        showSafe(dialog()
                .setTitle("Delete this file?")
                .setMessage(it.name + "\n\nThe file will be deleted from your phone "
                        + "and removed from History.")
                .setPositiveButton("Delete", (d, w) -> {
                    try {
                        getContentResolver().delete(Uri.parse(it.uri), null, null);
                    } catch (Exception ignored) { }
                    HistoryStore.remove(this, it);
                    toast("Deleted");
                    showHistory();
                })
                .setNegativeButton("Cancel", null));
    }

    // ---------- 7. Premium ----------

    private void showPremium() {
        screen = "premium";
        LinearLayout col = page("Premium",
                "Simple and honest: every tool is fully free in this build.", false);

        LinearLayout banner = Ui.card(this);
        banner.setBackground(Ui.accentGradient(this, 28));
        banner.addView(Ui.text(this, "Zyro Premium (coming soon)",
                20, Color.WHITE, true));
        banner.addView(Ui.text(this,
                "Planned price: $2.99/month or $14.99 lifetime. "
                        + "The final price will be set by the app owner.",
                14, Color.WHITE, false),
                Ui.withTop(Ui.matchWrap(), this, 4));
        col.addView(banner, Ui.matchWrap());

        col.addView(label("Free vs Premium"), Ui.withTop(Ui.matchWrap(), this, 18));
        LinearLayout table = Ui.card(this);
        String[][] rows = {
            {"Form Pass + all tools", "Yes", "Yes"},
            {"Exact KB + checker report", "Yes", "Yes"},
            {"Passport photo + sheet", "Yes", "Yes"},
            {"Ads", "Small ads later", "No ads"},
            {"Batch processing (many photos at once)", "No", "Yes"},
            {"Highest quality exports", "Standard", "Highest"},
            {"Works offline", "Yes", "Yes"},
        };
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, "Feature", 13, Ui.MUTED, true), Ui.weight1());
        TextView hf = Ui.text(this, "Free", 13, Ui.MUTED, true);
        hf.setGravity(Gravity.CENTER);
        head.addView(hf, new LinearLayout.LayoutParams(Ui.dp(this, 76),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView hp = Ui.text(this, "Premium", 13, Ui.MUTED, true);
        hp.setGravity(Gravity.CENTER);
        head.addView(hp, new LinearLayout.LayoutParams(Ui.dp(this, 76),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        table.addView(head);
        for (String[] r : rows) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            row.addView(Ui.text(this, r[0], 14, Ui.TEXT, false), Ui.weight1());
            TextView f = Ui.text(this, r[1], 13, Ui.MUTED, false);
            f.setGravity(Gravity.CENTER);
            row.addView(f, new LinearLayout.LayoutParams(Ui.dp(this, 76),
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            TextView pv = Ui.text(this, r[2], 13, Ui.ACCENT_TEXT, true);
            pv.setGravity(Gravity.CENTER);
            row.addView(pv, new LinearLayout.LayoutParams(Ui.dp(this, 76),
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            table.addView(row);
        }
        col.addView(table, Ui.withTop(Ui.matchWrap(), this, 8));

        LinearLayout note = Ui.card(this);
        note.addView(Ui.text(this, "About ads in this build", 16, Ui.TEXT, true));
        note.addView(Ui.text(this,
                "Real ads are NOT live yet, and this build earns nothing. "
                        + "The code is AdMob-ready with Google's official TEST ad "
                        + "unit IDs and placements only after a result is saved "
                        + "(never mid-task). Real ads switch on only after the "
                        + "owner creates his own AdMob account, pastes his real "
                        + "IDs, and the Google Mobile Ads SDK is integrated. "
                        + "There is no fake purchase button and nothing is locked.",
                14, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 6));
        // No dead-end promise: while ads are not connected the button is
        // disabled with the honest label. It only becomes a real rewarded
        // trial button once ads actually run.
        Button trial = AdsManager.adsActive()
                ? Ui.secondary(this, "Watch an Ad for a Premium Trial")
                : Ui.secondary(this, "Ads not connected yet");
        if (AdsManager.adsActive()) {
            trial.setOnClickListener(v -> AdsManager.showRewarded(this,
                    new AdsManager.RewardCallback() {
                        @Override public void onRewardEarned() {
                            toast("Premium trial unlocked for today");
                        }
                        @Override public void onUnavailable(String reason) {
                            toast(reason);
                        }
                    }));
        } else {
            Ui.setSecondaryEnabled(this, trial, false);
        }
        note.addView(trial, Ui.withTop(Ui.matchWrap(), this, 12));
        col.addView(note, Ui.withTop(Ui.matchWrap(), this, 14));

        LinearLayout privacy = Ui.card(this);
        privacy.addView(Ui.text(this, "Your privacy", 16, Ui.TEXT, true));
        privacy.addView(Ui.text(this,
                "All tools work fully offline on this phone. Your photos, "
                        + "signatures, CNIC and PDFs never leave the device, "
                        + "and no account or login is needed. When ads are "
                        + "switched on later, only the ad SDK will use the "
                        + "internet; your files still stay on the phone.",
                14, Ui.MUTED, false), Ui.withTop(Ui.matchWrap(), this, 6));
        col.addView(privacy, Ui.withTop(Ui.matchWrap(), this, 12));

        TextView ver = Ui.text(this, "Zyro Photo & PDF Tools  •  Version "
                        + Updater.currentVersionName(this),
                13, Ui.MUTED, false);
        ver.setGravity(Gravity.CENTER);
        col.addView(ver, Ui.withTop(Ui.matchWrap(), this, 18));
    }

    // ---------- 8. Settings + Updates + Privacy ----------

    private Updater.Callback updateCallback() {
        return new Updater.Callback() {
            @Override public void onStatus(String status) {
                runOnUiThread(() -> {
                    setUpdateStatus(status);
                    refreshUpdateButton();
                });
            }
            @Override public void onProgress(int percent) {
                runOnUiThread(() -> showUpdateProgress(percent, 0, 0, 0));
            }
            @Override public void onDownloadProgress(int percent, long done,
                                                     long total, long speed) {
                runOnUiThread(() -> showUpdateProgress(percent, done, total, speed));
            }
            @Override public void onReadyToInstall(java.io.File apk, String v) {
                runOnUiThread(() -> {
                    readyUpdateFile = apk;
                    readyUpdateName = v;
                    updateFailed = false;
                    hideUpdateProgress();
                    setUpdateStatus("Update " + v
                            + " is downloaded and verified. Ready to install.");
                    refreshUpdateButton();
                    if (foreground && !installDialogShownFor.equals(v)
                            && !isFinishing() && !isDestroyed()) {
                        installDialogShownFor = v;
                        showSafe(dialog()
                                .setTitle("Update ready")
                                .setMessage("Zyro " + v + " is downloaded and "
                                        + "verified. Install it now? Your "
                                        + "files and settings stay as they are.")
                                .setPositiveButton("Install Now",
                                        (d, w) -> startInstall())
                                .setNegativeButton("Later", null));
                    } else if (!screen.equals("settings")) {
                        toast("Zyro update " + v + " ready. Open Settings to install.");
                    }
                });
            }
            @Override public void onUpToDate(String v) {
                runOnUiThread(() -> {
                    updateFailed = false;
                    hideUpdateProgress();
                    setUpdateStatus("You are on the latest version (" + v + ").");
                    refreshUpdateButton();
                });
            }
            @Override public void onError(String message) {
                runOnUiThread(() -> {
                    updateFailed = true;
                    hideUpdateProgress();
                    setUpdateStatus(message);
                    refreshUpdateButton();
                });
            }
        };
    }

    private void showUpdateProgress(int percent, long done, long total,
                                    long speed) {
        if (percent < 0) { hideUpdateProgress(); return; }
        if (updateProgressBar != null && screen.equals("settings")) {
            updateProgressBar.setVisibility(View.VISIBLE);
            updateProgressBar.setIndeterminate(false);
            updateProgressBar.setProgress(percent);
        }
        StringBuilder t = new StringBuilder("Downloading update");
        if (!Updater.stateVersion().isEmpty()) {
            t.append(" ").append(Updater.stateVersion());
        }
        t.append("... ").append(percent).append("%");
        if (total > 0) {
            t.append("  \u2022  ").append(UpdateLogic.formatBytes(done))
                    .append(" of ").append(UpdateLogic.formatBytes(total));
        }
        if (speed > 0) {
            t.append("  \u2022  ").append(UpdateLogic.formatSpeed(speed));
        }
        setUpdateStatus(t.toString());
        if (updateActionBtn != null && screen.equals("settings")) {
            updateActionBtn.setText("Downloading... " + percent + "%");
            Ui.setPrimaryEnabled(this, updateActionBtn, false);
        }
    }

    private void hideUpdateProgress() {
        if (updateProgressBar != null) {
            updateProgressBar.setVisibility(View.GONE);
        }
    }

    /** Restore live update UI when Settings opens mid-download. */
    private void refreshUpdateUiFromState() {
        if (!screen.equals("settings")) return;
        switch (Updater.state()) {
            case DOWNLOADING:
                showUpdateProgress(Math.max(0, Updater.statePercent()),
                        0, 0, Updater.stateSpeed());
                break;
            case CHECKING:
                setUpdateStatus("Checking for updates...");
                if (updateActionBtn != null) {
                    updateActionBtn.setText("Checking...");
                    Ui.setPrimaryEnabled(this, updateActionBtn, false);
                }
                break;
            case FAILED:
                updateFailed = true;
                if (!Updater.stateMessage().isEmpty()) {
                    setUpdateStatus(Updater.stateMessage());
                }
                refreshUpdateButton();
                break;
            default:
                refreshUpdateButton();
        }
    }

    private void setUpdateStatus(String s) {
        if (updateStatusView != null && screen.equals("settings")) {
            // Locked to one line, measured to fit like oneLine():
            // the font shrinks just enough, never wraps ragged.
            float availDp = getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density - 76;
            Paint paint = new Paint(updateStatusView.getPaint());
            float sp = 13f;
            paint.setTextSize(sp
                    * getResources().getDisplayMetrics().scaledDensity);
            while (sp > 9.5f && paint.measureText(s)
                    > availDp * getResources().getDisplayMetrics().density) {
                sp -= 0.5f;
                paint.setTextSize(sp
                        * getResources().getDisplayMetrics().scaledDensity);
            }
            updateStatusView.setTextSize(sp);
            updateStatusView.setText(s);
        }
    }

    private void refreshUpdateButton() {
        if (updateActionBtn == null || !screen.equals("settings")) return;
        if (Updater.isRunning()) {
            updateActionBtn.setText(Updater.state() == Updater.State.DOWNLOADING
                    ? "Downloading... " + Math.max(0, Updater.statePercent()) + "%"
                    : "Checking...");
            Ui.setPrimaryEnabled(this, updateActionBtn, false);
            return;
        }
        if (readyUpdateFile != null && readyUpdateFile.isFile()) {
            updateActionBtn.setText("Install Update " + readyUpdateName);
        } else if (updateFailed) {
            updateActionBtn.setText("Retry");
        } else {
            updateActionBtn.setText("Check for Updates");
        }
        Ui.setPrimaryEnabled(this, updateActionBtn, true);
    }

    private void onUpdateButton() {
        if (readyUpdateFile != null && readyUpdateFile.isFile()) {
            startInstall();
            return;
        }
        updateFailed = false;
        if (updateActionBtn != null) {
            Ui.setPrimaryEnabled(this, updateActionBtn, false);
            updateActionBtn.setText("Checking...");
        }
        setUpdateStatus("Checking for updates...");
        Updater.checkAndPrepare(this, true, updateCallback());
    }

    /** Verify once more, then hand over to the system installer. */
    private void startInstall() {
        if (readyUpdateFile == null || !readyUpdateFile.isFile()) return;
        int downloaded = Updater.prefs(this).getInt(Updater.KEY_DL_CODE, -1);
        if (downloaded > 0) {
            String problem = Updater.verifyApk(this, readyUpdateFile, downloaded);
            if (problem != null) {
                toast(problem);
                setUpdateStatus(problem);
                return;
            }
        }
        if (!Updater.canInstall(this)) {
            showSafe(dialog()
                    .setTitle("Allow installs from Zyro")
                    .setMessage("Android needs your permission once, so Zyro "
                            + "can install its own update. Turn on "
                            + "\"Allow from this source\" and come back: "
                            + "the install will start by itself. The update "
                            + "is already downloaded, it will not download again.")
                    .setPositiveButton("Open Permission", (d, w) -> {
                        pendingInstallAfterPermission = true;
                        try { startActivity(Updater.installPermissionIntent(this)); }
                        catch (Exception e) {
                            pendingInstallAfterPermission = false;
                            toast("Could not open permission screen");
                        }
                    })
                    .setNegativeButton("Later", null));
            return;
        }
        try {
            startActivity(Updater.installIntent(this, readyUpdateFile));
        } catch (Exception e) {
            toast("Could not start the installer");
        }
    }

    private LinearLayout settingsGroup(LinearLayout col, String title) {
        col.addView(label(title), Ui.withTop(Ui.matchWrap(), this, 18));
        LinearLayout card = Ui.card(this);
        col.addView(card, Ui.withTop(Ui.matchWrap(), this, 8));
        return card;
    }

    private void settingsRow(LinearLayout card, String title, String sub,
                             boolean divider) {
        settingsRow(card, 0, 0, title, sub, divider);
    }

    private void settingsRow(LinearLayout card, int icon, int color,
                             String title, String sub, boolean divider) {
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(Ui.DIVIDER);
            card.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        }
        LinearLayout outer = Ui.row(this);
        outer.setGravity(Gravity.TOP);
        outer.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        if (icon != 0) outer.addView(Ui.iconChip(this, icon, color));
        LinearLayout row = Ui.column(this);
        if (icon == 0) {
            // Clean text-only row: every line locked to one line,
            // font shrinks just enough to fit, never ragged wrap.
            row.addView(oneLine(title, 15f, 12f, Ui.TEXT, true));
            if (sub != null) {
                for (String line : sub.split("\n")) {
                    row.addView(oneLine(line, 13f, 10f, Ui.MUTED, false),
                            Ui.withTop(Ui.matchWrap(), this, 2));
                }
            }
        } else {
            row.addView(Ui.text(this, title, 15, Ui.TEXT, true));
            if (sub != null) {
                row.addView(Ui.text(this, sub, 13, Ui.MUTED, false),
                        Ui.withTop(Ui.matchWrap(), this, 2));
            }
        }
        LinearLayout.LayoutParams rp = Ui.weight1();
        if (icon != 0) rp.leftMargin = Ui.dp(this, 14);
        outer.addView(row, rp);
        card.addView(outer, Ui.matchWrap());
    }

    private void showSettings() {
        screen = "settings";
        LinearLayout col = page("Settings",
                "Appearance, updates, privacy and about.", false);

        // Appearance: System / Light / Dark, applies at once, persists.
        LinearLayout appearance = settingsGroup(col, "Appearance");
        appearance.addView(chipRow(new String[]{"System", "Light", "Dark"},
                Ui.appearance(this), idx -> {
                    Updater.prefs(this).edit().putInt("appearance", idx).apply();
                    Ui.init(this);
                    Ui.applyBarAppearance(this);
                    pendingScrollY = pageScroll == null
                            ? -1 : pageScroll.getScrollY();
                    showSettings();
                }), Ui.matchWrap());
        settingsRow(appearance, "Theme",
                "Follows your phone, or lock Light or Dark.", false);

        // Updates: GitHub Releases, background check, download once.
        LinearLayout updates = settingsGroup(col, "Updates");
        settingsRow(updates, "Current version",
                "Version " + Updater.currentVersionName(this)
                        + " (build " + Updater.currentVersionCode(this) + ")",
                false);
        long last = Updater.prefs(this).getLong(Updater.KEY_LAST_CHECK, 0);
        String lastText = last <= 0 ? "Not checked yet"
                : new SimpleDateFormat("d MMM, h:mm a", Locale.US)
                        .format(new Date(last));
        settingsRow(updates, "Last checked", lastText, true);
        CheckBox auto = check("Check in background automatically",
                Updater.autoCheck(this));
        auto.setOnCheckedChangeListener((v, checked) -> {
            Updater.prefs(this).edit()
                    .putBoolean(Updater.KEY_AUTO, checked).apply();
            Updater.scheduleBackgroundCheck(this);
            toast(checked ? "Background update check on"
                    : "Background update check off");
        });
        updates.addView(auto, Ui.withTop(Ui.matchWrap(), this, 6));
        updateStatusView = oneLine(updateStatusText(), 13f, 10f, Ui.MUTED, false);
        updates.addView(updateStatusView, Ui.withTop(Ui.matchWrap(), this, 8));
        updateProgressBar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        updateProgressBar.setMax(100);
        updateProgressBar.setProgressTintList(
                android.content.res.ColorStateList.valueOf(Ui.PRIMARY_FILL));
        updateProgressBar.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Ui.DIVIDER));
        updateProgressBar.setVisibility(View.GONE);
        updates.addView(updateProgressBar, Ui.withTop(Ui.matchWrap(), this, 10));
        updateActionBtn = Ui.primary(this, "Check for Updates");
        updateActionBtn.setOnClickListener(v -> onUpdateButton());
        updates.addView(updateActionBtn, Ui.withTop(Ui.matchWrap(), this, 12));
        settingsRow(updates, "How updates work",
                "Every 15 minutes. Progress in notification.\n"
                        + "Download once. Internet for updates only.",
                true);
        refreshUpdateButton();
        refreshUpdateUiFromState();

        // Privacy + data
        LinearLayout privacy = settingsGroup(col, "Privacy and data");
        Button policy = Ui.secondary(this, "Privacy Policy");
        policy.setOnClickListener(v -> showPrivacy());
        privacy.addView(policy, Ui.matchWrap());
        int historyCount = HistoryStore.load(this).size();
        settingsRow(privacy, "Saved files",
                "Pictures/ZyroTools \u00b7 Documents/ZyroTools\n"
                        + historyCount + " file(s) in History on this phone.",
                true);
        Button clear = Ui.secondary(this, "Clear History List");
        clear.setOnClickListener(v -> showSafe(dialog()
                .setTitle("Clear History list?")
                .setMessage("The list will be emptied. Your saved files "
                        + "stay on the phone.")
                .setPositiveButton("Clear", (d, w) -> {
                    HistoryStore.clear(this);
                    toast("History cleared");
                    showSettings();
                })
                .setNegativeButton("Cancel", null)));
        privacy.addView(clear, Ui.withTop(Ui.matchWrap(), this, 10));

        // About + share + developer
        LinearLayout about = settingsGroup(col, "About");
        settingsRow(about, Icons.FORM_PASS, Ui.PINK, "Zyro Photo & PDF Tools",
                "Form Pass, photo size, passport photo and PDF tools. "
                        + "Version " + Updater.currentVersionName(this) + ".",
                false);
        Button aboutBtn = Ui.secondary(this, "About");
        aboutBtn.setOnClickListener(v -> showAbout());
        about.addView(aboutBtn, Ui.withTop(Ui.matchWrap(), this, 10));
        Button shareApp = Ui.secondary(this, "Share App");
        shareApp.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT,
                        "Zyro Photo & PDF Tools: exact form photo size with "
                                + "a checker report, passport photo and PDF "
                                + "tools, fully offline.\n"
                                + "https://github.com/" + UpdateLogic.REPO);
                startActivity(Intent.createChooser(i, "Share app"));
            } catch (Exception e) { toast("No app found to share with"); }
        });
        about.addView(shareApp, Ui.withTop(Ui.matchWrap(), this, 10));

        LinearLayout dev = Ui.card(this);
        dev.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView devTitle = styledTitle("Developer : Z.A.K", 21f, 0.08f, true);
        LinearLayout.LayoutParams devLp = Ui.wrapWrap();
        devLp.gravity = Gravity.CENTER_HORIZONTAL;
        dev.addView(devTitle, devLp);
        TextView devSub = Ui.text(this,
                "Made with care for form applicants everywhere.",
                13, Ui.MUTED, false);
        devSub.setGravity(Gravity.CENTER);
        dev.addView(devSub, Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(dev, Ui.withTop(Ui.matchWrap(), this, 16));

        // Surface an already-downloaded update without any download.
        int downloaded = Updater.prefs(this).getInt(Updater.KEY_DL_CODE, -1);
        if (downloaded > Updater.currentVersionCode(this)
                && Updater.downloadedFileValid(this, downloaded)) {
            readyUpdateFile = Updater.updateFile(this, downloaded);
            readyUpdateName = Updater.prefs(this)
                    .getString(Updater.KEY_DL_NAME, "");
            setUpdateStatus("Update " + readyUpdateName
                    + " is already downloaded. Ready to install.");
            refreshUpdateButton();
        }
    }

    private String updateStatusText() {
        if (Updater.state() == Updater.State.DOWNLOADING) {
            return "Downloading update " + Updater.stateVersion() + "... "
                    + Math.max(0, Updater.statePercent()) + "%";
        }
        int downloaded = Updater.prefs(this).getInt(Updater.KEY_DL_CODE, -1);
        if (downloaded > Updater.currentVersionCode(this)) {
            return "Update " + Updater.prefs(this)
                    .getString(Updater.KEY_DL_NAME, "")
                    + " downloaded. Tap Install when ready.";
        }
        return "Tap Check for Updates, or wait for background check.";
    }

    private void showPrivacy() {
        screen = "privacy";
        LinearLayout col = page("Privacy Policy",
                "Plain words. Last updated 27 December 2026.", false);

        String[][] sections = {
            {"Your files stay on your phone",
             "Photos, signatures, CNIC images and PDFs you pick are processed "
                     + "only on this device. Nothing is uploaded, ever. "
                     + "Files the app creates are saved to your storage "
                     + "(Pictures/ZyroTools and Documents/ZyroTools) and "
                     + "stay under your control."},
            {"No account, no tracking",
             "There is no sign-up, login, analytics or tracking. The app "
                     + "does not collect, sell or share personal data."},
            {"Internet: updates only",
             "The app uses the internet only to check and download app "
                     + "updates from GitHub Releases, and only when update "
                     + "checks are on in Settings. GitHub sees a normal "
                     + "download request, like any file download. No photo "
                     + "or document is ever sent."},
            {"Permissions",
             "Install updates: lets Android install a downloaded Zyro "
                     + "update after you tap Install and confirm. "
                     + "Notifications: tells you when an update is ready. "
                     + "Photos and files are accessed only through the "
                     + "system picker, for files you choose yourself."},
            {"History",
             "The History list is stored only on this phone. Clear it any "
                     + "time in Settings. Clearing the list does not delete "
                     + "your saved files."},
            {"Ads and premium",
             "Ads are not active in this build and nothing earns yet. If "
                     + "ads or premium purchases are switched on later, "
                     + "this policy will be updated first and the provider "
                     + "terms will apply to ad data only, never to your files."},
            {"Contact",
             "Privacy questions: contact the developer, Z.A.K, through "
                     + "the app store listing or the GitHub project page."},
        };
        for (String[] s : sections) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, s[0], 16, Ui.TEXT, true));
            card.addView(Ui.text(this, s[1], 14, Ui.MUTED, false),
                    Ui.withTop(Ui.matchWrap(), this, 6));
            col.addView(card, Ui.withTop(Ui.matchWrap(), this, 12));
        }

        LinearLayout dev = Ui.card(this);
        dev.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams devLp = Ui.wrapWrap();
        devLp.gravity = Gravity.CENTER_HORIZONTAL;
        dev.addView(styledTitle("Developer : Z.A.K", 19f, 0.08f, true), devLp);
        col.addView(dev, Ui.withTop(Ui.matchWrap(), this, 16));

        Button back = Ui.secondary(this, "Back to Settings");
        back.setOnClickListener(v -> showSettings());
        col.addView(back, Ui.withTop(Ui.matchWrap(), this, 14));
    }

    // ---------- About (premium, every real feature) ----------

    private void aboutFeature(LinearLayout card, int glyph, int color,
                              String title, String detail, boolean divider) {
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(Ui.DIVIDER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
            lp.topMargin = Ui.dp(this, 12);
            lp.bottomMargin = Ui.dp(this, 12);
            card.addView(line, lp);
        }
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        row.addView(Ui.iconChip(this, glyph, color));
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, title, 16, Ui.TEXT, true));
        texts.addView(Ui.text(this, detail, 13, Ui.MUTED, false),
                Ui.withTop(Ui.matchWrap(), this, 3));
        LinearLayout.LayoutParams tp = Ui.weight1();
        tp.leftMargin = Ui.dp(this, 14);
        row.addView(texts, tp);
        card.addView(row, Ui.matchWrap());
    }

    private void showAbout() {
        screen = "about";
        String version = Updater.currentVersionName(this);
        LinearLayout col = page("About",
                "Everything inside Zyro, in one place.", false);

        // Identity card: liquid logo, ZYRO exact center, version, tagline.
        LinearLayout identity = Ui.card(this);
        identity.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setContentDescription("Zyro logo");
        int logoSize = Ui.dp(this, 88);
        LinearLayout.LayoutParams logoLp =
                new LinearLayout.LayoutParams(logoSize, logoSize);
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        identity.addView(logo, logoLp);
        LinearLayout.LayoutParams zyroLp = Ui.wrapWrap();
        zyroLp.gravity = Gravity.CENTER_HORIZONTAL;
        zyroLp.topMargin = Ui.dp(this, 14);
        identity.addView(styledTitle("ZYRO", 36f, 0.12f, true), zyroLp);
        LinearLayout.LayoutParams nameLp = Ui.wrapWrap();
        nameLp.gravity = Gravity.CENTER_HORIZONTAL;
        nameLp.topMargin = Ui.dp(this, 8);
        identity.addView(styledTitle("Photo & PDF", 27f, 0.02f, false), nameLp);
        TextView ver = Ui.text(this, "Version " + version, 14, Ui.MUTED, true);
        ver.setGravity(Gravity.CENTER);
        identity.addView(ver, Ui.withTop(Ui.matchWrap(), this, 10));
        TextView tagline = Ui.text(this,
                "Other apps shrink photos. Zyro passes forms.",
                15, Ui.TEXT, true);
        tagline.setGravity(Gravity.CENTER);
        identity.addView(tagline, Ui.withTop(Ui.matchWrap(), this, 8));
        TextView intro = Ui.text(this,
                "Exact form photo size with a checker report, passport "
                        + "photo and PDF tools. Fully offline, no account, "
                        + "no watermark.",
                14, Ui.MUTED, false);
        intro.setGravity(Gravity.CENTER);
        identity.addView(intro, Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(identity, Ui.matchWrap());

        // Form Pass: the headline feature, in full.
        LinearLayout formPass = settingsGroup(col, "Form Pass");
        aboutFeature(formPass, Icons.FORM_PASS, Ui.PINK, "Form presets",
                "FPSC, PPSC, NTS, online Passport, IBPS and SBI, SSC, UPSC "
                        + "and Custom. Pick the form and the size, dimensions "
                        + "and format are set for you.", false);
        aboutFeature(formPass, Icons.TARGET, Ui.VIOLET, "Exact size, checked first",
                "Targets the safe middle of the KB range, because a file "
                        + "that is too small can also be rejected.", true);
        aboutFeature(formPass, Icons.CHECK, Ui.ACCENT, "Checker report",
                "Size, dimensions and format checked before you upload, "
                        + "with a clear PASS or CHECK for every item. "
                        + "Background stays your own check.", true);
        aboutFeature(formPass, Icons.PACK, Ui.ORANGE, "Complete Form Pack",
                "Photo, signature and CNIC front, each made to its preset "
                        + "rule, checked, and saved together in one folder, "
                        + "ready to share.", true);

        // Photo and PDF tools.
        LinearLayout tools = settingsGroup(col, "Photo and PDF tools");
        aboutFeature(tools, Icons.PHOTO_SIZE, Ui.ACCENT, "Photo Size Reducer",
                "20, 50, 100 and 200 KB presets plus your own custom size, "
                        + "with quality kept as high as the target allows.",
                false);
        aboutFeature(tools, Icons.PASSPORT, Ui.VIOLET, "Passport Photo",
                "Drag, pinch and zoom crop. Saves a 413 x 531 photo plus a "
                        + "print ready 4 x 6 sheet of 8.", true);
        aboutFeature(tools, Icons.RESIZE, Ui.CYAN, "Resize and Convert",
                "Change dimensions and convert between JPG, PNG and WebP.",
                true);
        aboutFeature(tools, Icons.IMAGE_PDF, Ui.PINK, "Image to PDF",
                "Turn images into a clean PDF in A4, Letter or Fit size, "
                        + "with an optional margin.", true);
        aboutFeature(tools, Icons.PDF_IMAGES, Ui.ORANGE, "PDF to Images",
                "Every PDF page saved as a clear image at 150 or 200 dpi.",
                true);
        aboutFeature(tools, Icons.HISTORY, Ui.VIOLET, "History",
                "Everything you create, ready to open, share or delete.",
                true);
        aboutFeature(tools, Icons.SEARCH, Ui.CYAN, "Search tools",
                "Type on the home screen and the right tool appears at once.",
                true);

        // App experience.
        LinearLayout app = settingsGroup(col, "App experience");
        aboutFeature(app, Icons.APPEARANCE, Ui.VIOLET, "Appearance",
                "System, Light or Dark, in a premium Liquid Glass design. "
                        + "Your choice is remembered.", false);
        aboutFeature(app, Icons.UPDATE, Ui.ACCENT, "In-app updates",
                "New versions arrive from GitHub with a background check. "
                        + "A downloaded update is kept and never downloads "
                        + "again.", true);
        aboutFeature(app, Icons.STAR, Ui.AMBER, "Premium",
                "Honest status: ads and premium payment are not active "
                        + "yet. Every tool is fully usable, nothing is locked.",
                true);

        // Privacy.
        LinearLayout privacy = settingsGroup(col, "Privacy");
        aboutFeature(privacy, Icons.SHIELD, Ui.PINK, "Your files never leave this phone",
                "Photos, signatures, CNIC images and PDFs are processed "
                        + "only on your device. Nothing is uploaded, ever.",
                false);
        aboutFeature(privacy, Icons.CHECK, Ui.VIOLET, "No account, no watermark",
                "No sign-up, no login, no tracking and no watermark on "
                        + "anything you create.", true);
        aboutFeature(privacy, Icons.OFFLINE, Ui.CYAN, "Tools work offline",
                "Internet is used only to check for app updates from "
                        + "GitHub. Every tool works with no connection.", true);

        // Footer.
        LinearLayout footer = Ui.card(this);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams footLp = Ui.wrapWrap();
        footLp.gravity = Gravity.CENTER_HORIZONTAL;
        footer.addView(styledTitle("Developer : Z.A.K", 18f, 0.08f, true),
                footLp);
        TextView footText = Ui.text(this,
                "Made for form applicants.\nZyro Photo & PDF Tools, version "
                        + version + ".",
                13, Ui.MUTED, false);
        footText.setGravity(Gravity.CENTER);
        footText.setLineSpacing(0, 1.3f);
        footer.addView(footText, Ui.withTop(Ui.matchWrap(), this, 8));
        col.addView(footer, Ui.withTop(Ui.matchWrap(), this, 18));

        Button back = Ui.secondary(this, "Back to Settings");
        back.setOnClickListener(v -> showSettings());
        col.addView(back, Ui.withTop(Ui.matchWrap(), this, 14));
    }
}
