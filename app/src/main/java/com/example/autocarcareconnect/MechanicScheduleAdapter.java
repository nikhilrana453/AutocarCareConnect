// app/src/main/java/com/example/autocarcareconnect/MechanicScheduleAdapter.java
package com.example.autocarcareconnect;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.autocarcareconnect.model.BookingItem;

import java.util.List;
import java.util.Locale;

public class MechanicScheduleAdapter
        extends RecyclerView.Adapter<MechanicScheduleAdapter.VH> {

    private final List<BookingItem> items;

    public MechanicScheduleAdapter(List<BookingItem> items) {
        this.items = items;
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvGarage, tvDate, tvTime, tvCustomer, tvStatus;
        VH(@NonNull View v) {
            super(v);
            tvTitle    = v.findViewById(R.id.tvTitle);
            tvGarage   = v.findViewById(R.id.tvGarage);
            tvDate     = v.findViewById(R.id.tvDate);
            tvTime     = v.findViewById(R.id.tvTime);
            tvCustomer = v.findViewById(R.id.tvCustomer);
            tvStatus   = v.findViewById(R.id.tvStatus);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mechanic_schedule, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        BookingItem b = items.get(position);

        String title = b.service != null && !b.service.isEmpty()
                ? b.service
                : (b.title != null ? b.title : "Service");
        h.tvTitle.setText(title);

        h.tvGarage.setText(b.garage != null ? b.garage : "");

        h.tvDate.setText(b.date != null ? b.date : "");
        h.tvTime.setText(b.time != null ? b.time : "");

        String customerEmail = b.userEmail != null ? b.userEmail : "Customer";
        h.tvCustomer.setText("Customer: " + customerEmail);

        String status = b.status == null ? "pending" : b.status.toLowerCase(Locale.US);
        h.tvStatus.setText(status);

        int color;
        switch (status) {
            case "confirmed":  color = Color.parseColor("#0288D1"); break;
            case "in_progress":color = Color.parseColor("#FBC02D"); break;
            case "completed":  color = Color.parseColor("#2E7D32"); break;
            case "cancelled":  color = Color.parseColor("#C62828"); break;
            default:           color = Color.parseColor("#F57C00"); // pending
        }
        h.tvStatus.setTextColor(color);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
