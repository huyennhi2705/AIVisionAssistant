package com.example.aivisionassistant.ml;

import android.graphics.RectF;

public class DetectionResult {

    public final String englishName;
    public final String vietnameseName;
    public final float confidence;
    public final RectF boxNorm;      // tọa độ chuẩn hóa 0..1 (trái, trên, phải, dưới)
    public final int classId;

    // Trạng thái tracking
    public int consecutiveFrames = 1;   // số frame liên tiếp cùng lớp trùng IoU
    public int missedFrames = 0;        // số frame mất dấu
    public long trackId = -1;

    public DetectionResult(String english, float confidence, RectF boxNorm, int classId) {
        this.englishName = english;
        this.vietnameseName = VietnameseLabels.toVietnamese(english);
        this.confidence = confidence;
        this.boxNorm = boxNorm;
        this.classId = classId;
    }

    public float areaRatio() {
        return boxNorm.width() * boxNorm.height();
    }

    public float centerX() { return boxNorm.centerX(); }
    public float centerY() { return boxNorm.centerY(); }

    public String key() {
        return englishName + "@" + Math.round(centerX() * 100) + ":" + Math.round(centerY() * 100);
    }
}