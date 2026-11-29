package com.example.aivisionassistant.model.entity;

import com.example.aivisionassistant.utils.DateTimeUtils;

import java.util.Locale;

public class ScanHistory {
    private long id;
    private String objectName;
    private long timestamp;
    private String status;
    private double searchDuration;
    private String contextNote;
    private int confidence;
    private String direction;
    private String distance;
    private String surroundings;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getObjectName() { return objectName; }
    public void setObjectName(String n) { this.objectName = n; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long t) { this.timestamp = t; }
    public String getStatus() { return status; }
    public void setStatus(String s) { this.status = s; }
    public double getSearchDuration() { return searchDuration; }
    public void setSearchDuration(double d) { this.searchDuration = d; }
    public String getContextNote() { return contextNote; }
    public void setContextNote(String c) { this.contextNote = c; }
    public int getConfidence() { return confidence; }
    public void setConfidence(int c) { this.confidence = c; }
    public String getDirection() { return direction; }
    public void setDirection(String d) { this.direction = d; }
    public String getDistance() { return distance; }
    public void setDistance(String d) { this.distance = d; }
    public String getSurroundings() { return surroundings; }
    public void setSurroundings(String s) { this.surroundings = s; }

    /** Câu đọc khi nhắc lại một lần thấy trong quá khứ. Không đọc độ tin cậy. */
    public String toSpokenText() {
        StringBuilder sb = new StringBuilder();
        sb.append("Lần cuối thấy ").append(objectName)
                .append(" lúc ").append(DateTimeUtils.formatTimestampHm(timestamp));
        if (direction != null && !direction.isEmpty()) {
            sb.append(", ở ").append(direction);
        }
        if (distance != null && !distance.isEmpty()) {
            sb.append(", ").append(distance.toLowerCase(Locale.ROOT));
        }
        sb.append(". ");
        if (surroundings != null && !surroundings.isEmpty()) {
            sb.append("Xung quanh có ").append(surroundings).append(".");
        } else {
            sb.append("Xung quanh không thấy vật nào khác.");
        }
        return sb.toString();
    }
}