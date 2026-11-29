package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.entity.GuidanceResult;

/**
 * Ước lượng khoảng cách tương đối dựa trên tỷ lệ diện tích bounding box.
 * Đây chỉ là ước lượng thô (không phải depth estimation thực).
 * Hệ thống luôn ghi chú rõ đây là ước lượng trong thông báo TTS.
 */
public class DistanceEstimator {

    // Ngưỡng diện tích tương đối so với toàn khung hình
    private static final float FAR_RATIO = 0.04f;      // rất nhỏ → xa
    private static final float NEARING_RATIO = 0.18f;  // trung bình → đang đến gần

    public int computeLevel(DetectionResult r, int viewWidth, int viewHeight) {
        if (viewWidth <= 0 || viewHeight <= 0) return GuidanceResult.DISTANCE_FAR;
        float area = r.getAreaRatio();
        float frameArea = viewWidth * (float) viewHeight;
        if (frameArea <= 0) return GuidanceResult.DISTANCE_FAR;
        float ratio = area / frameArea;

        if (ratio < FAR_RATIO) return GuidanceResult.DISTANCE_FAR;
        if (ratio < NEARING_RATIO) return GuidanceResult.DISTANCE_NEARING;
        return GuidanceResult.DISTANCE_NEAR;
    }

    public String text(Context c, int level) {
        switch (level) {
            case GuidanceResult.DISTANCE_FAR:
                return c.getString(R.string.guidance_far);
            case GuidanceResult.DISTANCE_NEARING:
                return c.getString(R.string.guidance_approaching);
            default:
                return c.getString(R.string.guidance_near);
        }
    }

    public int bpm(int level) {
        switch (level) {
            case GuidanceResult.DISTANCE_FAR: return 40;
            case GuidanceResult.DISTANCE_NEARING: return 90;
            default: return 160;
        }
    }

    /** So sánh level cũ và mới để tạo câu cập nhật khoảng cách. */
    public String changeText(Context c, int oldLevel, int newLevel) {
        if (oldLevel == newLevel) return null;
        if (newLevel > oldLevel) {
            // Đang tiến gần hơn
            if (newLevel == GuidanceResult.DISTANCE_NEAR) {
                return c.getString(R.string.guidance_near);
            }
            return c.getString(R.string.guidance_approaching);
        } else {
            // Đang xa ra
            return c.getString(R.string.guidance_far);
        }
    }
}