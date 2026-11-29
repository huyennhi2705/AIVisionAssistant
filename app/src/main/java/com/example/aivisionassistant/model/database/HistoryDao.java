package com.example.aivisionassistant.model.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.aivisionassistant.model.entity.ScanHistory;

import java.util.ArrayList;
import java.util.List;

public class HistoryDao {

    private final DatabaseHelper helper;

    public HistoryDao(DatabaseHelper h) { this.helper = h; }

    public long insert(ScanHistory h) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(DatabaseContract.COL_OBJECT_NAME, h.getObjectName());
        cv.put(DatabaseContract.COL_TIMESTAMP, h.getTimestamp());
        cv.put(DatabaseContract.COL_STATUS, h.getStatus());
        cv.put(DatabaseContract.COL_SEARCH_DURATION, h.getSearchDuration());
        cv.put(DatabaseContract.COL_CONTEXT, h.getContextNote());
        cv.put(DatabaseContract.COL_CONFIDENCE, h.getConfidence());
        cv.put(DatabaseContract.COL_DIRECTION, h.getDirection());
        cv.put(DatabaseContract.COL_DISTANCE, h.getDistance());
        cv.put(DatabaseContract.COL_SURROUNDINGS, h.getSurroundings());
        return db.insert(DatabaseContract.TABLE_HISTORY, null, cv);
    }

    public List<ScanHistory> getAll() {
        List<ScanHistory> out = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseContract.TABLE_HISTORY, null, null, null,
                null, null, DatabaseContract.COL_TIMESTAMP + " DESC")) {
            while (c.moveToNext()) out.add(fromCursor(c));
        }
        return out;
    }

    public ScanHistory getById(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseContract.TABLE_HISTORY, null,
                DatabaseContract.COL_ID + "=?", new String[]{String.valueOf(id)},
                null, null, null)) {
            if (c.moveToFirst()) return fromCursor(c);
        }
        return null;
    }

    public int deleteById(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(DatabaseContract.TABLE_HISTORY,
                DatabaseContract.COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public int deleteAll() {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(DatabaseContract.TABLE_HISTORY, null, null);
    }

    public int countSuccess() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + DatabaseContract.TABLE_HISTORY
                + " WHERE " + DatabaseContract.COL_STATUS + "=?", new String[]{"SUCCESS"})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public double averageDuration() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT AVG(" + DatabaseContract.COL_SEARCH_DURATION
                + ") FROM " + DatabaseContract.TABLE_HISTORY, null)) {
            if (c.moveToFirst()) return c.getDouble(0);
        }
        return 0;
    }

    public String mostFound() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT " + DatabaseContract.COL_OBJECT_NAME
                + ", COUNT(*) AS c FROM " + DatabaseContract.TABLE_HISTORY
                + " GROUP BY " + DatabaseContract.COL_OBJECT_NAME
                + " ORDER BY c DESC LIMIT 1", null)) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return null;
    }

    private ScanHistory fromCursor(Cursor c) {
        ScanHistory h = new ScanHistory();
        h.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseContract.COL_ID)));
        h.setObjectName(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_OBJECT_NAME)));
        h.setTimestamp(c.getLong(c.getColumnIndexOrThrow(DatabaseContract.COL_TIMESTAMP)));
        h.setStatus(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_STATUS)));
        h.setSearchDuration(c.getDouble(c.getColumnIndexOrThrow(DatabaseContract.COL_SEARCH_DURATION)));
        h.setContextNote(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_CONTEXT)));
        h.setConfidence(c.getInt(c.getColumnIndexOrThrow(DatabaseContract.COL_CONFIDENCE)));
        h.setDirection(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_DIRECTION)));
        h.setDistance(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_DISTANCE)));
        h.setSurroundings(c.getString(c.getColumnIndexOrThrow(DatabaseContract.COL_SURROUNDINGS)));
        return h;
    }
}