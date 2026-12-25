package com.myraa.gk;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.webkit.JavascriptInterface;

public class JarvisSettingsBridge {

    private final MainActivity act;
    private final SharedPreferences sp;

    JarvisSettingsBridge(MainActivity act) {
        this.act = act;
        this.sp = act.getSharedPreferences("myraa", Context.MODE_PRIVATE);
    }

    @JavascriptInterface
    public boolean micGranted() {
        return act.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    @JavascriptInterface
    public void requestMic() {
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                act.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10);
            }
        });
    }

    @JavascriptInterface
    public String getKey() {
        return sp.getString("gemini_key", "");
    }

    @JavascriptInterface
    public void setKey(String k) {
        sp.edit().putString("gemini_key", k == null ? "" : k).apply();
    }

    @JavascriptInterface
    public String getBrain() {
        return sp.getString("brain", "");
    }

    @JavascriptInterface
    public void setBrain(String j) {
        sp.edit().putString("brain", j == null ? "" : j).apply();
    }

    @JavascriptInterface
    public String battery() {
        try {
            android.os.BatteryManager bm = (android.os.BatteryManager)
                    act.getSystemService(Context.BATTERY_SERVICE);
            if (bm == null) return "";
            int p = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            return String.valueOf(p);
        } catch (Exception e) { return ""; }
    }
}
