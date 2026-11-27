package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.controller.accessibility.VibrationManager;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.entity.GuidanceResult;
import com.example.aivisionassistant.view.customview.RadarView;

import java.util.List;

public class ObjectGuidanceController {

    private static final long MIN_INTERVAL_MS = 3000L;

    private final Context ctx;
    private final TTSManager tts;
    private final VibrationManager vib;
    private final RadarView radar;
    private final DirectionCalculator dir;
    private final DistanceEstimator dist;

    private long lastSpoken = 0;
    private int lastLevel = -1;

    public ObjectGuidanceController(Context c, TTSManager tts, RadarView radar) {
        this.ctx = c.getApplicationContext();
        this.tts = tts;
        this.vib = new VibrationManager(c);
        this.radar = radar;
        this.dir = new DirectionCalculator();
        this.dist = new DistanceEstimator();
    }

    public void updateResults(List<DetectionResult> results) {
        if (results == null || results.isEmpty()) {
            if (radar != null) radar.setActive(false);
            return;
        }
        DetectionResult top = results.get(0);
        int level = dist.computeLevel(top, 1080, 1920);
        String direction = dir.compute(ctx, top, 1080);
        String distText = dist.text(ctx, level);

        if (radar != null) {
            radar.setActive(true);
            radar.setBpm(dist.bpm(level));
        }

        long now = System.currentTimeMillis();
        if (level != lastLevel || now - lastSpoken > MIN_INTERVAL_MS) {
            String msg = top.getLabel() + ". " + direction + ". " + distText;
            tts.speak(msg, false);
            if (level == GuidanceResult.DISTANCE_FAR) vib.light();
            else if (level == GuidanceResult.DISTANCE_NEARING) vib.medium();
            else vib.strong();
            lastSpoken = now;
            lastLevel = level;
        }
    }
}