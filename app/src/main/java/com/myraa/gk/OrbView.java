package com.myraa.gk;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Floating orb: soft glowing sphere + fine wireframe lines + dotted halo. */
public class OrbView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = System.currentTimeMillis();
    private float speak = 0f;
    private float lastR = 0f;

    public OrbView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        glowLine.setStyle(Paint.Style.STROKE);
        glowLine.setStrokeCap(Paint.Cap.ROUND);
        glowLine.setMaskFilter(new BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL));
        dot.setStyle(Paint.Style.FILL);
        core.setStyle(Paint.Style.FILL);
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
        float R = Math.min(w, h) * 0.29f;
        float t = (System.currentTimeMillis() - t0) / 1000f;
        float breath = 1f + 0.035f * (float) Math.sin(t * 2.2) + 0.10f * speak * (float) Math.sin(t * 6);

        // soft core glow
        if (Math.abs(R - lastR) > 0.5f) {
            lastR = R;
            core.setShader(new RadialGradient(cx, cy, R * 1.35f,
                    new int[]{0xAA3A6BFF, 0x668A55FF, 0x00FF3DE0},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawCircle(cx, cy, R * 1.35f * breath, core);

        float sw = Math.max(1f, w * 0.006f);
        line.setStrokeWidth(sw);
        glowLine.setStrokeWidth(sw * 2.2f);

        int LON = 14;
        float step = (float) (Math.PI * 2 / LON);
        for (int i = 0; i < LON; i++) {
            float phi = i * step + t * 0.30f;
            Path p = new Path();
            boolean first = true;
            for (int j = 0; j <= 32; j++) {
                float th = (float) (Math.PI * j / 32);
                float wob = 1f + 0.07f * (float) Math.sin(th * 3.0 + t * 1.5 + i * 0.6)
                        + 0.05f * speak * (float) Math.sin(th * 5 + t * 4);
                float x = (float) (Math.sin(th) * Math.cos(phi));
                float y = (float) Math.cos(th);
                float px = cx + R * breath * wob * x;
                float py = cy + R * breath * wob * y;
                if (first) { p.moveTo(px, py); first = false; } else p.lineTo(px, py);
            }
            int col = grad(0.5f + 0.5f * (float) Math.cos(phi));
            line.setColor(col);
            line.setAlpha((int) (70 + 120 * Math.abs(Math.cos(phi))));
            c.drawPath(p, line);
            glowLine.setColor(col);
            glowLine.setAlpha(45);
            c.drawPath(p, glowLine);
        }

        for (int i = 1; i < 7; i++) {
            float th = (float) (Math.PI * i / 7);
            Path p = new Path();
            boolean first = true;
            for (int j = 0; j <= 32; j++) {
                float phi = (float) (Math.PI * 2 * j / 32) + t * 0.30f;
                float wob = 1f + 0.07f * (float) Math.sin(th * 3.0 + t * 1.5 + i * 0.6);
                float x = (float) (Math.sin(th) * Math.cos(phi));
                float y = (float) Math.cos(th);
                float px = cx + R * breath * wob * x;
                float py = cy + R * breath * wob * y;
                if (first) { p.moveTo(px, py); first = false; } else p.lineTo(px, py);
            }
            line.setColor(grad(i / 7f));
            line.setAlpha(90);
            c.drawPath(p, line);
        }

        // dotted halo
        dot.setColor(0xFFC7B8FF);
        for (int i = 0; i < 42; i++) {
            double a = i * 0.1496 + t * 0.22;
            float rr = R * (1.30f + 0.08f * (float) Math.sin(i * 1.7 + t));
            float px = cx + (float) (Math.cos(a) * rr);
            float py = cy + (float) (Math.sin(a) * rr);
            dot.setAlpha(70 + (int) (130 * Math.abs(Math.sin(i * 0.9 + t * 2))));
            c.drawCircle(px, py, Math.max(1f, w * 0.009f), dot);
        }

        postInvalidateOnAnimation();
    }
}
