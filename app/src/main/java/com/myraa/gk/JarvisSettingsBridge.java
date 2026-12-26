package com.myraa.gk;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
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
    public void request(String which) {
        final String[] p;
        String w = which == null ? "" : which.toLowerCase();
        if (w.equals("mic")) p = new String[]{Manifest.permission.RECORD_AUDIO};
        else if (w.equals("sms")) p = new String[]{Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS};
        else if (w.equals("contacts")) p = new String[]{Manifest.permission.READ_CONTACTS};
        else if (w.equals("phone")) p = new String[]{Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.CALL_PHONE};
        else if (w.equals("camera")) p = new String[]{Manifest.permission.CAMERA};
        else if (w.equals("location")) p = new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
        else if (w.equals("files")) p = new String[]{Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE};
        else if (w.equals("notifications")) p = new String[]{Manifest.permission.POST_NOTIFICATIONS};
        else if (w.equals("bluetooth")) p = new String[]{Manifest.permission.BLUETOOTH_CONNECT};
        else return;
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                act.requestPermissions(p, 30);
            }
        });
    }

    @JavascriptInterface
    public void openPermissions() {
        act.openPermissionScreenFromJs();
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
