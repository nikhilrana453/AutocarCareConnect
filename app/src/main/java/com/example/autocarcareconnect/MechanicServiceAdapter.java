package com.example.autocarcareconnect;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.autocarcareconnect.model.ServiceItem;

import java.util.List;
import java.util.Locale;

public class MechanicServiceAdapter
        extends RecyclerView.Adapter<MechanicServiceAdapter.VH> {

    public interface Listener {
        void onEdit(@NonNull ServiceItem item);
        void onDelete(@NonNull ServiceItem item);
    }

    private final List<ServiceItem> items;
    private final Listener listener;

    public MechanicServiceAdapter(List<ServiceItem> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvGarage, tvPrice, tvDuration, tvCategory, tvStatus;
        Button btnEdit, btnDelete;

        VH(@NonNull View v) {
            super(v);
            tvTitle    = v.findViewById(R.id.tvTitle);
            tvGarage   = v.findViewById(R.id.tvGarage);
            tvPrice    = v.findViewById(R.id.tvPrice);
            tvDuration = v.findViewById(R.id.tvDuration);
            tvCategory = v.findViewById(R.id.tvCategory);
            tvStatus   = v.findViewById(R.id.tvStatus);
            btnEdit    = v.findViewById(R.id.btnEdit);
            btnDelete  = v.findViewById(R.id.btnDelete);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mechanic_service, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ServiceItem s = items.get(position);

        h.tvTitle.setText(s.title != null ? s.title : "Service");
        h.tvGarage.setText(s.garage != null ? s.garage : "");
        h.tvPrice.setText(String.format(Locale.US, "NZ$ %.2f", s.price));
        h.tvDuration.setText(s.durationMin + " min");
        h.tvCategory.setText(s.category != null ? s.category : "Other");

        // status badge from 'active' flag
        boolean active = s.active;
        h.tvStatus.setText(active ? "Active" : "Inactive");
        h.tvStatus.setTextColor(active
                ? Color.parseColor("#2E7D32")   // green
                : Color.parseColor("#C62828")); // red

        h.btnEdit.setOnClickListener(v -> {
            if (listener != null && h.getAdapterPosition() != RecyclerView.NO_POSITION) {
                listener.onEdit(items.get(h.getAdapterPosition()));
            }
        });

        h.btnDelete.setOnClickListener(v -> {
            if (listener != null && h.getAdapterPosition() != RecyclerView.NO_POSITION) {
                listener.onDelete(items.get(h.getAdapterPosition()));
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
