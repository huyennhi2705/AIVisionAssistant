package com.example.aivisionassistant.callback;

import com.example.aivisionassistant.model.entity.ScanHistory;
import java.util.List;

public interface HistoryCallback {
    void onHistoryLoaded(List<ScanHistory> history);
    void onHistoryError(String message);
}