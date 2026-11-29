package com.example.aivisionassistant.view.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.callback.HistoryCallback;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.model.entity.ScanHistory;
import com.example.aivisionassistant.model.repository.HistoryRepository;
import com.example.aivisionassistant.view.adapter.HistoryAdapter;
import com.example.aivisionassistant.view.navigation.NavigationManager;

import java.util.List;

public class HistoryFragment extends Fragment {

    private RecyclerView recycler;
    private TextView tvEmpty, tvStatSuccess, tvStatAvg, tvStatMost;
    private Button btnDeleteAll;
    private HistoryAdapter adapter;
    private HistoryRepository repo;
    private TTSManager tts;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_history, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        recycler = v.findViewById(R.id.recyclerHistory);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        tvStatSuccess = v.findViewById(R.id.tvStatSuccess);
        tvStatAvg = v.findViewById(R.id.tvStatAvg);
        tvStatMost = v.findViewById(R.id.tvStatMost);
        btnDeleteAll = v.findViewById(R.id.btnDeleteAll);

        repo = HistoryRepository.getInstance(requireContext());
        tts = TTSManager.getInstance(requireContext());
        // Lấy NavController từ Fragment hiện tại
        androidx.navigation.NavController navController = androidx.navigation.Navigation.findNavController(v);
        NavigationManager nav = new NavigationManager(navController);
        adapter = new HistoryAdapter(new HistoryAdapter.Listener() {
            @Override
            public void onItemClick(ScanHistory h) {
                tts.speak(h.toSpokenText(), true);
                nav .goObjectDetail(h.getId());
            }
            @Override
            public void onDeleteClick(ScanHistory h) {
                repo.deleteById(h.getId(), new HistoryCallback() {
                    @Override public void onHistoryLoaded(List<ScanHistory> x) { refresh(); }
                    @Override public void onHistoryError(String m) {}
                });
            }
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        btnDeleteAll.setOnClickListener(x -> new AlertDialog.Builder(requireContext())
                .setMessage(R.string.history_delete_confirm)
                .setPositiveButton(R.string.common_yes, (d, w) ->
                        repo.deleteAll(new HistoryCallback() {
                            @Override public void onHistoryLoaded(List<ScanHistory> x) { refresh(); }
                            @Override public void onHistoryError(String m) {}
                        }))
                .setNegativeButton(R.string.common_no, null)
                .show());

        refresh();
    }

    private void refresh() {
        repo.getAll(new HistoryCallback() {
            @Override public void onHistoryLoaded(List<ScanHistory> list) {
                if (!isAdded()) return;
                adapter.setData(list);
                tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                recycler.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
            }
            @Override public void onHistoryError(String message) {}
        });
        repo.getStatistics((success, avg, top) -> {
            if (!isAdded()) return;
            tvStatSuccess.setText(getString(R.string.history_stat_success_count) + ": " + success);
            tvStatAvg.setText(getString(R.string.history_stat_avg_time) + ": "
                    + String.format(java.util.Locale.US, "%.1fs", avg));
            tvStatMost.setText(getString(R.string.history_stat_most_found) + ": "
                    + (top == null ? "-" : top));
        });
    }
}