package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.entity.GuidanceResult;

public class DistanceEstimator {

    public int computeLevel(DetectionResult r, int viewWidth, int viewHeight) {
        if (viewWidth <= 0 || viewHeight <= 0) return GuidanceResult.DISTANCE_FAR;
        float ratio = r.getAreaRatio() / (viewWidth * (float) viewHeight);
        if (ratio < 0.05f) return GuidanceResult.DISTANCE_FAR;
        if (ratio < 0.25f) return GuidanceResult.DISTANCE_NEARING;
        return GuidanceResult.DISTANCE_NEAR;
    }

    public String text(Context c, int level) {
        switch (level) {
            case GuidanceResult.DISTANCE_FAR: return c.getString(R.string.guidance_far);
            case GuidanceResult.DISTANCE_NEARING: return c.getString(R.string.guidance_approaching);
            default: return c.getString(R.string.guidance_near);
        }
    }

    public int bpm(int level) {
        switch (level) {
            case GuidanceResult.DISTANCE_FAR: return 40;
            case GuidanceResult.DISTANCE_NEARING: return 90;
            default: return 160;
        }
    }
}