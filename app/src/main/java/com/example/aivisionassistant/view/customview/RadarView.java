package com.example.aivisionassistant.view.customview;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Chỉ báo khoảng cách dạng sóng lan toả (visual aid cho người có thị lực kém một phần).
 * Bpm càng cao → vật càng gần → sóng lan càng nhanh.
 */
public class RadarView extends View {

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float phase = 0f;
    private int bpm = 30; // mặc định chậm
    private boolean active = false;

    public RadarView(Context c) { this(c, null); }
    public RadarView(Context c, AttributeSet a) { this(c, a, 0); }
    public RadarView(Context c, AttributeSet a, int d) {
        super(c, a, d);
        init();
    }

    private void init() {
        ringPaint.setColor(0xFF175187);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(8f);
        centerPaint.setColor(0xFF175187);
        centerPaint.setStyle(Paint.Style.FILL);
    }

    public void setBpm(int bpm) {
        this.bpm = Math.max(20, Math.min(300, bpm));
        restartAnimator();
    }

    public void setActive(boolean active) {
        this.active = active;
        if (active) restartAnimator();
        else stopAnimator();
    }

    private void restartAnimator() {
        stopAnimator();
        if (!active) return;
        long durationMs = (long) (60_000.0 / bpm);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(durationMs);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void stopAnimator() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        phase = 0f;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopAnimator();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float maxR = Math.min(cx, cy) - 4f;

        // Đĩa trắng phía sau để sóng xanh luôn nổi trên hình camera
        centerPaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy, Math.min(cx, cy), centerPaint);
        centerPaint.setColor(0xFF175187);
        canvas.drawCircle(cx, cy, 12f, centerPaint);

        if (!active) return;
        for (int i = 0; i < 3; i++) {
            float p = (phase + i / 3f) % 1f;
            float r = maxR * p;
            int alpha = (int) (255 * (1f - p * 0.6f));
            ringPaint.setAlpha(alpha);
            canvas.drawCircle(cx, cy, r, ringPaint);
        }
    }
}