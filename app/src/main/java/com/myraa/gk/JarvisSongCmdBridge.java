package com.myraa.gk;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.util.ArrayList;

public class JarvisSongCmdBridge {

    private final MainActivity act;
    private final WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SpeechRecognizer rec;
    private boolean on = false;

    JarvisSongCmdBridge(MainActivity act, WebView web) {
        this.act = act;
        this.web = web;
    }

    @JavascriptInterface
    public void start() {
        ui.post(new Runnable() {
            @Override public void run() { startLoop(); }
        });
    }

    @JavascriptInterface
    public void stop() {
        ui.post(new Runnable() {
            @Override public void run() { stopLoop(); }
        });
    }

    private void startLoop() {
        if (on) return;
        if (act.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) return;
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(act)) return;
            if (rec == null) {
                rec = SpeechRecognizer.createSpeechRecognizer(act);
                rec.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle p) { }
                    @Override public void onBeginningOfSpeech() { }
                    @Override public void onRmsChanged(float r) { }
                    @Override public void onBufferReceived(byte[] b) { }
                    @Override public void onEndOfSpeech() { }
                    @Override public void onEvent(int e, Bundle b) { }
                    @Override public void onPartialResults(Bundle b) { send(b, false); }
                    @Override public void onResults(Bundle b) { send(b, true); if (on) ui.postDelayed(JarvisSongCmdBridge.this::listen, 400); }
                    @Override public void onError(int e) {
                        if (on) ui.postDelayed(JarvisSongCmdBridge.this::listen, 700);
                    }
                });
            }
            on = true;
            listen();
        } catch (Exception e) {
            on = false;
        }
    }

    private void listen() {
        if (!on || rec == null) return;
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            rec.startListening(i);
        } catch (Exception e) { }
    }

    private void stopLoop() {
        on = false;
        try {
            if (rec != null) { rec.cancel(); rec.destroy(); rec = null; }
        } catch (Exception e) { rec = null; }
    }

    private void send(Bundle b, boolean fin) {
        try {
            ArrayList<String> list = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (list == null || list.size() == 0) return;
            String text = list.get(0);
            if (text == null || text.length() == 0) return;
            String b64 = Base64.encodeToString(text.getBytes("UTF-8"), Base64.NO_WRAP);
            String js = "window.__songCmdText&&window.__songCmdText(" + JSONObject.quote(b64) + "," + (fin ? "true" : "false") + ")";
            ui.post(new Runnable() {
                @Override public void run() {
                    try { web.evaluateJavascript(js, null); } catch (Exception e) { }
                }
            });
        } catch (Exception e) { }
    }
}
