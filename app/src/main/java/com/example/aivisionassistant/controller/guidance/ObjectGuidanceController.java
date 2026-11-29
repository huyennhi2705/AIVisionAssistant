package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.controller.accessibility.VibrationManager;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.entity.GuidanceResult;
import com.example.aivisionassistant.view.customview.RadarView;

import java.util.List;

/**
 * Điều khiển hướng dẫn tìm kiếm và tiếp cận vật thể bằng TTS + rung + radar.
 *
 * Nguyên tắc:
 * - Câu ngắn, rõ, có hành động.
 * - Không lặp lại nếu vị trí/khoảng cách không đổi.
 * - Ưu tiên thông báo ngay khi level khoảng cách thay đổi.
 * - Khi đang tìm target cụ thể mà chưa thấy → nhắc người dùng quét.
 * - Khoảng cách luôn được hiểu là ước lượng (dựa trên kích thước box).
 */
public class ObjectGuidanceController {

    private static final long MIN_INTERVAL_MS = 2800L;       // khoảng cách tối thiểu giữa 2 lần nói
    private static final long SEARCH_REMIND_MS = 8000L;      // nhắc lại khi chưa thấy target
    private static final long FOUND_ANNOUNCE_COOLDOWN = 5000L;

    private final Context ctx;
    private final TTSManager tts;
    private final VibrationManager vib;
    private final RadarView radar;
    private final DirectionCalculator dir;
    private final DistanceEstimator dist;

    private long lastSpoken = 0;
    private long lastSearchRemind = 0;
    private long lastFoundAnnounce = 0;
    private int lastLevel = -1;
    private String lastDirectionKey = "";
    private String lastLabel = "";
    private String currentTarget = null;   // null = mô tả tất cả, != null = đang tìm target

    public ObjectGuidanceController(Context c, TTSManager tts, RadarView radar) {
        this.ctx = c.getApplicationContext();
        this.tts = tts;
        this.vib = new VibrationManager(c);
        this.radar = radar;
        this.dir = new DirectionCalculator();
        this.dist = new DistanceEstimator();
    }

    /** Gọi khi người dùng chọn / nói tên vật cần tìm. */
    public void setTarget(String targetLabel) {
        this.currentTarget = (targetLabel == null || targetLabel.trim().isEmpty())
                ? null : targetLabel.trim().toLowerCase();
        lastLevel = -1;
        lastDirectionKey = "";
        lastLabel = "";
        lastSpoken = 0;
        lastSearchRemind = 0;
        lastFoundAnnounce = 0;
    }

    public void clearTarget() {
        setTarget(null);
    }

    public void updateResults(List<DetectionResult> results) {
        long now = System.currentTimeMillis();

        if (results == null || results.isEmpty()) {
            if (radar != null) radar.setActive(false);

            // Đang tìm target cụ thể mà không thấy trong khung hình
            if (currentTarget != null && now - lastSearchRemind > SEARCH_REMIND_MS) {
                String msg = ctx.getString(R.string.guidance_not_found, currentTarget);
                tts.speak(msg, false);
                lastSearchRemind = now;
                lastSpoken = now;
            }
            return;
        }

        DetectionResult top = results.get(0);
        // Ước lượng kích thước khung hình
        int viewW = 720;
        int viewH = 720;
        if (top.getRight() > 100 || top.getBottom() > 100) {
            viewW = Math.max(viewW, (int) (top.getRight() * 1.1f));
            viewH = Math.max(viewH, (int) (top.getBottom() * 1.1f));
        }

        int level = dist.computeLevel(top, viewW, viewH);
        String direction = dir.compute(ctx, top, viewW, viewH);
        String distText = dist.text(ctx, level);
        String label = top.getLabel() != null ? top.getLabel() : "vật thể";

        if (radar != null) {
            radar.setActive(true);
            radar.setBpm(dist.bpm(level));
        }

        // Tạo khóa trạng thái để tránh lặp
        String directionKey = direction + "|" + level;
        boolean levelChanged = (level != lastLevel);
        boolean directionChanged = !directionKey.equals(lastDirectionKey);
        boolean labelChanged = !label.equalsIgnoreCase(lastLabel);
        boolean timeOk = (now - lastSpoken > MIN_INTERVAL_MS);

        // Quyết định có nói hay không
        boolean shouldSpeak = false;
        if (levelChanged || directionChanged || labelChanged) {
            shouldSpeak = timeOk || levelChanged; // level đổi thì ưu tiên nói sớm hơn
        } else if (timeOk && currentTarget != null) {
            // Vẫn đang theo dõi target → thỉnh thoảng nhắc nhẹ
            shouldSpeak = (now - lastSpoken > MIN_INTERVAL_MS * 2);
        }

        if (!shouldSpeak) return;

        StringBuilder sb = new StringBuilder();

        // Câu mở đầu khi vừa tìm thấy target
        if (currentTarget != null && label.toLowerCase().contains(currentTarget)
                && now - lastFoundAnnounce > FOUND_ANNOUNCE_COOLDOWN) {
            sb.append(ctx.getString(R.string.guidance_found, label)).append(". ");
            lastFoundAnnounce = now;
        } else {
            sb.append(label).append(" ");
        }

        sb.append(direction).append(". ");
        sb.append(distText).append(".");

        String msg = sb.toString().replaceAll("\\s+", " ").trim();
        tts.speak(msg, false);

        // Rung theo khoảng cách
        if (level == GuidanceResult.DISTANCE_FAR) vib.light();
        else if (level == GuidanceResult.DISTANCE_NEARING) vib.medium();
        else vib.strong();

        lastSpoken = now;
        lastLevel = level;
        lastDirectionKey = directionKey;
        lastLabel = label;
    }
}