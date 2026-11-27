package com.example.aivisionassistant.model.entity;

import com.example.aivisionassistant.utils.DateTimeUtils;

public class ScanHistory {
    private long id;
    private String objectName;
    private long timestamp;
    private String status;
    private double searchDuration;
    private String contextNote;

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

    public String toSpokenText() {
        String t = DateTimeUtils.formatTimestampHm(timestamp);
        String ctx = (contextNote == null || contextNote.isEmpty()) ? "" : ", " + contextNote;
        return "Lần cuối thấy " + objectName + " lúc " + t + ctx + ".";
    }
}