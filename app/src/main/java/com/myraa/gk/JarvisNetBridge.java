package com.myraa.gk;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class JarvisNetBridge {

    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());

    JarvisNetBridge(WebView web) {
        this.web = web;
    }

    @JavascriptInterface
    public void fetchText(final String id, final String url) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                String b64 = "";
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(12000);
                    c.setReadTimeout(12000);
                    c.setRequestProperty("User-Agent", "MyraaApp");
                    int code = c.getResponseCode();
                    if (code >= 200 && code < 300) {
                        InputStream is = c.getInputStream();
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                        is.close();
                        b64 = Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
                        ok = true;
                    }
                    c.disconnect();
                } catch (Exception e) { ok = false; }
                final boolean fok = ok;
                final String fb64 = b64;
                ui.post(new Runnable() {
                    @Override public void run() {
                        try {
                            String js = "window.__jarvisNetResult&&window.__jarvisNetResult("
                                    + JSONObject.quote(id == null ? "" : id) + ","
                                    + (fok ? "true" : "false") + ","
                                    + JSONObject.quote(fb64) + ")";
                            web.evaluateJavascript(js, null);
                        } catch (Exception e) { }
                    }
                });
            }
        }).start();
    }
}
