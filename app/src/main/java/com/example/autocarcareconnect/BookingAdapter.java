// app/src/main/java/com/example/autocarcareconnect/BookingAdapter.java
package com.example.autocarcareconnect;

import android.graphics.Color;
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

public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.VH> {

    public interface Listener {
        void onCancel(@NonNull BookingItem it);
        void onReschedule(@NonNull BookingItem it);
    }

    private final List<BookingItem> items;
    private final Listener listener;

    public BookingAdapter(List<BookingItem> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvGarage, tvWhen, tvPrice, tvBadge;
        Button btnCancel, btnReschedule;

        VH(@NonNull View v) {
            super(v);
            tvTitle       = v.findViewById(R.id.tvTitle);
            tvGarage      = v.findViewById(R.id.tvGarage);
            tvWhen        = v.findViewById(R.id.tvWhen);      // <-- changed
            tvPrice       = v.findViewById(R.id.tvPrice);
            tvBadge       = v.findViewById(R.id.tvBadge);     // <-- changed
            btnCancel     = v.findViewById(R.id.btnCancel);
            btnReschedule = v.findViewById(R.id.btnReschedule);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_booking, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        BookingItem b = items.get(position);

        // Title
        String title = b.service != null && !b.service.isEmpty()
                ? b.service
                : (b.title != null ? b.title : "Service");
        h.tvTitle.setText(title);

        // Garage
        h.tvGarage.setText(b.garage != null ? b.garage : "");

        // Date + time -> tvWhen
        String when = "";
        if (b.date != null) when += b.date;
        if (b.time != null && !b.time.isEmpty()) when += "  " + b.time;
        h.tvWhen.setText(when);

        // Price
        h.tvPrice.setText(String.format(Locale.US, "$%.2f", b.price));

        // Status -> tvBadge
        String status = (b.status == null ? "pending" : b.status.toLowerCase(Locale.US));
        h.tvBadge.setText(status);

        int color;
        switch (status) {
            case "confirmed":   color = Color.parseColor("#0288D1"); break;
            case "in_progress": color = Color.parseColor("#FBC02D"); break;
            case "completed":   color = Color.parseColor("#2E7D32"); break;
            case "cancelled":   color = Color.parseColor("#C62828"); break;
            default:            color = Color.parseColor("#F57C00"); // pending
        }
        h.tvBadge.setTextColor(color);

        // Buttons enable/disable
        boolean isCancelledOrCompleted =
                "cancelled".equals(status) || "completed".equals(status);
        h.btnCancel.setEnabled(!isCancelledOrCompleted);
        h.btnReschedule.setEnabled(!isCancelledOrCompleted);

        float alpha = isCancelledOrCompleted ? 0.4f : 1f;
        h.btnCancel.setAlpha(alpha);
        h.btnReschedule.setAlpha(alpha);

        h.btnCancel.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) {
                listener.onCancel(items.get(pos));
            }
        });

        h.btnReschedule.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) {
                listener.onReschedule(items.get(pos));
            }
        });
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }
}
