package com.myraa.gk;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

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
        return MyraaAccessibilityService.get() != null;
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
}
