package com.example.autocarcareconnect;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.autocarcareconnect.model.ServiceItem;

import java.util.List;
import java.util.Locale;

public class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.VH> {

    public interface Listener { void onServiceClick(ServiceItem item); }

    private final List<ServiceItem> data;
    private final Listener listener;

    public ServiceAdapter(List<ServiceItem> data, Listener listener) {
        this.data = data;
        this.listener = listener;
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView img;
        TextView tvTitle, tvSub, tvBadge;
        VH(View v) {
            super(v);
            img = v.findViewById(R.id.img);
            tvTitle = v.findViewById(R.id.tvTitle);
            tvSub = v.findViewById(R.id.tvSub);
            tvBadge = v.findViewById(R.id.tvBadge);
        }
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_service, parent, false);
        return new VH(row);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        ServiceItem it = data.get(pos);
        h.tvTitle.setText(it.title);

        String price = String.format(Locale.US, "$%.2f", it.price);
        String sub = (it.garage != null ? it.garage : "—") + " • " + price + " • " + it.durationMin + "m";
        h.tvSub.setText(sub);

        if (it.featured) {
            h.tvBadge.setVisibility(View.VISIBLE);
            h.tvBadge.setText("Featured");
        } else if (it.rating > 4.6) {
            h.tvBadge.setVisibility(View.VISIBLE);
            h.tvBadge.setText("Top rated");
        } else {
            h.tvBadge.setVisibility(View.GONE);
        }

        if (it.image != null && it.image.startsWith("http")) {
            Glide.with(h.img.getContext())
                    .load(it.image)
                    .placeholder(R.drawable.ic_car_placeholder)
                    .into(h.img);
        } else if (it.image != null && !it.image.isEmpty()) {
            int resId = h.img.getResources().getIdentifier(
                    it.image, "drawable", h.img.getContext().getPackageName());
            if (resId != 0) h.img.setImageResource(resId);
            else h.img.setImageResource(R.drawable.ic_car_placeholder);
        } else {
            h.img.setImageResource(R.drawable.ic_car_placeholder);
        }

        h.itemView.setOnClickListener(v -> listener.onServiceClick(it));
    }

    @Override public int getItemCount() { return data.size(); }
}
