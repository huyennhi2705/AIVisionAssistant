package com.example.aivisionassistant.controller.ai;

import android.graphics.Bitmap;

public class ImageQualityManager {
    /** Điểm càng cao càng nét. 0..1 */
    public static float sharpness(Bitmap bmp) {
        if (bmp == null) return 0f;
        long sum = 0;
        int w = bmp.getWidth(), h = bmp.getHeight();
        int step = Math.max(1, Math.min(w, h) / 50);
        int count = 0;
        for (int y = step; y < h - step; y += step) {
            for (int x = step; x < w - step; x += step) {
                int c = bmp.getPixel(x, y);
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                int nb = bmp.getPixel(x + step, y);
                sum += Math.abs(r - ((nb >> 16) & 0xFF))
                        + Math.abs(g - ((nb >> 8) & 0xFF))
                        + Math.abs(b - (nb & 0xFF));
                count++;
            }
        }
        if (count == 0) return 0f;
        return Math.min(1f, (sum / (float) count) / 60f);
    }
}