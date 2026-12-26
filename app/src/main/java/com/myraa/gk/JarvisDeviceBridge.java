package com.myraa.gk;

import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class JarvisDeviceBridge {

    private final MainActivity act;
    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());

    JarvisDeviceBridge(MainActivity act, WebView web) {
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
    public void volume(final String id, final String action) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) { reply(id, false, "Audio is not available."); return; }
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                    String a = action == null ? "" : action.trim().toLowerCase();
                    int target;
                    if (a.equals("up")) target = Math.min(max, cur + Math.max(1, max / 10));
                    else if (a.equals("down")) target = Math.max(0, cur - Math.max(1, max / 10));
                    else if (a.equals("max")) target = max;
                    else if (a.equals("min")) target = 0;
                    else {
                        int p = 50;
                        try { p = Integer.parseInt(a.replace("%", "").trim()); } catch (Exception e) { }
                        target = Math.round(max * Math.max(0, Math.min(100, p)) / 100f);
                    }
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                    reply(id, true, "Volume set to " + Math.round(target * 100f / max) + "%");
                } catch (Exception e) {
                    reply(id, false, "Volume change failed: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void brightness(final String id, final int percent) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    int p = Math.max(1, Math.min(100, percent));
                    boolean ok = false;
                    if (Build.VERSION.SDK_INT >= 23 && Settings.System.canWrite(act)) {
                        Settings.System.putInt(act.getContentResolver(),
                                Settings.System.SCREEN_BRIGHTNESS, Math.round(p * 255 / 100f));
                        ok = true;
                    }
                    if (!ok) {
                        android.view.WindowManager.LayoutParams lp = act.getWindow().getAttributes();
                        lp.screenBrightness = p / 100f;
                        act.getWindow().setAttributes(lp);
                        ok = true;
                    }
                    reply(id, true, "Brightness set to " + p + "%");
                } catch (Exception e) {
                    reply(id, false, "Brightness failed: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void flashlight(final String id, final boolean on) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    CameraManager cm = (CameraManager) act.getSystemService(Context.CAMERA_SERVICE);
                    if (cm == null) { reply(id, false, "Torch is not available."); return; }
                    String camId = null;
                    for (String cid : cm.getCameraIdList()) {
                        Boolean has = cm.getCameraCharacteristics(cid)
                                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                        if (has != null && has) { camId = cid; break; }
                    }
                    if (camId == null) { reply(id, false, "This phone has no flashlight."); return; }
                    cm.setTorchMode(camId, on);
                    reply(id, true, on ? "Torch on" : "Torch off");
                } catch (Exception e) {
                    reply(id, false, "Torch failed: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void status(final String id) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    StringBuilder sb = new StringBuilder();
                    sb.append("Phone: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
                    sb.append("Android: ").append(Build.VERSION.RELEASE).append("\n");
                    try {
                        android.os.BatteryManager bm = (android.os.BatteryManager)
                                act.getSystemService(Context.BATTERY_SERVICE);
                        if (bm != null) {
                            int p = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
                            boolean charging = bm.isCharging();
                            sb.append("Battery: ").append(p).append("% ").append(charging ? "(charging)" : "").append("\n");
                        }
                    } catch (Exception e) { }
                    try {
                        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
                        long free = sf.getAvailableBytes() / (1024L * 1024L * 1024L);
                        sb.append("Free storage: ").append(free).append(" GB\n");
                    } catch (Exception e) { }
                    sb.append("Time: ").append(new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date()));
                    reply(id, true, sb.toString());
                } catch (Exception e) {
                    reply(id, false, "Status failed: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void alarm(final String id, final int hour, final int minute, final String label) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(AlarmClock.ACTION_SET_ALARM);
                    i.putExtra(AlarmClock.EXTRA_HOUR, hour);
                    i.putExtra(AlarmClock.EXTRA_MINUTES, minute);
                    if (label != null && label.length() > 0) i.putExtra(AlarmClock.EXTRA_MESSAGE, label);
                    i.putExtra(AlarmClock.EXTRA_SKIP_UI, false);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "Alarm set for " + hour + ":" + String.format(Locale.US, "%02d", minute));
                } catch (Exception e) {
                    reply(id, false, "Alarm failed: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void timer(final String id, final int seconds, final String label) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(AlarmClock.ACTION_SET_TIMER);
                    i.putExtra(AlarmClock.EXTRA_LENGTH, Math.max(1, seconds));
                    if (label != null && label.length() > 0) i.putExtra(AlarmClock.EXTRA_MESSAGE, label);
                    i.putExtra(AlarmClock.EXTRA_SKIP_UI, false);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "Timer started for " + seconds + " seconds");
                } catch (Exception e) {
                    reply(id, false, "Timer failed: " + e.getMessage());
                }
            }
        });
    }

    private String lookupNumberByName(String name) {
        try {
            android.net.Uri uri = android.net.Uri.withAppendedPath(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
                    android.net.Uri.encode(name));
            android.database.Cursor c = act.getContentResolver().query(uri,
                    new String[]{android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},
                    null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) return c.getString(0);
                } finally { c.close(); }
            }
        } catch (Exception e) { }
        return null;
    }

    @JavascriptInterface
    public void dial(final String id, final String numberIn) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    String number = numberIn == null ? "" : numberIn;
                    if (number.length() > 0 && !number.matches(".*\\d.*")) {
                        String n2 = lookupNumberByName(number);
                        if (n2 != null && n2.length() > 0) number = n2;
                    }
                    Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "Dialer opened with " + number);
                } catch (Exception e) {
                    reply(id, false, "Could not open the dialer: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void smsOpen(final String id, final String number, final String text) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + (number == null ? "" : number)));
                    if (text != null && text.length() > 0) i.putExtra("sms_body", text);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "SMS app opened");
                } catch (Exception e) {
                    reply(id, false, "Could not open the SMS app: " + e.getMessage());
                }
            }
        });
    }

    @JavascriptInterface
    public void whatsapp(final String id, final String to, final String text) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    String number = to == null ? "" : to.trim();
                    if (number.length() > 0 && !number.matches(".*\\d.*")) {
                        String n2 = lookupNumberByName(number);
                        if (n2 != null && n2.length() > 0) number = n2;
                    }
                    String digits = number.replaceAll("[^0-9]", "");
                    if (digits.startsWith("0")) digits = digits.substring(1);
                    if (digits.length() == 10) digits = "91" + digits;
                    if (digits.length() == 0) {
                        reply(id, false, "Contact \"" + to + "\" ka number nahi mila.");
                        return;
                    }
                    String url = "https://wa.me/" + digits + (text != null && text.length() > 0 ? ("?text=" + Uri.encode(text)) : "");
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(i);
                    reply(id, true, "WhatsApp chat khul gaya (" + digits + ") - message likha hua hai.");
                } catch (Exception e) {
                    reply(id, false, "WhatsApp nahi khula: " + e.getMessage());
                }
            }
        });
    }
}
