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

import java.util.List;

public class ObjectDetailFragment extends Fragment {

    private long historyId = -1;
    private TextView tvLabel, tvConf, tvDir, tvDist, tvSource, tvTime, tvAnswer;
    private Button btnRepeat, btnAsk;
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
        if (getArguments() != null) historyId = getArguments().getLong("historyId", -1);

        tvLabel  = v.findViewById(R.id.tvDetailLabel);
        tvConf   = v.findViewById(R.id.tvDetailConfidence);
        tvDir    = v.findViewById(R.id.tvDetailDirection);
        tvDist   = v.findViewById(R.id.tvDetailDistance);
        tvSource = v.findViewById(R.id.tvDetailSource);
        tvTime   = v.findViewById(R.id.tvDetailTime);
        tvAnswer = v.findViewById(R.id.tvGeminiAnswer);
        btnRepeat = v.findViewById(R.id.btnRepeat);
        btnAsk   = v.findViewById(R.id.btnAskGemini);

        repo = HistoryRepository.getInstance(requireContext());
        tts = TTSManager.getInstance(requireContext());

        btnRepeat.setOnClickListener(x -> {
            if (current != null) tts.speak(current.toSpokenText(), true);
        });
        btnAsk.setOnClickListener(x -> {
            if (current != null) {
                String q = "Hãy mô tả chi tiết hơn về " + current.getObjectName();
                tts.speak("Đang hỏi AI.", true);
                com.example.aivisionassistant.controller.ai.DetectionManager dm =
                        new com.example.aivisionassistant.controller.ai.DetectionManager(
                                requireContext(),
                                com.example.aivisionassistant.model.repository.SettingsRepository
                                        .getInstance(requireContext()));
                dm.identifyObject(requireContext(), new com.example.aivisionassistant.callback.GeminiCallback() {
                    @Override public void onGeminiSuccess(String text) {
                        if (!isAdded()) return;
                        tvAnswer.setText(text);
                        tts.speak(text, true);
                    }
                    @Override public void onGeminiError(String m) {
                        if (!isAdded()) return;
                        tvAnswer.setText(m);
                        tts.speak(m, true);
                    }
                });
            }
        });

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
        tvConf.setText(getString(R.string.object_detail_confidence) + ": -");
        tvDir.setText(getString(R.string.object_detail_direction) + ": -");
        tvDist.setText(getString(R.string.object_detail_distance) + ": -");
        tvSource.setText(getString(R.string.object_detail_source) + ": "
                + (h.getStatus() != null ? h.getStatus() : "-"));
        tvTime.setText(getString(R.string.object_detail_time) + ": "
                + com.example.aivisionassistant.utils.DateTimeUtils.formatTimestamp(h.getTimestamp()));
    }
}