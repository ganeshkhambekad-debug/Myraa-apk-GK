package com.myraa.gk;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class JarvisControlBridge {

    private final MainActivity act;
    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());

    JarvisControlBridge(MainActivity act, WebView web) {
        this.act = act;
        this.web = web;
    }

    private void reply(final String id, final boolean ok, final String msg) {
        final String js = "window.__jarvisActionResult&&window.__jarvisActionResult("
                + JSONObject.quote(id == null ? "" : id) + ","
                + (ok ? "true" : "false") + ","
                + JSONObject.quote(msg == null ? "" : msg) + ")";
        ui.post(new Runnable() {
            @Override
            public void run() {
                try {
                    web.evaluateJavascript(js, null);
                } catch (Exception e) {
                }
            }
        });
    }

    private void work(final String id, final String kind, final String text,
                      final float a, final float b, final float c, final float d) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                MyraaAccessibilityService s = MyraaAccessibilityService.get();
                if (s == null) {
                    reply(id, false, "Full Power (Accessibility) is not ON.");
                    return;
                }
                try {
                    String r;
                    if ("read".equals(kind)) {
                        r = s.dumpText();
                        reply(id, true, r);
                        return;
                    } else if ("tap".equals(kind)) {
                        r = s.tap(text, a, b);
                    } else if ("type".equals(kind)) {
                        r = s.type(text);
                    } else if ("key".equals(kind)) {
                        r = s.key(text);
                    } else if ("swipe".equals(kind)) {
                        r = s.swipe(text);
                    } else if ("scroll".equals(kind)) {
                        r = s.scrollNode(text);
                    } else if ("double".equals(kind)) {
                        r = s.doubleTap(a, b);
                    } else if ("long".equals(kind)) {
                        r = s.longPress(a, b);
                    } else if ("drag".equals(kind)) {
                        r = s.drag(a, b, c, d);
                    } else if ("app".equals(kind)) {
                        r = s.currentApp();
                        reply(id, true, r);
                        return;
                    } else if ("wait".equals(kind)) {
                        long until = System.currentTimeMillis() + (long) a;
                        String found = null;
                        while (System.currentTimeMillis() < until) {
                            String t = s.dumpText();
                            if (t != null && text != null && t.toLowerCase().contains(text.toLowerCase())) {
                                found = t;
                                break;
                            }
                            try { Thread.sleep(300); } catch (Exception e) { }
                        }
                        if (found != null) reply(id, true, found);
                        else reply(id, false, "Text \"" + text + "\" did not appear.");
                        return;
                    } else {
                        reply(id, false, "That action is not available in this app.");
                        return;
                    }
                    boolean ok = r != null && !r.startsWith("FAIL");
                    reply(id, ok, r == null ? "" : r);
                } catch (Exception e) {
                    reply(id, false, "Error: " + e.getMessage());
                }
            }
        }).start();
    }

    @JavascriptInterface
    public boolean accessibilityGranted() {
        try {
            String enabled = Settings.Secure.getString(act.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            String full = act.getPackageName() + "/" + MyraaAccessibilityService.class.getName();
            String shortName = act.getPackageName() + "/." + MyraaAccessibilityService.class.getSimpleName();
            return enabled.contains(full) || enabled.contains(shortName);
        } catch (Exception e) {
            return false;
        }
    }

    @JavascriptInterface
    public boolean serviceBound() {
        if (MyraaAccessibilityService.get() != null) return true;
        return accessibilityGranted();
    }

    @JavascriptInterface
    public void openControlSettings() {
        ui.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                } catch (Exception e) {
                }
            }
        });
    }

    @JavascriptInterface
    public void readScreen(String id) {
        work(id, "read", "", -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void tap(String id, String text, float x, float y) {
        work(id, "tap", text == null ? "" : text, x, y, -1, -1);
    }

    @JavascriptInterface
    public void type(String id, String text) {
        work(id, "type", text == null ? "" : text, -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void setTextFast(String id, String text) {
        work(id, "type", text == null ? "" : text, -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void key(String id, String name) {
        work(id, "key", name == null ? "" : name, -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void swipe(String id, String direction) {
        work(id, "swipe", direction == null ? "" : direction, -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void scrollNode(String id, String direction) {
        work(id, "scroll", direction == null ? "" : direction, -1, -1, -1, -1);
    }

    @JavascriptInterface
    public void doubleTap(String id, float x, float y) {
        work(id, "double", "", x, y, -1, -1);
    }

    @JavascriptInterface
    public void longPress(String id, float x, float y) {
        work(id, "long", "", x, y, -1, -1);
    }

    @JavascriptInterface
    public void drag(String id, float x1, float y1, float x2, float y2) {
        work(id, "drag", "", x1, y1, x2, y2);
    }

    @JavascriptInterface
    public void waitForText(String id, String text, float timeoutMs) {
        work(id, "wait", text == null ? "" : text, timeoutMs, -1, -1, -1);
    }

    @JavascriptInterface
    public void currentApp(String id) {
        work(id, "app", "", -1, -1, -1, -1);
    }

    /* ---------- screenshot / vision ---------- */

    private String bmpToJpeg(Bitmap src, int maxW, int q) {
        try {
            int w = src.getWidth(), h = src.getHeight();
            float sc = Math.min(1f, maxW / (float) w);
            Bitmap b = sc < 1f ? Bitmap.createScaledBitmap(src, Math.round(w * sc), Math.round(h * sc), true) : src;
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, q, bo);
            return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) { return ""; }
    }

    private Bitmap withGrid(Bitmap src) {
        Bitmap b = src.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        p.setColor(0x8000E5FF);
        p.setStrokeWidth(Math.max(2, b.getWidth() / 400f));
        p.setAntiAlias(true);
        Paint tp = new Paint();
        tp.setColor(0xFFFFFFFF);
        tp.setTextSize(b.getWidth() * 0.030f);
        tp.setAntiAlias(true);
        for (int i = 1; i < 10; i++) {
            float x = b.getWidth() * i / 10f, y = b.getHeight() * i / 10f;
            c.drawLine(x, 0, x, b.getHeight(), p);
            c.drawLine(0, y, b.getWidth(), y, p);
            c.drawText(String.valueOf(i * 10), x + 4, tp.getTextSize(), tp);
            c.drawText(String.valueOf(i * 10), 4, y - 4, tp);
        }
        return b;
    }

    @JavascriptInterface
    public void seeShot(final String id) {
        final MyraaAccessibilityService s = MyraaAccessibilityService.get();
        if (s == null) { reply(id, false, "Full Power (Accessibility) is not ON."); return; }
        s.takeShot(new MyraaAccessibilityService.ShotCb() {
            @Override public void onShot(Bitmap b) {
                if (b == null) { reply(id, false, "Screenshot nahi li ja saki."); return; }
                String j = bmpToJpeg(b, 900, 62);
                if (j.length() == 0) { reply(id, false, "Screenshot encode nahi hua."); return; }
                reply(id, true, j);
            }
        });
    }

    @JavascriptInterface
    public void visionShot(final String id) {
        final MyraaAccessibilityService s = MyraaAccessibilityService.get();
        if (s == null) { reply(id, false, "Full Power (Accessibility) is not ON."); return; }
        s.takeShot(new MyraaAccessibilityService.ShotCb() {
            @Override public void onShot(Bitmap b) {
                if (b == null) { reply(id, false, "Screenshot nahi li ja saki."); return; }
                String j = bmpToJpeg(withGrid(b), 900, 62);
                if (j.length() == 0) { reply(id, false, "Screenshot encode nahi hua."); return; }
                reply(id, true, j);
            }
        });
    }

    private String savePng(Bitmap b) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, "Myraa_" + System.currentTimeMillis() + ".png");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Myraa");
                Uri u = act.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) return null;
                OutputStream os = act.getContentResolver().openOutputStream(u);
                if (os == null) return null;
                b.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                return "Pictures/Myraa";
            }
        } catch (Exception e) { }
        return null;
    }

    @JavascriptInterface
    public void takeScreenshot(final String id) {
        final MyraaAccessibilityService s = MyraaAccessibilityService.get();
        if (s == null) { reply(id, false, "Full Power (Accessibility) is not ON."); return; }
        s.takeShot(new MyraaAccessibilityService.ShotCb() {
            @Override public void onShot(Bitmap b) {
                if (b == null) { reply(id, false, "Screenshot nahi li ja saki."); return; }
                String p = savePng(b);
                if (p == null) reply(id, false, "Screenshot save nahi hua.");
                else reply(id, true, "Screenshot saved: " + p);
            }
        });
    }

    /* ---------- lock / unlock ---------- */

    @JavascriptInterface
    public String lockScreen() {
        final MyraaAccessibilityService s = MyraaAccessibilityService.get();
        if (s == null) return "NONE";
        final String[] out = {"NONE"};
        final CountDownLatch l = new CountDownLatch(1);
        ui.post(new Runnable() {
            @Override public void run() {
                try { out[0] = s.lockScreen(); } catch (Exception e) { }
                l.countDown();
            }
        });
        try { l.await(3, TimeUnit.SECONDS); } catch (Exception e) { }
        return out[0];
    }

    @JavascriptInterface
    public String unlockScreen() {
        final MyraaAccessibilityService s = MyraaAccessibilityService.get();
        if (s == null) return "NONE";
        final String[] out = {"NONE"};
        final CountDownLatch l = new CountDownLatch(1);
        ui.post(new Runnable() {
            @Override public void run() {
                try { out[0] = s.unlockScreen(); } catch (Exception e) { }
                l.countDown();
            }
        });
        try { l.await(3, TimeUnit.SECONDS); } catch (Exception e) { }
        return out[0];
    }

    /* ---------- pinch / point ---------- */

    @JavascriptInterface
    public void pinch(final String id, final float x, final float y, final boolean zoomIn) {
        new Thread(new Runnable() {
            @Override public void run() {
                MyraaAccessibilityService s = MyraaAccessibilityService.get();
                if (s == null) { reply(id, false, "Full Power (Accessibility) is not ON."); return; }
                String r = s.pinch(x, y, zoomIn);
                reply(id, !r.startsWith("FAIL"), r);
            }
        }).start();
    }

    @JavascriptInterface
    public void point(final String id, final String text, final float x, final float y) {
        reply(id, true, "Pointed at " + Math.round(x) + "," + Math.round(y));
    }

    @JavascriptInterface
    public void hold(final String id, final String text, final long ms) {
        new Thread(new Runnable() {
            @Override public void run() {
                MyraaAccessibilityService s = MyraaAccessibilityService.get();
                if (s == null) { reply(id, false, "Full Power (Accessibility) is not ON."); return; }
                String r = s.holdText(text, ms);
                try { Thread.sleep(Math.min(ms, 15000) + 200); } catch (Exception e) { }
                reply(id, !r.startsWith("FAIL"), r);
            }
        }).start();
    }
}
