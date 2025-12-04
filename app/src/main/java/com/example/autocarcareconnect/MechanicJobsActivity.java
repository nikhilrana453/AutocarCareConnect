// app/src/main/java/com/example/autocarcareconnect/MechanicJobsActivity.java
package com.example.autocarcareconnect;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.autocarcareconnect.model.BookingItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MechanicJobsActivity extends AppCompatActivity
        implements MechanicJobAdapter.OnStatusChangeListener {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private View empty;
    private Button btnAll, btnPending, btnIn, btnComplete;

    private final List<BookingItem> all = new ArrayList<>();
    private final List<BookingItem> show = new ArrayList<>();
    private MechanicJobAdapter adapter;
    // all | pending | in_progress | completed
    private String filter = "all";

    private interface BookingProcessor {
        void process(BookingItem it);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mechanic_jobs);

        swipe = findViewById(R.id.swipeJobs);
        rv = findViewById(R.id.rvJobs);
        empty = findViewById(R.id.emptyJobs);

        btnAll = findViewById(R.id.btnAll);
        btnPending = findViewById(R.id.btnPending);
        btnIn = findViewById(R.id.btnIn);
        btnComplete = findViewById(R.id.btnComplete);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MechanicJobAdapter(show, this);
        rv.setAdapter(adapter);

        // filter buttons
        View.OnClickListener f = v -> {
            if (v == btnPending) filter = "pending";
            else if (v == btnIn) filter = "in_progress";
            else if (v == btnComplete) filter = "completed";
            else filter = "all";
            applyFilter();
        };
        btnAll.setOnClickListener(f);
        btnPending.setOnClickListener(f);
        btnIn.setOnClickListener(f);
        btnComplete.setOnClickListener(f);

        swipe.setOnRefreshListener(this::load);
        load();

        Nav.setup(this);
    }

    private void load() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, "Please log in", Toast.LENGTH_SHORT).show();
            swipe.setRefreshing(false);
            return;
        }

        DatabaseReference ref = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("bookings");

        swipe.setRefreshing(true);

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                all.clear();

                BookingProcessor processor = it -> {
                    if (it == null) return;

                    String status = it.status == null ? "" : it.status.toLowerCase(Locale.US);
                    if ("accepted".equals(status)) status = "confirmed";
                    if ("cancelled".equals(status)) return;    // never show cancelled

                    it.status = status;
                    all.add(0, it); // newest first
                };

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object topVal = s.getValue();

                    if (topVal instanceof Map) {

                        // ───── Structure 1: /bookings/{bookingId} ─────
                        if (s.hasChild("status") || s.hasChild("date") || s.hasChild("serviceId")) {
                            BookingItem it = s.getValue(BookingItem.class);
                            if (it != null) {
                                // bookingId
                                if (it.id == null || it.id.isEmpty()) {
                                    it.id = s.getKey();
                                }
                                // flag as flat structure
                                it.userId = "flat";
                            }
                            processor.process(it);

                            // ───── Structure 2: /bookings/{userId}/{bookingId} ─────
                        } else {
                            for (DataSnapshot child : s.getChildren()) {

                                // skip meta children like "userId"
                                if ("userId".equals(child.getKey())) {
                                    continue;
                                }

                                Object innerVal = child.getValue();
                                if (!(innerVal instanceof Map)) continue;

                                BookingItem it = child.getValue(BookingItem.class);
                                if (it != null) {
                                    // bookingId
                                    it.id = child.getKey();
                                    // parent userId
                                    it.userId = s.getKey();
                                }
                                processor.process(it);
                            }
                        }
                    }
                }

                applyFilter();
                swipe.setRefreshing(false);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                swipe.setRefreshing(false);
                Toast.makeText(MechanicJobsActivity.this,
                        error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFilter() {
        show.clear();
        for (BookingItem it : all) {
            String status = it.status == null ? "" : it.status.toLowerCase(Locale.US);
            if ("all".equals(filter) || filter.equals(status)) {
                show.add(it);
            }
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(show.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // Accept / Start / Complete from adapter
    @Override
    public void onStatusChange(@NonNull BookingItem job, @NonNull String newStatus) {
        if (job.id == null || job.id.isEmpty()) {
            Toast.makeText(this, "Missing job id", Toast.LENGTH_SHORT).show();
            return;
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        String mechId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        String mechName = FirebaseAuth.getInstance().getCurrentUser().getEmail();

        // choose correct path based on structure
        DatabaseReference ref;
        if (job.userId != null && !"flat".equals(job.userId)) {
            // /bookings/{userId}/{bookingId}
            ref = FirebaseDatabase.getInstance(DB_URL)
                    .getReference("bookings")
                    .child(job.userId)
                    .child(job.id);
        } else {
            // /bookings/{bookingId}
            ref = FirebaseDatabase.getInstance(DB_URL)
                    .getReference("bookings")
                    .child(job.id);
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus);
        updates.put("mechanicId", mechId);
        updates.put("mechanicName", mechName);

        ref.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Status updated", Toast.LENGTH_SHORT).show();
                    load();   // refresh list
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
    }
}
