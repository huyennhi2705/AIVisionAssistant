package com.example.aivisionassistant.callback;

import com.example.aivisionassistant.model.entity.DetectionResult;
import java.util.List;

public interface DetectionCallback {
    void onDetectionResult(List<DetectionResult> results);
    void onDetectionError(String message);
}