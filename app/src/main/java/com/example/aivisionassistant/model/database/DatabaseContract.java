package com.example.aivisionassistant.model.database;

public class DatabaseContract {
    public static final String DB_NAME = "scan_history.db";
    public static final int DB_VERSION = 3;

    public static final String TABLE_HISTORY = "scan_history";
    public static final String COL_ID = "id";
    public static final String COL_OBJECT_NAME = "object_name";
    public static final String COL_TIMESTAMP = "timestamp";
    public static final String COL_STATUS = "status";
    public static final String COL_SEARCH_DURATION = "search_duration";
    public static final String COL_CONTEXT = "context_note";
    public static final String COL_CONFIDENCE = "confidence";
    public static final String COL_DIRECTION = "direction";
    public static final String COL_DISTANCE = "distance";
    public static final String COL_SURROUNDINGS = "surroundings";

    public static final String SQL_CREATE_HISTORY =
            "CREATE TABLE " + TABLE_HISTORY + " (" +
                    COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_OBJECT_NAME + " TEXT NOT NULL, " +
                    COL_TIMESTAMP + " INTEGER NOT NULL, " +
                    COL_STATUS + " TEXT, " +
                    COL_SEARCH_DURATION + " REAL, " +
                    COL_CONTEXT + " TEXT, " +
                    COL_CONFIDENCE + " INTEGER, " +
                    COL_DIRECTION + " TEXT, " +
                    COL_DISTANCE + " TEXT, " +
                    COL_SURROUNDINGS + " TEXT)";

    public static final String SQL_DROP_HISTORY =
            "DROP TABLE IF EXISTS " + TABLE_HISTORY;
}