package com.example.aivisionassistant.logic;

import com.example.aivisionassistant.ml.DetectionResult;

public final class PositionAnalyzer {

    private PositionAnalyzer() {}

    /** Mô tả ngắn gọn: "<tên> <hướng ngang>, <độ cao>, <khoảng cách ước lượng>" */
    public static String describe(DetectionResult d) {
        return d.vietnameseName + " " + horizontal(d) + ", " + vertical(d) + ", " + distance(d);
    }

    public static String horizontal(DetectionResult d) {
        float cx = d.centerX();
        if (cx < 0.33f) return "bên trái";
        if (cx > 0.67f) return "bên phải";
        return "phía trước";
    }

    public static String vertical(DetectionResult d) {
        float cy = d.centerY();
        if (cy < 0.33f) return "phía trên";
        if (cy > 0.67f) return "phía dưới";
        return "ngang tầm";
    }

    public static String distance(DetectionResult d) {
        float a = d.areaRatio();
        if (a < 0.05f) return "ở xa";
        if (a < 0.20f) return "vừa tầm";
        return "rất gần";
    }

    /** Gợi ý xoay camera để đưa mục tiêu về trung tâm. */
    public static String rotationHint(DetectionResult d) {
        float cx = d.centerX();
        if (cx < 0.35f) return "Xoay camera sang bên trái một chút.";
        if (cx > 0.65f) return "Xoay camera sang bên phải một chút.";
        if (d.centerY() < 0.35f) return "Hạ camera xuống thấp một chút.";
        if (d.centerY() > 0.65f) return "Nâng camera lên cao một chút.";
        return "Đúng rồi, đang ở gần chính giữa.";
    }

    /** Hướng dẫn đưa tay khi mục tiêu đã ở tầm với. */
    public static String reachHint(DetectionResult d) {
        String h = horizontal(d);
        String v = vertical(d);
        StringBuilder sb = new StringBuilder();
        sb.append("Đồ vật đang ở ").append(h);
        if (!"ngang tầm".equals(v)) sb.append(", ").append(v);
        sb.append(". Hãy từ từ đưa tay về phía trước");
        if ("bên trái".equals(h)) sb.append(" và hơi sang trái");
        else if ("bên phải".equals(h)) sb.append(" và hơi sang phải");
        sb.append(" để lấy.");
        return sb.toString();
    }
}