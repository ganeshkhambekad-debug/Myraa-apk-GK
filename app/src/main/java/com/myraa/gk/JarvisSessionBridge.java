package com.myraa.gk;

import android.webkit.JavascriptInterface;

public class JarvisSessionBridge {

    private final MainActivity act;

    JarvisSessionBridge(MainActivity act) {
        this.act = act;
    }

    @JavascriptInterface
    public void sessionStarted() {
        act.startFg();
    }

    @JavascriptInterface
    public void sessionStopped() {
    }
}
