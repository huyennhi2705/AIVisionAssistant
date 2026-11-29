package com.example.aivisionassistant.view.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.ScanHistory;
import com.example.aivisionassistant.utils.DateTimeUtils;

import java.util.ArrayList;
import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {

    public interface Listener {
        void onItemClick(ScanHistory h);
        void onDeleteClick(ScanHistory h);
    }

    private final List<ScanHistory> data = new ArrayList<>();
    private final Listener listener;

    public HistoryAdapter(Listener l) { this.listener = l; }

    public void setData(List<ScanHistory> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ScanHistory s = data.get(position);
        h.tvName.setText(s.getObjectName());
        h.tvTime.setText(DateTimeUtils.formatTimestamp(s.getTimestamp()));
        android.content.Context ctx = h.itemView.getContext();
        h.tvStatus.setText("SUCCESS".equals(s.getStatus())
                ? ctx.getString(R.string.history_status_success)
                : ctx.getString(R.string.history_status_failed));
        h.tvContext.setText(s.getContextNote() == null ? "" : s.getContextNote());

        h.itemView.setOnClickListener(v -> listener.onItemClick(s));
        h.btnDelete.setOnClickListener(v -> listener.onDeleteClick(s));
    }

    @Override
    public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvTime, tvStatus, tvContext;
        Button btnDelete;
        VH(@NonNull View v) {
            super(v);
            tvName = v.findViewById(R.id.tvObjectName);
            tvTime = v.findViewById(R.id.tvTime);
            tvStatus = v.findViewById(R.id.tvStatus);
            tvContext = v.findViewById(R.id.tvContext);
            btnDelete = v.findViewById(R.id.btnDelete);
        }
    }
}