package com.example.autocarcareconnect;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminAllBookingsActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private ProgressBar progress;
    private TextView tvEmpty;
    private RecyclerView rv;
    private Button btnAll, btnPending, btnConfirmed, btnCompleted;
    private EditText etSearch;

    // full list from DB
    private final List<BookingRow> allRows = new ArrayList<>();
    // filtered + searched list
    private final List<BookingRow> shownRows = new ArrayList<>();
    private BookingAdapter adapter;

    private String currentFilter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_all_bookings);

        // bottom admin nav
        Nav.setup(this);

        progress   = findViewById(R.id.progress);
        tvEmpty    = findViewById(R.id.tvEmpty);
        rv         = findViewById(R.id.rvBookings);
        etSearch   = findViewById(R.id.etSearchBookings);
        btnAll     = findViewById(R.id.btnAll);
        btnPending = findViewById(R.id.btnPending);
        btnConfirmed = findViewById(R.id.btnConfirmed);
        btnCompleted = findViewById(R.id.btnCompleted);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookingAdapter(shownRows);
        rv.setAdapter(adapter);

        btnAll.setOnClickListener(v -> applyFilter("all"));
        btnPending.setOnClickListener(v -> applyFilter("pending"));
        btnConfirmed.setOnClickListener(v -> applyFilter("confirmed"));
        btnCompleted.setOnClickListener(v -> applyFilter("completed"));

        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    applyFilter(currentFilter);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        loadAllBookings();
    }

    private void loadAllBookings() {
        progress.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        allRows.clear();
        shownRows.clear();
        adapter.notifyDataSetChanged();

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("bookings");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                progress.setVisibility(View.GONE);
                allRows.clear();

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object topVal = s.getValue();
                    if (!(topVal instanceof Map)) continue;

                    // ───── Structure 1: /bookings/{bookingId} ─────
                    if (s.hasChild("status") || s.hasChild("date") || s.hasChild("serviceId")) {

                        BookingRow row = buildRowFromNode("flat", s.getKey(), s);
                        allRows.add(row);

                        // ───── Structure 2: /bookings/{userId}/{bookingId} ─────
                    } else {
                        String uid = s.getKey();
                        for (DataSnapshot child : s.getChildren()) {

                            // skip meta children like "userId"
                            if ("userId".equals(child.getKey())) {
                                continue;
                            }

                            Object innerVal = child.getValue();
                            if (!(innerVal instanceof Map)) continue;

                            BookingRow row = buildRowFromNode(uid, child.getKey(), child);
                            allRows.add(row);
                        }
                    }
                }

                applyFilter(currentFilter);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                tvEmpty.setText("Error: " + error.getMessage());
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private BookingRow buildRowFromNode(String uid, String bookingId, DataSnapshot node) {
        BookingRow row = new BookingRow();
        row.uid       = uid;
        row.bookingId = bookingId;
        row.service   = node.child("service").getValue(String.class);
        row.garage    = node.child("garage").getValue(String.class);
        row.date      = node.child("date").getValue(String.class);
        row.time      = node.child("time").getValue(String.class);
        row.status    = node.child("status").getValue(String.class);
        row.userEmail = node.child("userEmail").getValue(String.class);

        // try different keys for image URL – change these if your key is different
        String img = node.child("serviceImage").getValue(String.class);
        if (img == null) img = node.child("image").getValue(String.class);
        if (img == null) img = node.child("serviceImageUrl").getValue(String.class);
        row.imageUrl = img;

        return row;
    }

    /** Filter + search logic */
    private void applyFilter(String type) {
        currentFilter = type;
        shownRows.clear();

        String q = "";
        if (etSearch != null && etSearch.getText() != null) {
            q = etSearch.getText().toString().toLowerCase(Locale.US).trim();
        }

        for (BookingRow row : allRows) {
            String s = row.status == null ? "" :
                    row.status.toLowerCase(Locale.US).trim();

            boolean statusMatch;
            switch (type) {
                case "pending":
                    statusMatch = s.startsWith("pend");
                    break;
                case "confirmed":
                    statusMatch = s.startsWith("confirm");
                    break;
                case "completed":
                    statusMatch = s.startsWith("complet");
                    break;
                case "all":
                default:
                    statusMatch = true;
            }

            if (!statusMatch) continue;

            if (!q.isEmpty()) {
                String service = row.service != null ? row.service.toLowerCase(Locale.US) : "";
                String garage  = row.garage != null ? row.garage.toLowerCase(Locale.US) : "";
                String email   = row.userEmail != null ? row.userEmail.toLowerCase(Locale.US) : "";

                if (!service.contains(q) && !garage.contains(q) && !email.contains(q)) {
                    continue;
                }
            }

            shownRows.add(row);
        }

        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(shownRows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showBookingOptions(BookingRow row) {
        if (row.uid == null || row.bookingId == null) return;

        CharSequence[] options = {"Update status", "Delete booking", "Cancel"};
        new AlertDialog.Builder(this)
                .setTitle("Booking options")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showUpdateStatusDialog(row);
                    } else if (which == 1) {
                        confirmDeleteBooking(row);
                    }
                })
                .show();
    }

    private void showUpdateStatusDialog(BookingRow row) {
        final EditText et = new EditText(this);
        et.setHint("Status (pending / confirmed / completed)");
        et.setText(row.status != null ? row.status : "");
        et.setSelection(et.getText().length());

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        et.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("Update status")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String status = et.getText().toString().trim();
                    if (status.isEmpty()) {
                        Toast.makeText(this, "Status required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    DatabaseReference bookingRef;

                    if ("flat".equals(row.uid)) {
                        // /bookings/{bookingId}
                        bookingRef = FirebaseDatabase.getInstance(DB_URL)
                                .getReference("bookings")
                                .child(row.bookingId);
                    } else {
                        // /bookings/{userId}/{bookingId}
                        bookingRef = FirebaseDatabase.getInstance(DB_URL)
                                .getReference("bookings")
                                .child(row.uid)
                                .child(row.bookingId);
                    }

                    bookingRef.child("status").setValue(status)
                            .addOnCompleteListener(task -> {
                                if (task.isSuccessful()) {
                                    Toast.makeText(this, "Status updated", Toast.LENGTH_SHORT).show();
                                    loadAllBookings();
                                } else {
                                    Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteBooking(BookingRow row) {
        new AlertDialog.Builder(this)
                .setTitle("Delete booking")
                .setMessage("Delete this booking for " +
                        (row.service != null ? row.service : "service") + "?")
                .setPositiveButton("Delete", (d, w) -> {

                    DatabaseReference bookingRef;

                    if ("flat".equals(row.uid)) {
                        // /bookings/{bookingId}
                        bookingRef = FirebaseDatabase.getInstance(DB_URL)
                                .getReference("bookings")
                                .child(row.bookingId);
                    } else {
                        // /bookings/{userId}/{bookingId}
                        bookingRef = FirebaseDatabase.getInstance(DB_URL)
                                .getReference("bookings")
                                .child(row.uid)
                                .child(row.bookingId);
                    }

                    bookingRef.removeValue();
                    Toast.makeText(this, "Booking deleted", Toast.LENGTH_SHORT).show();
                    loadAllBookings();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // simple row model for RecyclerView
    static class BookingRow {
        String uid;       // "flat" or actual userId
        String bookingId;
        String service;
        String garage;
        String date;
        String time;
        String status;
        String userEmail;
        String imageUrl;   // NEW
    }

    class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.VH> {

        private final List<BookingRow> data;

        BookingAdapter(List<BookingRow> data) {
            this.data = data;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_admin_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            BookingRow row = data.get(pos);

            String title = "";
            if (row.service != null) title += row.service;
            if (row.garage != null && !row.garage.isEmpty()) {
                title += (title.isEmpty() ? "" : " • ") + row.garage;
            }
            if (title.isEmpty()) title = "Booking";

            String sub = "";
            if (row.date != null && !row.date.isEmpty()) sub += row.date;
            if (row.time != null && !row.time.isEmpty()) sub += " " + row.time;
            if (row.userEmail != null && !row.userEmail.isEmpty()) {
                sub += "   •   " + row.userEmail;
            } else if (row.uid != null && !"flat".equals(row.uid)) {
                sub += "   •   UID: " + row.uid;
            }
            if (row.status != null && !row.status.isEmpty()) {
                sub += "   •   Status: " + row.status;
            }

            h.title.setText(title);
            h.subtitle.setText(sub);

            // load image if we have one
            if (row.imageUrl != null && row.imageUrl.startsWith("http")) {
                Glide.with(h.itemView.getContext())
                        .load(row.imageUrl)
                        .placeholder(R.drawable.ic_services)
                        .error(R.drawable.ic_services)
                        .into(h.icon);
            } else {
                h.icon.setImageResource(R.drawable.ic_services);
            }

            h.itemView.setOnClickListener(v -> showBookingOptions(row));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView title, subtitle;
            ImageView icon;

            VH(@NonNull View v) {
                super(v);
                title   = v.findViewById(R.id.tvTitleAdminRow);
                subtitle= v.findViewById(R.id.tvSubtitleAdminRow);
                icon    = v.findViewById(R.id.ivIconAdminRow);
            }
        }
    }
}
