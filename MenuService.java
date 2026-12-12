package com.lighttools.buram;

import android.accessibilityservice.AccessibilityService;
import android.content.ContentValues;
import android.graphics.*;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.webkit.*;
import android.widget.*;
import java.io.OutputStream;
import java.util.function.Consumer;

public class MenuService extends AccessibilityService {
    static MenuService self;
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private View current;
    private WebView web;
    private Bitmap screen;
    private long lastDown;

    @Override protected void onServiceConnected() { self = this; wm = getSystemService(WindowManager.class); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { close(); self = null; super.onDestroy(); }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            if (e.getEventTime() - lastDown < 400) { lastDown = 0; openMenu(); }
            else lastDown = e.getEventTime();
        }
        return false;
    }

    void openMenu() {
        close();
        h.postDelayed(() -> capture(b -> { screen = b; showMenu(); }), 350);
    }

    private void capture(Consumer<Bitmap> done) {
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult r) {
                Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                Bitmap copy = hw.copy(Bitmap.Config.ARGB_8888, false);
                r.getHardwareBuffer().close();
                done.accept(copy);
            }
            @Override public void onFailure(int code) { done.accept(null); }
        });
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** Kaca buram: potongan screenshot di belakang view, diperkecil lalu diperbesar, diberi tint. */
    private void frost(View v, float radius, int tint) {
        v.setBackground(new android.graphics.drawable.Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            @Override public void draw(Canvas c) {
                Rect b = getBounds();
                Path path = new Path();
                path.addRoundRect(new RectF(b), dp(radius), dp(radius), Path.Direction.CW);
                c.save();
                c.clipPath(path);
                if (screen != null) {
                    int[] at = new int[2];
                    v.getLocationOnScreen(at);
                    Bitmap small = Bitmap.createScaledBitmap(screen, screen.getWidth() / 12, screen.getHeight() / 12, true);
                    Bitmap tiny = Bitmap.createScaledBitmap(small, screen.getWidth() / 28, screen.getHeight() / 28, true);
                    Bitmap soft = Bitmap.createScaledBitmap(tiny, screen.getWidth() / 6, screen.getHeight() / 6, true);
                    c.drawBitmap(soft, null, new Rect(-at[0], -at[1], screen.getWidth() - at[0], screen.getHeight() - at[1]), p);
                } else c.drawColor(0xEE34464F);
                c.drawColor(tint);
                c.restore();
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter f) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        });
    }

    private TextView button(String text, int size, float radius, int tint, Runnable run) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(size);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        frost(t, radius, tint);
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private WindowManager.LayoutParams params(int w, int hgt, int gravity, int y, boolean typing) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if (!typing) flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, hgt,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.y = y;
        return p;
    }

    private void show(View v, WindowManager.LayoutParams p) { close(); current = v; wm.addView(v, p); }

    void close() {
        if (current != null) wm.removeView(current);
        if (web != null) web.destroy();
        current = null;
        web = null;
    }

    private void showMenu() {
        int pos = getSharedPreferences("c", 0).getInt("pos", 3);
        boolean row = pos < 2;
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        m.setPadding(dp(8), dp(9), dp(row ? 8 : 7), dp(9));
        frost(m, 18, 0x66203038);
        LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(dp(row ? 32 : 59), dp(row ? 59 : 29));
        m.addView(button("✕", 14, 10, 0x40FFFFFF, this::close), x);
        String[][] items = {
                {"GOOGLE AI", "https://www.google.com/search?udm=50"},
                {"GEMINI", "https://gemini.google.com/app"},
                {"CHAT GPT", "https://chatgpt.com/"}};
        for (String[] it : items) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(59), dp(59));
            if (row) lp.leftMargin = dp(6); else lp.topMargin = dp(6);
            m.addView(button(it[0], 7, 12, 0x40FFFFFF, () -> showFrame(it[1])), lp);
        }
        int g = pos == 0 ? Gravity.TOP | Gravity.CENTER_HORIZONTAL
                : pos == 1 ? Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
                : Gravity.TOP | (pos == 2 ? Gravity.LEFT : Gravity.RIGHT);
        show(m, params(-2, -2, g, dp(pos == 0 ? 40 : pos == 1 ? 60 : 103), false));
    }

    private void showFrame(String url) {
        FrameLayout f = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable line = new android.graphics.drawable.GradientDrawable();
        line.setCornerRadius(dp(10));
        line.setStroke(dp(3), 0xB3FFFFFF);
        f.setBackground(line);
        WindowManager.LayoutParams p = params(dp(324), dp(372), Gravity.TOP | Gravity.LEFT, dp(64), false);
        p.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        p.x = (getResources().getDisplayMetrics().widthPixels - p.width) / 2;

        LinearLayout pill = new LinearLayout(this);
        pill.addView(button("✕", 13, 12, 0x40FFFFFF, this::close), dp(29), dp(25));
        pill.addView(button("✓", 15, 12, 0x99222222, () -> {
            int[] at = new int[2];
            f.getLocationOnScreen(at);
            int w = f.getWidth(), ht = f.getHeight();
            close();
            h.postDelayed(() -> capture(b -> {
                if (b != null) screen = b;
                showWindow(url, save(b, new Rect(at[0], at[1], at[0] + w, at[1] + ht)));
            }), 400);
        }), dp(29), dp(25));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(8);
        f.addView(pill, lp);

        // Geser bingkai; tarik pojok kanan bawah untuk ubah ukuran.
        final float[] s = new float[6];
        final boolean[] resize = new boolean[1];
        f.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                s[0] = e.getRawX(); s[1] = e.getRawY(); s[2] = p.x; s[3] = p.y; s[4] = p.width; s[5] = p.height;
                resize[0] = e.getX() > v.getWidth() - dp(48) && e.getY() > v.getHeight() - dp(48);
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                int dx = (int) (e.getRawX() - s[0]), dy = (int) (e.getRawY() - s[1]);
                if (resize[0]) { p.width = Math.max(dp(100), (int) s[4] + dx); p.height = Math.max(dp(80), (int) s[5] + dy); }
                else { p.x = (int) s[2] + dx; p.y = (int) s[3] + dy; }
                wm.updateViewLayout(f, p);
            }
            return true;
        });
        show(f, p);
    }

    private Uri save(Bitmap b, Rect r) {
        if (b == null || !r.intersect(0, 0, b.getWidth(), b.getHeight())) return null;
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Images.Media.DISPLAY_NAME, "potongan_" + System.currentTimeMillis() + ".png");
        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height()).compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Exception e) { return null; }
        return uri;
    }

    private void showWindow(String url, Uri image) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); }
        });
        box.setClipToOutline(true);

        FrameLayout bar = new FrameLayout(this);
        frost(bar, 0, 0x66203038);
        TextView x = new TextView(this);
        x.setText("✕");
        x.setTextColor(Color.WHITE);
        x.setTextSize(16);
        x.setGravity(Gravity.CENTER);
        x.setOnClickListener(v -> close());
        bar.addView(x, new FrameLayout.LayoutParams(dp(40), -1, Gravity.RIGHT));
        box.addView(bar, -1, dp(34));

        WebView w = new WebView(this);
        WebSettings ws = w.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUserAgentString(ws.getUserAgentString().replace("; wv", ""));
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient() {
            // Tombol upload di situs langsung melampirkan potongan layar.
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams fp) {
                cb.onReceiveValue(image == null ? null : new Uri[]{image});
                return true;
            }
        });
        w.loadUrl(url);
        box.addView(w, -1, 0);
        ((LinearLayout.LayoutParams) w.getLayoutParams()).weight = 1;

        show(box, params(dp(282), dp(383), Gravity.CENTER_HORIZONTAL | Gravity.TOP, dp(284), true));
        web = w;
        if (image != null) Toast.makeText(this, "Tekan tombol upload untuk melampirkan potongan", Toast.LENGTH_LONG).show();
    }
}
