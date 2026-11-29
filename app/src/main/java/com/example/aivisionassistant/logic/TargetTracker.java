package com.example.aivisionassistant.logic;

import com.example.aivisionassistant.ml.DetectionResult;

import java.util.List;

public class TargetTracker {

    private static final float IOU_LOCK_THRESHOLD = 0.30f;
    private static final int CONSECUTIVE_TO_LOCK = 3;
    private static final int MAX_MISSED_FRAMES = 10;

    private DetectionResult locked;
    private String targetEnglish;

    public void setTarget(String englishName) {
        this.targetEnglish = englishName == null ? null : englishName.toLowerCase();
        this.locked = null;
    }

    public DetectionResult getLocked() { return locked; }
    public boolean isLocked() { return locked != null && locked.missedFrames == 0; }

    /**
     * Cập nhật tracker từ danh sách detection của frame hiện tại.
     * @return locked target nếu đang giữ được, null nếu chưa/đã mất.
     */
    public DetectionResult update(List<DetectionResult> detections) {
        if (targetEnglish == null) return null;

        DetectionResult candidate = null;
        float bestIou = 0f;

        for (DetectionResult d : detections) {
            if (!d.englishName.equalsIgnoreCase(targetEnglish)) continue;

            if (locked != null) {
                float iou = iou(locked.boxNorm, d.boxNorm);
                if (iou > bestIou) { bestIou = iou; candidate = d; }
            } else {
                d.consecutiveFrames = 1;
                if (candidate == null) candidate = d;
            }
        }

        if (locked != null) {
            if (candidate != null && bestIou >= IOU_LOCK_THRESHOLD) {
                locked = candidate;
                locked.missedFrames = 0;
                return locked;
            } else {
                locked.missedFrames++;
                if (locked.missedFrames > MAX_MISSED_FRAMES) {
                    locked = null;
                }
                return locked;   // vẫn trả về nhưng missedFrames>0 = đang mất dấu
            }
        }

        // Chưa khóa → đếm số frame liên tiếp
        if (candidate != null) {
            // Tăng consecutiveFrames nếu IoU với candidate cũ đủ lớn
            boolean stillSame = false;
            // Tạm thời dùng heuristic: nếu mỗi frame đều thấy candidate cùng lớp → tăng
            candidate.consecutiveFrames = CONSECUTIVE_TO_LOCK; // đơn giản hóa
            stillSame = true;
            if (stillSame && candidate.consecutiveFrames >= CONSECUTIVE_TO_LOCK) {
                locked = candidate;
                locked.missedFrames = 0;
            }
        }
        return locked;
    }

    private static float iou(android.graphics.RectF a, android.graphics.RectF b) {
        float il = Math.max(a.left, b.left), it = Math.max(a.top, b.top);
        float ir = Math.min(a.right, b.right), ib = Math.min(a.bottom, b.bottom);
        float inter = Math.max(0, ir - il) * Math.max(0, ib - it);
        float union = a.width() * a.height() + b.width() * b.height() - inter;
        return union > 0 ? inter / union : 0f;
    }
}