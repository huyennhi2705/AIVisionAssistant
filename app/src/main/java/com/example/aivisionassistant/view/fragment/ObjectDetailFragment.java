package com.example.aivisionassistant.view.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.callback.HistoryCallback;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.model.entity.ScanHistory;
import com.example.aivisionassistant.model.repository.HistoryRepository;
import com.example.aivisionassistant.utils.DateTimeUtils;

import java.util.List;

public class ObjectDetailFragment extends Fragment {

    private long historyId = -1;
    private TextView tvLabel, tvConf, tvDir, tvDist, tvSource, tvTime, tvSurroundings;
    private Button btnRepeat;
    private HistoryRepository repo;
    private TTSManager tts;
    private ScanHistory current;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_object_detail, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        if (getArguments() != null) historyId = getArguments().getLong("objectId", -1);

        tvLabel  = v.findViewById(R.id.tvDetailLabel);
        tvConf   = v.findViewById(R.id.tvDetailConfidence);
        tvDir    = v.findViewById(R.id.tvDetailDirection);
        tvDist   = v.findViewById(R.id.tvDetailDistance);
        tvSource = v.findViewById(R.id.tvDetailSource);
        tvTime   = v.findViewById(R.id.tvDetailTime);
        tvSurroundings = v.findViewById(R.id.tvDetailSurr   oundings);
        btnRepeat = v.findViewById(R.id.btnRepeat);

        repo = HistoryRepository.getInstance(requireContext());
        tts = TTSManager.getInstance(requireContext());

        if (btnRepeat != null) {
            btnRepeat.setOnClickListener(x -> {
                if (current != null) tts.speak(current.toSpokenText(), true);
            });
        }

        if (historyId > 0) loadFromHistory();
    }

    private void loadFromHistory() {
        repo.getAll(new HistoryCallback() {
            @Override public void onHistoryLoaded(List<ScanHistory> list) {
                if (!isAdded()) return;
                for (ScanHistory h : list) {
                    if (h.getId() == historyId) {
                        current = h;
                        bindHistory(h);
                        tts.speak(h.toSpokenText(), true);
                        return;
                    }
                }
            }
            @Override public void onHistoryError(String message) {}
        });
    }

    private void bindHistory(ScanHistory h) {
        tvLabel.setText(h.getObjectName());
        if (tvConf != null) tvConf.setText(getString(R.string.object_detail_confidence)
                + ": " + h.getConfidence() + "%");
        if (tvDir != null) tvDir.setText(getString(R.string.object_detail_direction) + ": "
                + (h.getDirection() != null ? h.getDirection() : "-"));
        if (tvDist != null) tvDist.setText(getString(R.string.object_detail_distance) + ": "
                + (h.getDistance() != null ? h.getDistance() : "-"));
        if (tvSource != null) tvSource.setText(getString(R.string.object_detail_source) + ": Camera");
        if (tvTime != null) tvTime.setText(getString(R.string.object_detail_time) + ": "
                + DateTimeUtils.formatTimestamp(h.getTimestamp()));
        if (tvSurroundings != null) {
            String s = h.getSurroundings();
            tvSurroundings.setText("Xung quanh: "
                    + (s != null && !s.isEmpty() ? s : "không thấy vật nào khác"));
        }
    }
}