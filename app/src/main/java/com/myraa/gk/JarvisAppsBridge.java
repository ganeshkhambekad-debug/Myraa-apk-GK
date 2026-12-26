package com.myraa.gk;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.util.List;

public class JarvisAppsBridge {

    private final MainActivity act;
    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());

    JarvisAppsBridge(MainActivity act, WebView web) {
        this.act = act;
        this.web = web;
    }

    private void reply(final String id, final boolean ok, final String msg) {
        final String js = "window.__jarvisActionResult&&window.__jarvisActionResult("
                + JSONObject.quote(id == null ? "" : id) + ","
                + (ok ? "true" : "false") + ","
                + JSONObject.quote(msg == null ? "" : msg) + ")";
        ui.post(new Runnable() {
            @Override public void run() {
                try { web.evaluateJavascript(js, null); } catch (Exception e) { }
            }
        });
    }

    @JavascriptInterface
    public void openUrl(final String id, final String url) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "Opened " + url);
                } catch (Exception e) {
                    reply(id, false, "Could not open the link: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void openApp(final String id, final String name) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    String q = name == null ? "" : name.trim().toLowerCase();
                    if (q.endsWith(" app")) q = q.substring(0, q.length() - 4).trim();
                    if (q.endsWith(" kholo")) q = q.substring(0, q.length() - 6).trim();
                    Intent main = new Intent(Intent.ACTION_MAIN);
                    main.addCategory(Intent.CATEGORY_LAUNCHER);
                    List<ResolveInfo> list = act.getPackageManager().queryIntentActivities(main, 0);
                    String bestPkg = null, bestLabel = null;
                    for (ResolveInfo ri : list) {
                        CharSequence lab = ri.loadLabel(act.getPackageManager());
                        String l = lab == null ? "" : lab.toString().toLowerCase();
                        String pkg = ri.activityInfo.packageName == null ? "" : ri.activityInfo.packageName.toLowerCase();
                        if (l.equals(q) || pkg.equals(q)) { bestPkg = ri.activityInfo.packageName; bestLabel = lab.toString(); break; }
                        if (bestPkg == null && q.length() > 1 && (l.contains(q) || q.contains(l) || pkg.contains(q))) {
                            bestPkg = ri.activityInfo.packageName; bestLabel = lab.toString();
                        }
                    }
                    if (bestPkg == null) {
                        reply(id, false, "No app named \"" + name + "\" is installed.");
                        return;
                    }
                    Intent i = act.getPackageManager().getLaunchIntentForPackage(bestPkg);
                    if (i == null) { reply(id, false, "Could not open " + name + "."); return; }
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "Opened " + bestLabel);
                } catch (Exception e) {
                    reply(id, false, "Could not open the app: " + e.getMessage());
                }
            }
        });
    }
}
