package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.DetectionResult;

/**
 * Tính hướng ngang + dọc của vật thể so với tâm khung hình.
 * Trả về chuỗi sẵn sàng ghép vào câu hướng dẫn TTS.
 */
public class DirectionCalculator {

    public String compute(Context c, DetectionResult r, int viewWidth) {
        return compute(c, r, viewWidth, 0);
    }

    public String compute(Context c, DetectionResult r, int viewWidth, int viewHeight) {
        if (viewWidth <= 0) return c.getString(R.string.guidance_ahead);

        float rx = r.getCenterX() / viewWidth;
        String horizontal;
        if (rx < 0.30f) {
            horizontal = c.getString(R.string.guidance_left);
        } else if (rx > 0.70f) {
            horizontal = c.getString(R.string.guidance_right);
        } else {
            horizontal = c.getString(R.string.guidance_ahead);
        }

        // Thêm hướng dọc nếu có chiều cao khung hình
        if (viewHeight > 0) {
            float ry = r.getCenterY() / viewHeight;
            if (ry < 0.28f) {
                return c.getString(R.string.guidance_up);
            } else if (ry > 0.72f) {
                return c.getString(R.string.guidance_down);
            }
        }
        return horizontal;
    }

    /** Chỉ lấy hướng ngang ngắn gọn (trái / giữa / phải) để ghép câu. */
    public String shortHorizontal(Context c, DetectionResult r, int viewWidth) {
        if (viewWidth <= 0) return "thẳng phía trước";
        float rx = r.getCenterX() / viewWidth;
        if (rx < 0.30f) return "bên trái";
        if (rx > 0.70f) return "bên phải";
        return "thẳng phía trước";
    }
}