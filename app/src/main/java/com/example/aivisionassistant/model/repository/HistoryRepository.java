package com.example.aivisionassistant.model.repository;

import android.content.Context;

import com.example.aivisionassistant.callback.HistoryCallback;
import com.example.aivisionassistant.model.database.DatabaseHelper;
import com.example.aivisionassistant.model.database.HistoryDao;
import com.example.aivisionassistant.model.entity.ScanHistory;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryRepository {

    public interface StatsCallback {
        void onStats(int successCount, double avgDuration, String mostFound);
    }

    private static HistoryRepository instance;
    private final HistoryDao dao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public static synchronized HistoryRepository getInstance(Context c) {
        if (instance == null) instance = new HistoryRepository(c.getApplicationContext());
        return instance;
    }

    private HistoryRepository(Context c) {
        dao = new HistoryDao(DatabaseHelper.getInstance(c));
    }

    public void insert(ScanHistory h) {
        executor.execute(() -> dao.insert(h));
    }

    public void getAll(HistoryCallback cb) {
        executor.execute(() -> {
            try {
                List<ScanHistory> list = dao.getAll();
                cb.onHistoryLoaded(list);
            } catch (Exception e) {
                cb.onHistoryError(e.getMessage());
            }
        });
    }

    public void deleteById(long id, HistoryCallback cb) {
        executor.execute(() -> {
            dao.deleteById(id);
            cb.onHistoryLoaded(dao.getAll());
        });
    }

    public void deleteAll(HistoryCallback cb) {
        executor.execute(() -> {
            dao.deleteAll();
            cb.onHistoryLoaded(dao.getAll());
        });
    }

    public void getStatistics(StatsCallback cb) {
        executor.execute(() -> {
            int success = dao.countSuccess();
            double avg = dao.averageDuration();
            String most = dao.mostFound();
            cb.onStats(success, avg, most);
        });
    }
}