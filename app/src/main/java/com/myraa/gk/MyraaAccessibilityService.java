package com.myraa.gk;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public class MyraaAccessibilityService extends AccessibilityService {

    private static MyraaAccessibilityService inst;

    public static MyraaAccessibilityService get() {
        return inst;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        inst = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        inst = null;
        return super.onUnbind(intent);
    }

    /* ---------- screen text ---------- */

    public String dumpText() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "";
        StringBuilder sb = new StringBuilder();
        walk(root, sb, 0);
        return sb.toString().trim();
    }

    private boolean clickableUp(AccessibilityNodeInfo n) {
        if (n == null) return false;
        if (n.isClickable()) return true;
        AccessibilityNodeInfo p = n.getParent();
        int up = 0;
        while (p != null && up < 4) {
            if (p.isClickable()) return true;
            p = p.getParent();
            up++;
        }
        return false;
    }

    private void walk(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (n == null || depth > 40) return;
        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        String txt = null;
        if (t != null && t.length() > 0) txt = String.valueOf(t);
        else if (d != null && d.length() > 0) txt = String.valueOf(d);
        if (txt != null) {
            txt = txt.replace("\n", " ").trim();
            if (txt.length() > 0) {
                sb.append(txt);
                if (clickableUp(n)) sb.append(" [tap]");
                sb.append('\n');
            }
        }
        int c = n.getChildCount();
        for (int i = 0; i < c; i++) {
            walk(n.getChild(i), sb, depth + 1);
        }
    }

    public String currentApp() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return "";
        return String.valueOf(root.getPackageName());
    }

    /* ---------- finding nodes ---------- */

    public AccessibilityNodeInfo findText(String query) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || query == null || query.trim().length() == 0) return null;
        return findIn(root, query.trim().toLowerCase(), 0);
    }

    private AccessibilityNodeInfo findIn(AccessibilityNodeInfo n, String q, int depth) {
        if (n == null || depth > 40) return null;
        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        String txt = t == null ? "" : String.valueOf(t).toLowerCase();
        String desc = d == null ? "" : String.valueOf(d).toLowerCase();
        if (txt.contains(q) || desc.contains(q)) return n;
        int c = n.getChildCount();
        for (int i = 0; i < c; i++) {
            AccessibilityNodeInfo r = findIn(n.getChild(i), q, depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    /* ---------- gestures ---------- */

    private boolean tapAt(float x, float y) {
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, 70));
        return dispatchGesture(b.build(), null, null);
    }

    private boolean swipeAt(float x1, float y1, float x2, float y2, long ms) {
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, ms));
        return dispatchGesture(b.build(), null, null);
    }

    public String tap(String text, float xp, float yp) {
        if (text != null && text.trim().length() > 0) {
            AccessibilityNodeInfo node = findText(text);
            if (node != null) {
                AccessibilityNodeInfo c = node;
                while (c != null && !c.isClickable()) c = c.getParent();
                boolean ok = false;
                if (c != null) ok = c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (!ok) {
                    Rect r = new Rect();
                    node.getBoundsInScreen(r);
                    if (r.width() > 0 && r.height() > 0) ok = tapAt(r.centerX(), r.centerY());
                }
                if (ok) return "Tapped \"" + text + "\"";
                return "FAIL: could not tap \"" + text + "\"";
            }
            if (xp < 0 || yp < 0) return "FAIL: \"" + text + "\" is not on the screen";
        }
        if (xp >= 0 && yp >= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            boolean ok = tapAt(dm.widthPixels * xp / 100f, dm.heightPixels * yp / 100f);
            return ok ? ("Tapped at " + Math.round(xp) + "," + Math.round(yp)) : "FAIL: tap gesture was rejected";
        }
        return "FAIL: nothing to tap";
    }

    public String doubleTap(float xp, float yp) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float x = dm.widthPixels * xp / 100f, y = dm.heightPixels * yp / 100f;
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, 40));
        b.addStroke(new GestureDescription.StrokeDescription(p, 120, 40));
        return dispatchGesture(b.build(), null, null) ? "Double tapped" : "FAIL: gesture rejected";
    }

    public String longPress(float xp, float yp) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return swipeAt(dm.widthPixels * xp / 100f, dm.heightPixels * yp / 100f,
                dm.widthPixels * xp / 100f, dm.heightPixels * yp / 100f, 800)
                ? "Long pressed" : "FAIL: gesture rejected";
    }

    public String drag(float x1, float y1, float x2, float y2) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        boolean ok = swipeAt(dm.widthPixels * x1 / 100f, dm.heightPixels * y1 / 100f,
                dm.widthPixels * x2 / 100f, dm.heightPixels * y2 / 100f, 400);
        return ok ? "Dragged" : "FAIL: gesture rejected";
    }

    public String swipe(String direction) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float w = dm.widthPixels, h = dm.heightPixels;
        String d = direction == null ? "down" : direction.toLowerCase();
        boolean ok;
        if (d.contains("up") || d.contains("back")) ok = swipeAt(w * 0.5f, h * 0.70f, w * 0.5f, h * 0.30f, 250);
        else ok = swipeAt(w * 0.5f, h * 0.30f, w * 0.5f, h * 0.70f, 250);
        return ok ? ("Swiped " + d) : "FAIL: gesture rejected";
    }

    public String scrollNode(String direction) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        AccessibilityNodeInfo s = findScrollable(root, 0);
        if (s == null) return swipe(direction);
        boolean back = direction != null && (direction.toLowerCase().contains("up") || direction.toLowerCase().contains("back"));
        boolean ok = s.performAction(back ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        return ok ? "Scrolled" : "FAIL: could not scroll";
    }

    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 40) return null;
        if (n.isScrollable()) return n;
        int c = n.getChildCount();
        for (int i = 0; i < c; i++) {
            AccessibilityNodeInfo r = findScrollable(n.getChild(i), depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    private AccessibilityNodeInfo findEditable(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 40) return null;
        if (n.isEditable()) return n;
        int c = n.getChildCount();
        for (int i = 0; i < c; i++) {
            AccessibilityNodeInfo r = findEditable(n.getChild(i), depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    public String type(String text) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "FAIL: no screen is open";
        AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f == null || !f.isEditable()) {
            AccessibilityNodeInfo e = findEditable(root, 0);
            if (e != null) f = e;
        }
        if (f == null) return "FAIL: no text field is focused";
        if (!f.isEditable()) {
            AccessibilityNodeInfo p = f;
            while (p != null && !p.isEditable()) p = p.getParent();
            if (p != null) f = p;
        }
        android.os.Bundle b = new android.os.Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        boolean ok = f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
        return ok ? "Typed" : "FAIL: could not type into the field";
    }

    public String key(String name) {
        String k = name == null ? "" : name.toLowerCase();
        if (k.contains("back")) return performGlobalAction(GLOBAL_ACTION_BACK) ? "Pressed back" : "FAIL";
        if (k.contains("home")) return performGlobalAction(GLOBAL_ACTION_HOME) ? "Pressed home" : "FAIL";
        if (k.contains("recent")) return performGlobalAction(GLOBAL_ACTION_RECENTS) ? "Pressed recents" : "FAIL";
        if (k.contains("enter") || k.contains("search") || k.contains("go")) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            AccessibilityNodeInfo f = root == null ? null : root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (f == null) f = findEditable(root, 0);
            if (f != null) {
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        if (f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId())) return "Pressed enter";
                    } catch (Exception e) { }
                }
                if (f.isClickable() && f.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "Pressed enter";
                AccessibilityNodeInfo p = f;
                while (p != null && !p.isClickable()) p = p.getParent();
                if (p != null && p != f && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "Pressed enter";
            }
            return "FAIL: could not press enter";
        }
        return "FAIL: unknown key " + name;
    }

    /* ---------- screenshot (Android 11+) ---------- */

    public interface ShotCb {
        void onShot(Bitmap b);
    }

    public void takeShot(final ShotCb cb) {
        if (Build.VERSION.SDK_INT < 30) {
            cb.onShot(null);
            return;
        }
        try {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                    new TakeScreenshotCallback() {
                        @Override
                        public void onSuccess(ScreenshotResult result) {
                            Bitmap copy = null;
                            try {
                                android.hardware.HardwareBuffer hb = result.getHardwareBuffer();
                                Bitmap b = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                                if (b != null) copy = b.copy(Bitmap.Config.ARGB_8888, false);
                                hb.close();
                            } catch (Exception e) { }
                            cb.onShot(copy);
                        }

                        @Override
                        public void onFailure(int errorCode) {
                            cb.onShot(null);
                        }
                    });
        } catch (Exception e) {
            cb.onShot(null);
        }
    }

    /* ---------- lock / unlock ---------- */

    public String lockScreen() {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ? "Locked" : "FAIL: could not lock";
            }
            return "FAIL: locking needs Android 9+";
        } catch (Exception e) {
            return "FAIL: " + e.getMessage();
        }
    }

    public String unlockScreen() {
        try {
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km == null) return "FAIL: keyguard not available";
            if (!km.isKeyguardLocked()) return "UNLOCKED";
            if (km.isKeyguardSecure()) return "SECURE";
            DisplayMetrics dm = getResources().getDisplayMetrics();
            swipeAt(dm.widthPixels * 0.5f, dm.heightPixels * 0.85f,
                    dm.widthPixels * 0.5f, dm.heightPixels * 0.35f, 250);
            return "DISMISSED";
        } catch (Exception e) {
            return "FAIL: " + e.getMessage();
        }
    }

    /* ---------- pinch ---------- */

    public String pinch(float xp, float yp, boolean zoomIn) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float x = dm.widthPixels * xp / 100f, y = dm.heightPixels * yp / 100f;
        float d1 = zoomIn ? 90 : 280, d2 = zoomIn ? 280 : 90;
        Path p1 = new Path();
        p1.moveTo(x - d1, y);
        p1.lineTo(x - d2, y);
        Path p2 = new Path();
        p2.moveTo(x + d1, y);
        p2.lineTo(x + d2, y);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p1, 0, 300));
        b.addStroke(new GestureDescription.StrokeDescription(p2, 0, 300));
        return dispatchGesture(b.build(), null, null) ? "Pinched" : "FAIL: gesture rejected";
    }

    public String holdAt(float xp, float yp, long ms) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float x = dm.widthPixels * xp / 100f, y = dm.heightPixels * yp / 100f;
        Path p = new Path();
        p.moveTo(x, y);
        long dur = Math.max(200, Math.min(ms, 15000));
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, dur));
        return dispatchGesture(b.build(), null, null) ? ("Held for " + dur + "ms") : "FAIL: gesture rejected";
    }

    public String holdText(String text, long ms) {
        AccessibilityNodeInfo node = findText(text);
        if (node == null) return "FAIL: \"" + text + "\" not found on screen";
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.width() <= 0) return "FAIL: no bounds for \"" + text + "\"";
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float xp = r.centerX() * 100f / dm.widthPixels;
        float yp = r.centerY() * 100f / dm.heightPixels;
        return holdAt(xp, yp, ms);
    }
}
