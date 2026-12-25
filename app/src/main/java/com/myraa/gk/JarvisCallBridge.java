package com.myraa.gk;

import android.Manifest;
import android.content.pm.PackageManager;
import android.webkit.JavascriptInterface;

public class JarvisCallBridge {

    private final MainActivity act;

    JarvisCallBridge(MainActivity act) {
        this.act = act;
    }

    @JavascriptInterface
    public String status() {
        boolean ok = act.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED
                && act.checkSelfPermission(Manifest.permission.READ_CALL_LOG)
                == PackageManager.PERMISSION_GRANTED
                && act.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
        return ok ? "granted" : "notgranted";
    }

    @JavascriptInterface
    public void request() {
        act.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                act.requestPermissions(new String[]{
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG,
                        Manifest.permission.READ_CONTACTS
                }, MainActivity.REQ_CALL);
            }
        });
    }
}
