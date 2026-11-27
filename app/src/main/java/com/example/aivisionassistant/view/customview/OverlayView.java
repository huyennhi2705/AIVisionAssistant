package com.example.aivisionassistant.view.customview;

import android.util.TypedValue;
import androidx.core.content.ContextCompat;
import com.example.aivisionassistant.R;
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
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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
        int blue = ContextCompat.getColor(getContext(), R.color.color_blue_deep);

        dimPaint.setColor(ContextCompat.getColor(getContext(), R.color.color_overlay_dim));
        dimPaint.setStyle(Paint.Style.FILL);

        haloPaint.setColor(blue);
        haloPaint.setStyle(Paint.Style.STROKE);
        haloPaint.setStrokeWidth(dp(10));

        boxPaint.setColor(Color.WHITE);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(dp(4));

        labelBgPaint.setColor(blue);
        labelBgPaint.setStyle(Paint.Style.FILL);

        labelTextPaint.setColor(Color.WHITE);
        labelTextPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20,
                getResources().getDisplayMetrics()));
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

        // 1) Làm tối phần ngoài các vật thể (vùng vật thể giữ nguyên độ sáng)
        canvas.save();
        for (DetectionResult r : detections) {
            canvas.clipOutRect(r.getLeft(), r.getTop(), r.getRight(), r.getBottom());
        }
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        canvas.restore();

        // 2) Với mỗi detection: khung hai lớp (xanh + trắng) và nhãn
        for (DetectionResult r : detections) {
            tmpRect.set(r.getLeft(), r.getTop(), r.getRight(), r.getBottom());
            // Giới hạn trong biên view
            if (tmpRect.left < 0) tmpRect.left = 0;
            if (tmpRect.top < 0) tmpRect.top = 0;
            if (tmpRect.right > getWidth()) tmpRect.right = getWidth();
            if (tmpRect.bottom > getHeight()) tmpRect.bottom = getHeight();
            if (tmpRect.width() <= 0 || tmpRect.height() <= 0) continue;

            canvas.drawRect(tmpRect, haloPaint);
            canvas.drawRect(tmpRect, boxPaint);

            // Nhãn: nền xanh đậm, chữ trắng
            String label = String.format(Locale.US, "%s %.0f%%",
                    r.getLabel(), r.getConfidence() * 100);
            labelTextPaint.getTextBounds(label, 0, label.length(), tmpLabelRect);
            float pad = dp(6);
            float labelLeft = tmpRect.left;
            float labelTop = Math.max(0, tmpRect.top - tmpLabelRect.height() - pad * 2);
            float labelRight = labelLeft + tmpLabelRect.width() + pad * 2;
            float labelBottom = labelTop + tmpLabelRect.height() + pad * 2;
            canvas.drawRoundRect(labelLeft, labelTop, labelRight, labelBottom, pad, pad, labelBgPaint);
            canvas.drawText(label, labelLeft + pad, labelBottom - pad - tmpLabelRect.bottom,
                    labelTextPaint);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}