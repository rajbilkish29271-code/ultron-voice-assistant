package com.ultron.assistant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class ReactorOrbView extends View {
    public enum State { STANDBY, LISTENING, THINKING, SPEAKING }

    private State state = State.STANDBY;
    private float rmsLevel = 0f;
    private float smoothedRms = 0f;
    private final long startTime = System.currentTimeMillis();

    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pupilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public ReactorOrbView(Context context) {
        super(context);
        init();
    }

    public ReactorOrbView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(Color.parseColor("#293140"));
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        barPaint.setStyle(Paint.Style.STROKE);
        barPaint.setStrokeCap(Paint.Cap.ROUND);
        pupilPaint.setStyle(Paint.Style.STROKE);
        pupilPaint.setColor(Color.parseColor("#0B0D11"));
    }

    public void setState(State newState) {
        this.state = newState;
        if (newState != State.LISTENING) this.rmsLevel = 0f;
        invalidate();
    }

    public void setRmsDb(float rmsDb) {
        float norm = (rmsDb + 2f) / 12f;
        if (norm < 0f) norm = 0f;
        if (norm > 1f) norm = 1f;
        this.rmsLevel = norm;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float base = Math.min(w, h) * 0.34f;
        float t = (System.currentTimeMillis() - startTime) * 0.001f;

        smoothedRms += (rmsLevel - smoothedRms) * 0.25f;

        float energy = 0.08f + (float) Math.sin(t * 2.0) * 0.03f;
        int accentColor = Color.parseColor("#E11D48");
        if (state == State.LISTENING) {
            energy = 0.25f + smoothedRms * 0.65f + (float) Math.abs(Math.sin(t * 8.0)) * 0.12f;
        } else if (state == State.THINKING) {
            accentColor = Color.parseColor("#F59E0B");
            energy = 0.30f + (float) Math.sin(t * 5.5) * 0.12f;
        } else if (state == State.SPEAKING) {
            energy = 0.40f + (float) Math.abs(Math.sin(t * 9.5)) * 0.32f;
        }

        // Halo glow
        float haloR = base * (1.35f + energy * 0.22f);
        int haloAlpha = Math.min(180, (int) (75 + energy * 90));
        int haloStart = Color.argb(haloAlpha, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        haloPaint.setShader(new RadialGradient(cx, cy, haloR, haloStart, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, haloR, haloPaint);

        // Outer segmented ring
        ringPaint.setStrokeWidth(Math.max(2f, base * 0.055f));
        float rOuter = base * 1.15f;
        oval.set(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter);
        float outerRot = (float) Math.toDegrees(t * (state == State.THINKING ? 1.8 : 0.35));
        for (int i = 0; i < 6; i++) {
            canvas.drawArc(oval, outerRot + i * 60f + 7f, 44f, false, ringPaint);
        }

        // Active counter-rotating arcs
        arcPaint.setColor(accentColor);
        arcPaint.setStrokeWidth(Math.max(3f, base * 0.09f));
        arcPaint.setAlpha(state == State.STANDBY ? 180 : 255);
        float rArc = base * (0.94f + energy * 0.06f);
        oval.set(cx - rArc, cy - rArc, cx + rArc, cy + rArc);
        float arcRot = (float) Math.toDegrees(-t * (state == State.THINKING ? 2.6 : state == State.STANDBY ? 0.5 : 1.3));
        float sweep = 52f + energy * 34f;
        for (int i = 0; i < 3; i++) {
            canvas.drawArc(oval, arcRot + i * 120f, sweep, false, arcPaint);
        }

        // Radial audio bars
        int bars = 32;
        barPaint.setColor(accentColor);
        barPaint.setStrokeWidth(Math.max(2f, base * 0.06f));
        for (int i = 0; i < bars; i++) {
            double ang = (i / (double) bars) * Math.PI * 2.0;
            float mag;
            if (state == State.LISTENING) {
                mag = 0.12f + smoothedRms * 0.40f + (float) Math.abs(Math.sin(t * 7.0 + i * 0.6)) * 0.18f;
            } else if (state == State.SPEAKING) {
                mag = 0.10f + (float) Math.abs(Math.sin(t * 9.0 + i * 0.8)) * 0.36f;
            } else if (state == State.THINKING) {
                mag = 0.08f + Math.max(0f, (float) Math.sin(t * 6.0 - i * 0.4)) * 0.22f;
            } else {
                mag = 0.06f + (float) Math.abs(Math.sin(t * 2.4 + i * 0.5)) * 0.05f;
            }
            float r1 = base * 0.62f;
            float r2 = r1 + base * mag;
            barPaint.setAlpha(Math.min(255, (int) (95 + mag * 320)));
            canvas.drawLine(
                cx + (float) Math.cos(ang) * r1,
                cy + (float) Math.sin(ang) * r1,
                cx + (float) Math.cos(ang) * r2,
                cy + (float) Math.sin(ang) * r2,
                barPaint
            );
        }

        // Core iris sphere
        float coreR = base * (0.45f + energy * 0.08f);
        corePaint.setShader(new RadialGradient(
            cx, cy, coreR,
            new int[]{Color.parseColor("#F8FAFC"), accentColor, Color.argb(60, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))},
            new float[]{0f, 0.35f, 1f},
            Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, cy, coreR, corePaint);

        pupilPaint.setStrokeWidth(Math.max(2f, base * 0.055f));
        canvas.drawCircle(cx, cy, coreR * 0.38f, pupilPaint);

        postInvalidateOnAnimation();
    }
}
