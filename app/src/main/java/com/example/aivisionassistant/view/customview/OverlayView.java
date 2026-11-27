package com.example.aivisionassistant.view.customview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.example.aivisionassistant.model.entity.DetectionResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * View phủ lên PreviewView, vẽ khung nhận diện vật thể.
 * Nhận danh sách DetectionResult đã quy đổi về tọa độ View (0..width, 0..height).
 */
public class OverlayView extends View {

    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final List<DetectionResult> detections = new ArrayList<>();
    private final RectF tmpRect = new RectF();
    private final Rect tmpLabelRect = new Rect();

    public OverlayView(Context c) { this(c, null); }
    public OverlayView(Context c, AttributeSet a) { this(c, a, 0); }
    public OverlayView(Context c, AttributeSet a, int d) {
        super(c, a, d);
        init();
    }

    private void init() {
        dimPaint.setColor(0xB3000000);
        dimPaint.setStyle(Paint.Style.FILL);

        boxPaint.setColor(0xFFFFD600);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(6f);
        boxPaint.setStrokeCap(Paint.Cap.ROUND);

        labelBgPaint.setColor(0xCC000000);
        labelBgPaint.setStyle(Paint.Style.FILL);

        labelTextPaint.setColor(Color.WHITE);
        labelTextPaint.setTextSize(40f);
        labelTextPaint.setFakeBoldText(true);
    }

    public void setDetections(List<DetectionResult> list) {
        detections.clear();
        if (list != null) detections.addAll(list);
        invalidate();
    }

    public void clear() {
        if (!detections.isEmpty()) {
            detections.clear();
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (detections.isEmpty()) return;

        // 1) Vẽ nền tối toàn màn hình
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);

        // 2) Với mỗi detection: "khoét sáng" vùng vật thể + vẽ khung + nhãn
        for (DetectionResult r : detections) {
            tmpRect.set(r.getLeft(), r.getTop(), r.getRight(), r.getBottom());
            // Giới hạn trong biên view
            if (tmpRect.left < 0) tmpRect.left = 0;
            if (tmpRect.top < 0) tmpRect.top = 0;
            if (tmpRect.right > getWidth()) tmpRect.right = getWidth();
            if (tmpRect.bottom > getHeight()) tmpRect.bottom = getHeight();
            if (tmpRect.width() <= 0 || tmpRect.height() <= 0) continue;

            // Làm sáng vùng vật thể: vẽ một rect trong suốt đè lên nền dim
            Paint clear = new Paint();
            clear.setXfermode(new android.graphics.PorterDuffXfermode(
                    android.graphics.PorterDuff.Mode.CLEAR));
            canvas.drawRect(tmpRect, clear);

            // Vẽ khung
            canvas.drawRect(tmpRect, boxPaint);

            // Nhãn
            String label = String.format(Locale.US, "%s %.0f%%",
                    r.getLabel(), r.getConfidence() * 100);
            labelTextPaint.getTextBounds(label, 0, label.length(), tmpLabelRect);
            float pad = 8f;
            float labelLeft = tmpRect.left;
            float labelTop = Math.max(0, tmpRect.top - tmpLabelRect.height() - pad * 2);
            float labelRight = labelLeft + tmpLabelRect.width() + pad * 2;
            float labelBottom = labelTop + tmpLabelRect.height() + pad * 2;
            canvas.drawRoundRect(labelLeft, labelTop, labelRight, labelBottom, 8f, 8f, labelBgPaint);
            canvas.drawText(label, labelLeft + pad, labelBottom - pad - tmpLabelRect.bottom,
                    labelTextPaint);
        }
    }
}