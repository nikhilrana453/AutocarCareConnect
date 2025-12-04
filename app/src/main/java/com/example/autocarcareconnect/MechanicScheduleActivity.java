// app/src/main/java/com/example/autocarcareconnect/MechanicScheduleActivity.java
package com.example.autocarcareconnect;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MechanicScheduleActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private TextView tvEmpty;

    private final List<BookingItem> items = new ArrayList<>();
    private MechanicScheduleAdapter adapter;

    private String todayStr;

    private interface BookingFilter {
        BookingItem filter(BookingItem it);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mechanic_schedule);

        swipe = findViewById(R.id.swipeSchedule);
        rv = findViewById(R.id.rvSchedule);
        tvEmpty = findViewById(R.id.emptySchedule);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MechanicScheduleAdapter(items);
        rv.setAdapter(adapter);

        todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date());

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

        final String mechId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        DatabaseReference ref = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("bookings");

        swipe.setRefreshing(true);

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();

                BookingFilter filter = it -> {
                    if (it == null) return null;

                    // only this mechanic's jobs
                    if (it.mechanicId == null || !mechId.equals(it.mechanicId)) {
                        return null;
                    }

                    String status = it.status == null ? "" : it.status.toLowerCase(Locale.US);
                    if ("accepted".equals(status)) status = "confirmed";

                    // schedule: pending + confirmed + in_progress (no completed / cancelled)
                    if (!"pending".equals(status)
                            && !"confirmed".equals(status)
                            && !"in_progress".equals(status)) {
                        return null;
                    }

                    if (it.date == null) return null;
                    if (it.date.compareTo(todayStr) < 0) return null; // upcoming only

                    it.status = status;
                    return it;
                };

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object topVal = s.getValue();

                    if (topVal instanceof Map) {
                        if (s.hasChild("status") || s.hasChild("date") || s.hasChild("serviceId")) {
                            BookingItem it = s.getValue(BookingItem.class);
                            if (it != null && (it.id == null || it.id.isEmpty())) {
                                it.id = s.getKey();
                            }
                            BookingItem filtered = filter.filter(it);
                            if (filtered != null) items.add(filtered);
                        } else {
                            for (DataSnapshot child : s.getChildren()) {
                                Object innerVal = child.getValue();
                                if (!(innerVal instanceof Map)) continue;

                                BookingItem it = child.getValue(BookingItem.class);
                                if (it != null && (it.id == null || it.id.isEmpty())) {
                                    it.id = child.getKey();
                                }
                                BookingItem filtered = filter.filter(it);
                                if (filtered != null) items.add(filtered);
                            }
                        }
                    }
                }

                // sort by date + time ascending (like a calendar)
                Collections.sort(items, new Comparator<BookingItem>() {
                    @Override
                    public int compare(BookingItem a, BookingItem b) {
                        String aKey = (a.date == null ? "" : a.date) +
                                " " + (a.time == null ? "" : a.time);
                        String bKey = (b.date == null ? "" : b.date) +
                                " " + (b.time == null ? "" : b.time);
                        return aKey.compareTo(bKey);
                    }
                });

                adapter.notifyDataSetChanged();
                tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                swipe.setRefreshing(false);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                swipe.setRefreshing(false);
                Toast.makeText(MechanicScheduleActivity.this,
                        error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}
