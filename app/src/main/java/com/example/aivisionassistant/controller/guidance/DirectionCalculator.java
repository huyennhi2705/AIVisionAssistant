package com.example.aivisionassistant.controller.guidance;

import android.content.Context;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.DetectionResult;

public class DirectionCalculator {

    public String compute(Context c, DetectionResult r, int viewWidth) {
        if (viewWidth <= 0) return c.getString(R.string.guidance_ahead);
        float ratio = r.getCenterX() / viewWidth;
        if (ratio < 0.35f) return c.getString(R.string.guidance_left);
        if (ratio > 0.65f) return c.getString(R.string.guidance_right);
        return c.getString(R.string.guidance_ahead);
    }
}