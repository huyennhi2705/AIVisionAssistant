package com.example.aivisionassistant.model.repository;

import com.example.aivisionassistant.model.entity.DetectionResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Cache RAM kết quả detection gần nhất — dùng cho bộ lọc 3-frame
 * và để ObjectDetailFragment đọc nếu mở từ Camera.
 */
public class DetectionRepository {

    private static DetectionRepository instance;
    public static synchronized DetectionRepository getInstance() {
        if (instance == null) instance = new DetectionRepository();
        return instance;
    }

    private final List<DetectionResult> latest = new ArrayList<>();

    public void setLatest(List<DetectionResult> list) {
        latest.clear();
        if (list != null) latest.addAll(list);
    }

    public List<DetectionResult> getLatest() { return new ArrayList<>(latest); }
}