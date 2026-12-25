package com.myraa.gk;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;

public class JarvisOrbBridge {

    private final MainActivity act;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private View orb;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private String colorHex = "#3de0f5";

    JarvisOrbBridge(MainActivity act) {
        this.act = act;
    }

    private boolean prefOn() {
        return act.getSharedPreferences("myraa", Context.MODE_PRIVATE).getBoolean("orb_enabled", false);
    }

    private void prefSet(boolean b) {
        act.getSharedPreferences("myraa", Context.MODE_PRIVATE).edit().putBoolean("orb_enabled", b).apply();
    }

    @JavascriptInterface
    public boolean canDrawOverlays() {
        try {
            if (Build.VERSION.SDK_INT >= 23) return Settings.canDrawOverlays(act);
            return true;
        } catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public boolean getEnabled() {
        return prefOn();
    }

    @JavascriptInterface
    public boolean orbRunning() {
        return orb != null;
    }

    @JavascriptInterface
    public void setEnabled(final boolean on) {
        prefSet(on);
        ui.post(new Runnable() {
            @Override public void run() {
                if (on) startOrbNow(); else stopOrbNow();
            }
        });
    }

    @JavascriptInterface
    public void startOrb() {
        prefSet(true);
        ui.post(new Runnable() {
            @Override public void run() { startOrbNow(); }
        });
    }

    @JavascriptInterface
    public void stopOrb() {
        prefSet(false);
        ui.post(new Runnable() {
            @Override public void run() { stopOrbNow(); }
        });
    }

    @JavascriptInterface
    public void setColor(final String hex) {
        if (hex != null && hex.length() > 0) colorHex = hex;
        ui.post(new Runnable() {
            @Override public void run() { paint(); }
        });
    }

    @JavascriptInterface
    public void setSpeaking(final boolean speaking) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    if (orb != null) orb.setAlpha(speaking ? 1f : 0.8f);
                } catch (Exception e) { }
            }
        });
    }

    @JavascriptInterface
    public void openOverlaySettings() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + act.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception e) { }
    }

    private void paint() {
        try {
            if (orb == null) return;
            int c = Color.parseColor(colorHex);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Color.argb(220, Color.red(c), Color.green(c), Color.blue(c)));
            g.setStroke(3, Color.argb(255, 255, 255, 255));
            orb.setBackground(g);
        } catch (Exception e) { }
    }

    private void startOrbNow() {
        if (orb != null) return;
        if (!canDrawOverlays()) return;
        try {
            wm = (WindowManager) act.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;
            orb = new View(act);
            int size = Math.round(56 * act.getResources().getDisplayMetrics().density);
            lp = new WindowManager.LayoutParams(
                    size, size,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = 20;
            lp.y = 300;
            paint();
            orb.setOnTouchListener(new View.OnTouchListener() {
                float dx, dy;
                long downAt;
                @Override public boolean onTouch(View v, MotionEvent e) {
                    switch (e.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            dx = e.getRawX() - lp.x;
                            dy = e.getRawY() - lp.y;
                            downAt = System.currentTimeMillis();
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            lp.x = (int) (e.getRawX() - dx);
                            lp.y = (int) (e.getRawY() - dy);
                            try { wm.updateViewLayout(orb, lp); } catch (Exception ex) { }
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (System.currentTimeMillis() - downAt < 300) {
                                try {
                                    Intent i = new Intent(act, MainActivity.class);
                                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                                    act.startActivity(i);
                                } catch (Exception ex) { }
                            } else if (System.currentTimeMillis() - downAt > 900) {
                                stopOrb();
                            }
                            return true;
                    }
                    return false;
                }
            });
            wm.addView(orb, lp);
        } catch (Exception e) {
            orb = null;
        }
    }

    private void stopOrbNow() {
        try {
            if (orb != null && wm != null) wm.removeView(orb);
        } catch (Exception e) { }
        orb = null;
        wm = null;
    }
}
