package com.myraa.gk;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_MIC_START = 10;
    private static final int REQ_MIC_WEB = 11;
    static final int REQ_CALL = 12;
    private static final int REQ_PERMS = 20;
    private static final int REQ_ROLE = 21;
    private static final int REQ_FILE = 22;
    private android.webkit.ValueCallback<Uri[]> fileCallback = null;

    private WebView web;
    private ScrollView permScreen;
    private LinearLayout permBox;
    private String pendingKey = null;

    private static class Item {
        String key, title, desc, btn;
        String[] perms;
        String special;

        Item(String key, String title, String desc, String btn, String[] perms, String special) {
            this.key = key; this.title = title; this.desc = desc; this.btn = btn;
            this.perms = perms; this.special = special;
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new JarvisControlBridge(this, web), "JarvisControl");
        web.addJavascriptInterface(new JarvisCallBridge(this), "JarvisCall");
        web.addJavascriptInterface(new JarvisSettingsBridge(this), "JarvisSettings");
        web.addJavascriptInterface(new JarvisNetBridge(web), "JarvisNet");
        web.addJavascriptInterface(new JarvisAppsBridge(this, web), "JarvisApps");
        web.addJavascriptInterface(new JarvisDeviceBridge(this, web), "JarvisDevice");
        web.addJavascriptInterface(new JarvisOrbBridge(this), "JarvisOrb");
        web.addJavascriptInterface(new JarvisSongCmdBridge(this, web), "JarvisSongCmd");
        web.addJavascriptInterface(new JarvisSessionBridge(this), "JarvisSession");

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                                != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                                    REQ_MIC_WEB);
                        }
                        request.grant(request.getResources());
                    }
                });
            }

            @Override
            public boolean onShowFileChooser(WebView wv,
                                             android.webkit.ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    Intent i = params.createIntent();
                    startActivityForResult(i, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
            }
        });

        setupCallListener();
        web.loadUrl("file:///android_asset/index.html");

        maybeShowPermissionScreen();
    }

    /* Permission screen: pehli baar hi (aur sirf tab jab kuch permission baaki ho).
       Saari permissions ho gayi hain to kabhi nahi aata. */
    private boolean allPermsGranted() {
        List<Item> items = permItems();
        for (Item it : items) {
            if (!isGranted(it)) return false;
        }
        return true;
    }

    private boolean permShownBefore() {
        return getSharedPreferences("myraa", MODE_PRIVATE).getBoolean("perm_shown", false);
    }

    private void markPermShown() {
        getSharedPreferences("myraa", MODE_PRIVATE).edit().putBoolean("perm_shown", true).apply();
    }

    private void maybeShowPermissionScreen() {
        try {
            if (allPermsGranted()) { markPermShown(); return; }
            if (permShownBefore()) return;
            markPermShown();
            showPermissionScreen();
        } catch (Exception e) { }
    }

    public void openPermissionScreenFromJs() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                showPermissionScreen();
            }
        });
    }

    /* ================= permission setup screen ================= */

    private void showPermissionScreen() {
        if (permScreen != null) return;
        permScreen = new ScrollView(this);
        permScreen.setBackgroundColor(0xFF05090D);
        permScreen.setFillViewport(true);
        permBox = new LinearLayout(this);
        permBox.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        permBox.setPadding(pad, pad, pad, pad);
        permScreen.addView(permBox);
        addContentView(permScreen, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        refreshPermScreen();
    }

    private void hidePermissionScreen() {
        if (permScreen != null) {
            try {
                android.view.ViewGroup parent = (android.view.ViewGroup) permScreen.getParent();
                if (parent != null) parent.removeView(permScreen);
            } catch (Exception e) { }
            permScreen = null;
            permBox = null;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private List<Item> permItems() {
        List<Item> l = new ArrayList<>();
        l.add(new Item("acc", "Accessibility service",
                "Taaki wo apps khol sake, tap kar sake aur screen padh sake. List me \"Myraa Full Power\" ON karo.",
                "OPEN", null, "acc"));
        l.add(new Item("notif", "Notification access",
                "WhatsApp messages padhne aur kaun call kar raha hai ye jaanne ke liye. List me \"Myraa\" ON karo.",
                "OPEN", null, "notif"));
        l.add(new Item("assist", "Default assistant",
                "Power button long-press ya corner se swipe karke use bulao, lock screen par bhi.",
                "CHOOSE", null, "assist"));
        l.add(new Item("overlay", "Dusre apps ke upar dikhna",
                "Taaki uska orb tum jo bhi kar rahe ho uske upar tair sake.",
                "ALLOW", null, "overlay"));
        l.add(new Item("battery", "Optimisation band",
                "Zaroori hai. Iske bina phone background me use band kar deta hai aur wo chup ho jaati hai.",
                "ALLOW", null, "battery"));
        l.add(new Item("bluetooth", "Bluetooth",
                "Taaki uski awaaz tumhare earbuds ya speaker par aaye.",
                "ALLOW", new String[]{Manifest.permission.BLUETOOTH_CONNECT}, "bt"));
        l.add(new Item("callhandle", "Call uthana aur sambhalna",
                "Taaki wo bata sake kaun call kar raha hai aur call utha ya kaat sake.",
                "ALLOW", new String[]{Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG}, ""));
        l.add(new Item("files", "Gallery aur files",
                "Taaki wo koi photo ya file dhoondh kar bhej sake.",
                "ALLOW", new String[]{Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE}, ""));
        l.add(new Item("location", "Location",
                "Mausam, raasta, aur tum kahan ho.",
                "ALLOW", new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, ""));
        l.add(new Item("sms", "SMS",
                "Taaki wo text message bhej sake.",
                "ALLOW", new String[]{Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS}, ""));
        l.add(new Item("contacts", "Contacts",
                "Taaki sirf naam kaafi ho, number wo khud dhoondh legi.",
                "ALLOW", new String[]{Manifest.permission.READ_CONTACTS}, ""));
        l.add(new Item("phone", "Phone calls",
                "Taaki wo tumhare liye call laga sake.",
                "ALLOW", new String[]{Manifest.permission.CALL_PHONE}, ""));
        l.add(new Item("camera", "Camera",
                "Taaki wo photo le sake ya jo tum phone se dikhao wo dekh sake.",
                "ALLOW", new String[]{Manifest.permission.CAMERA}, ""));
        l.add(new Item("notifs", "Notifications",
                "Myraa ki apni notification, jo use background me chalu rakhti hai.",
                "ALLOW", new String[]{Manifest.permission.POST_NOTIFICATIONS}, ""));
        l.add(new Item("mic", "Microphone",
                "Taaki tum Myraa se baat kar sako. Zaroori hai.",
                "ALLOW", new String[]{Manifest.permission.RECORD_AUDIO}, ""));
        return l;
    }

    private boolean isGranted(Item it) {
        if (it.perms != null) {
            for (String p : it.perms) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
            }
            return true;
        }
        if ("acc".equals(it.special)) return isAccessibilityOn();
        if ("notif".equals(it.special)) return isNotifListenerOn();
        if ("assist".equals(it.special)) return isDefaultAssistant();
        if ("overlay".equals(it.special)) return Settings.canDrawOverlays(this);
        if ("battery".equals(it.special)) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        }
        return true;
    }

    private boolean isAccessibilityOn() {
        try {
            String e = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (e == null) return false;
            return e.contains(getPackageName() + "/" + MyraaAccessibilityService.class.getName())
                    || e.contains(getPackageName() + "/." + MyraaAccessibilityService.class.getSimpleName());
        } catch (Exception ex) { return false; }
    }

    private boolean isNotifListenerOn() {
        try {
            String e = Settings.Secure.getString(getContentResolver(),
                    "enabled_notification_listeners");
            return e != null && e.contains(getPackageName());
        } catch (Exception ex) { return false; }
    }

    private boolean isDefaultAssistant() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
                return rm != null && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT);
            }
        } catch (Exception ex) { }
        return false;
    }

    private void refreshPermScreen() {
        if (permBox == null) return;
        permBox.removeAllViews();
        List<Item> items = permItems();
        int done = 0;
        for (Item it : items) if (isGranted(it)) done++;

        TextView h = new TextView(this);
        h.setText("Myraa permissions  (" + done + "/" + items.size() + ")");
        h.setTextColor(0xFFD7F6FB);
        h.setTextSize(20);
        h.setPadding(0, 0, 0, dp(4));
        permBox.addView(h);

        TextView sub = new TextView(this);
        sub.setText("Sab allow karo taaki Myraa poori tarah kaam kar sake. Baad me bhi kar sakte ho.");
        sub.setTextColor(0xFF8FB6BF);
        sub.setTextSize(13);
        sub.setPadding(0, 0, 0, dp(10));
        permBox.addView(sub);

        for (final Item it : items) {
            boolean ok = isGranted(it);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackgroundColor(0xFF0B1A22);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView t = new TextView(this);
            t.setText(it.title + (ok ? "  ✓" : ""));
            t.setTextColor(ok ? 0xFF4BE3A0 : 0xFFD7F6FB);
            t.setTextSize(15);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(t);

            Button b = new Button(this);
            b.setText(ok ? "DONE" : it.btn);
            b.setEnabled(!ok);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { doPermAction(it); }
            });
            top.addView(b);

            row.addView(top);

            TextView d = new TextView(this);
            d.setText(it.desc);
            d.setTextColor(0xFF8FB6BF);
            d.setTextSize(12);
            d.setPadding(0, dp(4), 0, 0);
            row.addView(d);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            permBox.addView(row, lp);
        }

        Button close = new Button(this);
        close.setText(done == items.size() ? "START MYRAA" : "CLOSE (baad me allow karunga)");
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hidePermissionScreen(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(14);
        permBox.addView(close, clp);
    }

    private void doPermAction(Item it) {
        try {
            if (it.perms != null) {
                pendingKey = it.key;
                requestPermissions(it.perms, REQ_PERMS);
                return;
            }
            if ("acc".equals(it.special)) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } else if ("notif".equals(it.special)) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } else if ("assist".equals(it.special)) {
                if (Build.VERSION.SDK_INT >= 29) {
                    RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
                    if (rm != null) {
                        Intent i = rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT);
                        startActivityForResult(i, REQ_ROLE);
                    }
                } else {
                    startActivity(new Intent("android.settings.ASSISTANT_SETTINGS"));
                }
            } else if ("overlay".equals(it.special)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } else if ("battery".equals(it.special)) {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            }
        } catch (Exception e) { }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        refreshPermScreen();
        boolean deniedForever = false;
        if (code == REQ_PERMS && perms != null) {
            for (int i = 0; i < perms.length; i++) {
                if (i < res.length && res[i] != PackageManager.PERMISSION_GRANTED) {
                    if (Build.VERSION.SDK_INT >= 23
                            && !shouldShowRequestPermissionRationale(perms[i])) {
                        deniedForever = true;
                    }
                }
            }
        }
        if (deniedForever) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) { }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermScreen();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startFg();
        }
    }

    public void startFg() {
        try {
            Intent i = new Intent(this, MyraaForegroundService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } catch (Exception e) { }
    }

    /* ================= call announce ================= */

    @SuppressWarnings("deprecation")
    private void setupCallListener() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (tm == null) return;
            PhoneStateListener l = new PhoneStateListener() {
                @Override
                public void onCallStateChanged(int state, String phoneNumber) {
                    if (state == TelephonyManager.CALL_STATE_RINGING) announceCall(phoneNumber);
                }
            };
            tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE);
        } catch (Exception e) {
        }
    }

    private void announceCall(String number) {
        try {
            String name = lookupContact(number);
            JSONObject o = new JSONObject();
            o.put("state", "ringing");
            o.put("number", number == null ? "" : number);
            o.put("name", name == null ? "" : name);
            String b64 = Base64.encodeToString(o.toString().getBytes("UTF-8"), Base64.NO_WRAP);
            final String js = "window.__jarvisCall&&window.__jarvisCall(" + JSONObject.quote(b64) + ")";
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        web.evaluateJavascript(js, null);
                    } catch (Exception e) {
                    }
                }
            });
        } catch (Exception e) {
        }
    }

    private String lookupContact(String number) {
        if (number == null || number.length() == 0) return "";
        try {
            Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
            Cursor c = getContentResolver().query(uri,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) return c.getString(0);
                } finally {
                    c.close();
                }
            }
        } catch (Exception e) {
        }
        return "";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri[] res = null;
            try {
                if (resultCode == RESULT_OK && data != null) {
                    if (data.getClipData() != null) {
                        int n = data.getClipData().getItemCount();
                        res = new Uri[n];
                        for (int i = 0; i < n; i++) res[i] = data.getClipData().getItemAt(i).getUri();
                    } else if (data.getData() != null) {
                        res = new Uri[]{data.getData()};
                    }
                }
            } catch (Exception e) { }
            try { fileCallback.onReceiveValue(res); } catch (Exception e) { }
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (permScreen != null) {
            hidePermissionScreen();
            return;
        }
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
