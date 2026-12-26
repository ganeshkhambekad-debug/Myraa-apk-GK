package com.myraa.gk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Glowing wireframe sphere orb (blue -> violet -> pink) with dotted halo. */
public class OrbView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = System.currentTimeMillis();
    private float speak = 0f;

    public OrbView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        dot.setStyle(Paint.Style.FILL);
        glow.setStyle(Paint.Style.FILL);
    }

    public void setSpeaking(boolean on) {
        speak = on ? 1f : 0f;
        invalidate();
    }

    private int mix(int a, int b, float k) {
        k = Math.max(0f, Math.min(1f, k));
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * k),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * k),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k));
    }

    private int grad(float k) {
        // blue -> cyan -> violet -> pink
        int c1 = 0xFF2E6BFF, c2 = 0xFF35D8FF, c3 = 0xFF8A55FF, c4 = 0xFFFF3DE0;
        k = Math.max(0f, Math.min(1f, k));
        if (k < 0.34f) return mix(c1, c2, k / 0.34f);
        if (k < 0.67f) return mix(c2, c3, (k - 0.34f) / 0.33f);
        return mix(c3, c4, (k - 0.67f) / 0.33f);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) * 0.30f;
        float t = (System.currentTimeMillis() - t0) / 1000f;
        float breath = 1f + 0.04f * (float) Math.sin(t * 2.2) + 0.10f * speak * (float) Math.sin(t * 6);

        line.setStrokeWidth(Math.max(1f, w * 0.0055f));

        int LON = 18, LAT = 9;
        float step = (float) (Math.PI * 2 / LON);
        for (int i = 0; i < LON; i++) {
            float phi = i * step + t * 0.35f;
            Path p = new Path();
            boolean first = true;
            for (int j = 0; j <= 40; j++) {
                float th = (float) (Math.PI * j / 40);
                float wob = 1f + 0.09f * (float) Math.sin(th * 3.0 + t * 1.6 + i * 0.7)
                        + 0.05f * speak * (float) Math.sin(th * 5 + t * 4);
                float x = (float) (Math.sin(th) * Math.cos(phi));
                float y = (float) Math.cos(th);
                float z = (float) (Math.sin(th) * Math.sin(phi));
                float px = cx + R * breath * wob * x;
                float py = cy + R * breath * wob * y;
                float k = (float) ((x * 0.5f + 0.5f) * 0.6f + (y * 0.5f + 0.5f) * 0.4f);
                if (first) { p.moveTo(px, py); first = false; } else p.lineTo(px, py);
                if (j == 20) line.setColor(grad(k) | 0xFF000000);
            }
            line.setAlpha((int) (120 + 110 * Math.abs(Math.cos(phi))));
            c.drawPath(p, line);
        }
        for (int i = 1; i < LAT; i++) {
            float th = (float) (Math.PI * i / LAT);
            Path p = new Path();
            boolean first = true;
            for (int j = 0; j <= 40; j++) {
                float phi = (float) (Math.PI * 2 * j / 40) + t * 0.35f;
                float wob = 1f + 0.09f * (float) Math.sin(th * 3.0 + t * 1.6 + i * 0.7);
                float x = (float) (Math.sin(th) * Math.cos(phi));
                float y = (float) Math.cos(th);
                float z = (float) (Math.sin(th) * Math.sin(phi));
                float px = cx + R * breath * wob * x;
                float py = cy + R * breath * wob * y;
                if (first) { p.moveTo(px, py); first = false; } else p.lineTo(px, py);
            }
            line.setColor(grad(i / (float) LAT));
            line.setAlpha(150);
            c.drawPath(p, line);
        }

        // dotted halo
        dot.setColor(0xFFB8A6FF);
        for (int i = 0; i < 60; i++) {
            double a = i * 0.1047 + t * 0.25;
            float rr = R * (1.28f + 0.10f * (float) Math.sin(i * 1.7 + t));
            float px = cx + (float) (Math.cos(a) * rr);
            float py = cy + (float) (Math.sin(a) * rr);
            dot.setAlpha(90 + (int) (120 * Math.abs(Math.sin(i * 0.9 + t * 2))));
            c.drawCircle(px, py, Math.max(1f, w * 0.008f), dot);
        }

        // soft core glow
        glow.setColor(0x332A6BFF);
        c.drawCircle(cx, cy, R * 0.9f * breath, glow);

        postInvalidateOnAnimation();
    }
}
