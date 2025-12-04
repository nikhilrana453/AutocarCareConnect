// app/src/main/java/com/example/autocarcareconnect/MechanicJobAdapter.java
package com.example.autocarcareconnect;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.autocarcareconnect.model.BookingItem;

import java.util.List;
import java.util.Locale;

public class MechanicJobAdapter extends RecyclerView.Adapter<MechanicJobAdapter.JobVH> {

    public interface OnStatusChangeListener {
        void onStatusChange(@NonNull BookingItem job, @NonNull String newStatus);
    }

    private final List<BookingItem> items;
    private final OnStatusChangeListener listener;

    public MechanicJobAdapter(List<BookingItem> items,
                              OnStatusChangeListener listener) {
        this.items = items;
        this.listener = listener;
    }

    static class JobVH extends RecyclerView.ViewHolder {
        TextView tvServiceTitle, tvCustomer, tvDateTime, tvGarage, tvStatus;
        Button btnAccept, btnStart, btnComplete;

        JobVH(@NonNull View v) {
            super(v);
            tvServiceTitle = v.findViewById(R.id.tvServiceTitle);
            tvCustomer = v.findViewById(R.id.tvCustomer);
            tvDateTime = v.findViewById(R.id.tvDateTime);
            tvGarage = v.findViewById(R.id.tvGarage);
            tvStatus = v.findViewById(R.id.tvStatus);
            btnAccept = v.findViewById(R.id.btnAccept);
            btnStart = v.findViewById(R.id.btnStart);
            btnComplete = v.findViewById(R.id.btnComplete);
        }
    }

    @NonNull
    @Override
    public JobVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mechanic_job, parent, false);
        return new JobVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull JobVH h, int position) {
        BookingItem b = items.get(position);

        h.tvServiceTitle.setText(
                b.service != null && !b.service.isEmpty()
                        ? b.service : (b.title != null ? b.title : "Service"));

        String customer = b.userEmail != null ? b.userEmail : "";
        h.tvCustomer.setText(customer);

        String when = "";
        if (b.date != null) when += b.date;
        if (b.time != null && !b.time.isEmpty()) when += " " + b.time;
        h.tvDateTime.setText(when);

        h.tvGarage.setText(b.garage != null ? b.garage : "");

        String rawStatus = b.status == null ? "pending" : b.status.toLowerCase(Locale.US);
        if ("accepted".equals(rawStatus)) rawStatus = "confirmed";

        final String status = rawStatus;
        h.tvStatus.setText(status);

        h.btnAccept.setVisibility("pending".equals(status) ? View.VISIBLE : View.GONE);
        h.btnStart.setVisibility("confirmed".equals(status) ? View.VISIBLE : View.GONE);
        h.btnComplete.setVisibility("in_progress".equals(status) ? View.VISIBLE : View.GONE);

        h.btnAccept.setOnClickListener(v -> {
            if (listener != null) listener.onStatusChange(b, "confirmed");
        });
        h.btnStart.setOnClickListener(v -> {
            if (listener != null) listener.onStatusChange(b, "in_progress");
        });
        h.btnComplete.setOnClickListener(v -> {
            if (listener != null) listener.onStatusChange(b, "completed");
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
