// app/src/main/java/com/example/autocarcareconnect/MyBookingsActivity.java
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

import com.example.autocarcareconnect.local.BookingLocalRepository;
import com.example.autocarcareconnect.model.BookingItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.*;

import java.util.ArrayList;
import java.util.List;

public class MyBookingsActivity extends AppCompatActivity implements BookingAdapter.Listener {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private View empty;
    private Button btnAll, btnPending, btnConfirmed, btnCompleted;

    private final List<BookingItem> all = new ArrayList<>();
    private final List<BookingItem> show = new ArrayList<>();
    private BookingAdapter adapter;

    // all | pending | confirmed | completed
    private String filter = "all";

    // local Room repository
    private BookingLocalRepository localRepo;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_my_bookings);

        swipe = findViewById(R.id.swipe);
        rv = findViewById(R.id.rv);
        empty = findViewById(R.id.empty);

        btnAll = findViewById(R.id.btnAll);
        btnPending = findViewById(R.id.btnPending);
        btnConfirmed = findViewById(R.id.btnConfirmed);
        btnCompleted = findViewById(R.id.btnCompleted);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookingAdapter(show, this);
        rv.setAdapter(adapter);

        // init local Room repository
        localRepo = new BookingLocalRepository(getApplicationContext());

        // Filters
        View.OnClickListener f = v -> {
            if (v == btnPending) filter = "pending";
            else if (v == btnConfirmed) filter = "confirmed";
            else if (v == btnCompleted) filter = "completed";
            else filter = "all";
            applyFilter();
        };
        btnAll.setOnClickListener(f);
        btnPending.setOnClickListener(f);
        btnConfirmed.setOnClickListener(f);
        btnCompleted.setOnClickListener(f);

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

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        DatabaseReference ref = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("bookings");

        swipe.setRefreshing(true);

        // structure: /bookings/{bookingId}
        Query q = ref.orderByChild("userId").equalTo(uid);

        q.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                all.clear();
                for (DataSnapshot s : snapshot.getChildren()) {
                    BookingItem it = s.getValue(BookingItem.class);
                    if (it == null) continue;

                    if (it.id == null || it.id.isEmpty()) {
                        it.id = s.getKey();
                    }
                    // newest first
                    all.add(0, it);
                }

                // cache latest online data locally in Room
                if (localRepo != null) {
                    localRepo.saveBookingsForUser(uid, all);
                }

                applyFilter();
                swipe.setRefreshing(false);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                swipe.setRefreshing(false);

                Toast.makeText(MyBookingsActivity.this,
                        "Online fetch failed, showing offline bookings if available.",
                        Toast.LENGTH_LONG).show();

                if (localRepo != null) {
                    localRepo.loadBookingsForUser(uid, items -> {
                        runOnUiThread(() -> {
                            all.clear();
                            if (items != null) {
                                all.addAll(items);   // already ordered by createdAt DESC
                            }
                            applyFilter();
                        });
                    });
                }
            }
        });
    }

    private void applyFilter() {
        show.clear();
        for (BookingItem it : all) {
            String status = nz(it.status).toLowerCase();

            if ("cancelled".equals(status)) {
                // never show cancelled in any tab
                continue;
            }

            if ("all".equals(filter)) {
                show.add(it); // all non-cancelled
            } else if (filter.equalsIgnoreCase(status)) {
                show.add(it);
            }
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(show.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // Adapter callbacks
    @Override
    public void onCancel(@NonNull BookingItem it) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        if (it.id == null || it.id.isEmpty()) {
            Toast.makeText(this, "Cannot cancel: missing id", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseDatabase.getInstance(DB_URL)
                .getReference("bookings")
                .child(it.id)
                .child("status")
                .setValue("cancelled")
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show();
                    load();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
    }

    @Override
    public void onReschedule(@NonNull BookingItem it) {
        Toast.makeText(this, "Reschedule (demo)", Toast.LENGTH_SHORT).show();
        // Later you can navigate to BookingActivity here with extras.
    }
}
