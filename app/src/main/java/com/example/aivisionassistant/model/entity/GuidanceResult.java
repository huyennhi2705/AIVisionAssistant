package com.example.aivisionassistant.model.entity;

public class GuidanceResult {
    public static final int DISTANCE_FAR = 0;
    public static final int DISTANCE_NEARING = 1;
    public static final int DISTANCE_NEAR = 2;

    public String direction;   // "Lệch trái" / "Thẳng phía trước" / "Lệch phải"
    public int distanceLevel;
    public String spokenText;
    public int vibrateLevel;   // 0..3
    public int radarBpm;       // 30..180
    public boolean targetFound; // đã ổn định
}