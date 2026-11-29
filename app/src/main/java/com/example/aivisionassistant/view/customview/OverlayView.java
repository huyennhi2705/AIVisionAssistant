package com.example.aivisionassistant.view.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.example.aivisionassistant.ml.DetectionResult;

import java.util.ArrayList;
import java.util.List;

public class OverlayView extends View {

    private List<DetectionResult> detections = new ArrayList<>();
    private DetectionResult locked;

    private final Paint boxPaint = new Paint();
    private final Paint lockedPaint = new Paint();
    private final Paint labelPaint = new Paint();
    private final Paint bgPaint = new Paint();

    public OverlayView(Context c) { super(c); init(); }
    public OverlayView(Context c, AttributeSet a) { super(c, a); init(); }
    public OverlayView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        boxPaint.setColor(Color.parseColor("#00E5FF"));
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(6f);
        boxPaint.setAntiAlias(true);

        lockedPaint.setColor(Color.parseColor("#FFD600"));
        lockedPaint.setStyle(Paint.Style.STROKE);
        lockedPaint.setStrokeWidth(12f);
        lockedPaint.setAntiAlias(true);

        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(42f);
        labelPaint.setAntiAlias(true);
        labelPaint.setFakeBoldText(true);

        bgPaint.setColor(Color.parseColor("#AA000000"));
        bgPaint.setStyle(Paint.Style.FILL);
    }

    public void setDetections(List<DetectionResult> list) {
        if (list == null) list = new ArrayList<>();
        if (isSameAsLast(list)) return;   // throttle
        this.detections = list;
        invalidate();
    }

    public void setLocked(DetectionResult l) {
        this.locked = l;
        invalidate();
    }

    private boolean isSameAsLast(List<DetectionResult> n) {
        if (n.size() != detections.size()) return false;
        for (int i = 0; i < n.size(); i++) {
            DetectionResult a = n.get(i), b = detections.get(i);
            if (!a.englishName.equals(b.englishName)) return false;
            if (Math.abs(a.confidence - b.confidence) > 0.05f) return false;
            if (Math.abs(a.centerX() - b.centerX()) > 0.03f) return false;
            if (Math.abs(a.centerY() - b.centerY()) > 0.03f) return false;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        for (DetectionResult d : detections) {
            RectF r = new RectF(
                    d.boxNorm.left * w, d.boxNorm.top * h,
                    d.boxNorm.right * w, d.boxNorm.bottom * h);
            boolean isTarget = locked != null && d.englishName.equalsIgnoreCase(locked.englishName);
            canvas.drawRect(r, isTarget ? lockedPaint : boxPaint);

            String label = d.vietnameseName + " " + Math.round(d.confidence * 100) + "%";
            float tw = labelPaint.measureText(label);
            float th = labelPaint.getTextSize();
            float ly = Math.max(0, r.top - th - 8);
            canvas.drawRect(r.left, ly, r.left + tw + 16, ly + th + 8, bgPaint);
            canvas.drawText(label, r.left + 8, ly + th, labelPaint);
        }
    }
}