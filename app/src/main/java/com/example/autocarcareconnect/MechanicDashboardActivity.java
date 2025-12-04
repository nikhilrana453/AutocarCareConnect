package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.autocarcareconnect.model.BookingItem;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public class MechanicDashboardActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private TextView tvMechGreeting, tvMechSubtitle, tvMechLogout;
    private TextView tvJobsToday, tvPending, tvInProgress, tvCompletedToday;
    private TextView tvEarningsToday, tvNextJob;

    private MaterialCardView cardMechJobs, cardMechSchedule, cardMechServices, cardMechAddService;

    private String todayStr;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mechanic_dashboard);

        Nav.setup(this);

        tvMechGreeting = findViewById(R.id.tvMechGreeting);
        tvMechSubtitle = findViewById(R.id.tvMechSubtitle);
        tvMechLogout   = findViewById(R.id.tvMechLogout);

        tvJobsToday      = findViewById(R.id.tvJobsToday);
        tvPending        = findViewById(R.id.tvPending);
        tvInProgress     = findViewById(R.id.tvInProgress);
        tvCompletedToday = findViewById(R.id.tvCompletedToday);
        tvEarningsToday  = findViewById(R.id.tvEarningsToday);
        tvNextJob        = findViewById(R.id.tvNextJob);

        cardMechJobs       = findViewById(R.id.cardMechJobs);
        cardMechSchedule   = findViewById(R.id.cardMechSchedule);
        cardMechServices   = findViewById(R.id.cardMechServices);
        cardMechAddService = findViewById(R.id.cardMechAddService);

        // Mechanic-style greeting
        String email = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getEmail()
                : null;

        String name = (email != null && !email.isEmpty()) ? email : "Mechanic";
        tvMechGreeting.setText("Ready for today’s jobs, " + name + "?");
        tvMechSubtitle.setText("Garage dashboard • jobs, schedule & earnings");

        // Quick actions
        cardMechJobs.setOnClickListener(v ->
                startActivity(new Intent(this, MechanicJobsActivity.class)));

        cardMechSchedule.setOnClickListener(v ->
                startActivity(new Intent(this, MechanicScheduleActivity.class)));

        cardMechServices.setOnClickListener(v ->
                startActivity(new Intent(this, MechanicMyServicesActivity.class)));

        cardMechAddService.setOnClickListener(v ->
                startActivity(new Intent(this, MechanicAddServiceActivity.class)));

        // LOGOUT BUTTON (same logic as user dashboard)
        tvMechLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, HomeActivity.class));
            // back to router/landing
            finish();
        });

        todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        loadStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // refresh stats every time we return to dashboard
        todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        loadStats();
    }

    private void loadStats() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        final String mechId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("bookings");

        final int[] jobsToday      = {0};
        final int[] pending        = {0};
        final int[] inProgress     = {0};
        final int[] completedTotal = {0};   // lifetime completed
        final double[] earnings    = {0.0}; // lifetime revenue
        final BookingItem[] nextUpcoming = {null};

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object topVal = s.getValue();
                    if (!(topVal instanceof Map)) {
                        continue;
                    }

                    // structure 1: /bookings/{bookingId}
                    if (s.hasChild("status") || s.hasChild("date") || s.hasChild("serviceId")) {
                        BookingItem it = s.getValue(BookingItem.class);
                        applyBookingToStats(it, mechId,
                                jobsToday, pending, inProgress, completedTotal,
                                earnings, nextUpcoming);
                    } else {
                        // structure 2: /bookings/{userId}/{bookingId}
                        for (DataSnapshot child : s.getChildren()) {
                            Object innerVal = child.getValue();
                            if (!(innerVal instanceof Map)) continue;
                            BookingItem it = child.getValue(BookingItem.class);
                            applyBookingToStats(it, mechId,
                                    jobsToday, pending, inProgress, completedTotal,
                                    earnings, nextUpcoming);
                        }
                    }
                }

                tvJobsToday.setText(String.valueOf(jobsToday[0]));
                tvPending.setText(String.valueOf(pending[0]));
                tvInProgress.setText(String.valueOf(inProgress[0]));
                tvCompletedToday.setText(String.valueOf(completedTotal[0]));
                tvEarningsToday.setText(String.format(Locale.US, "$%.2f", earnings[0]));

                if (nextUpcoming[0] != null) {
                    BookingItem n = nextUpcoming[0];
                    String label = "";
                    if (n.date != null) label += n.date;
                    if (n.time != null && !n.time.isEmpty()) label += " " + n.time;
                    String serviceTitle = n.service != null && !n.service.isEmpty()
                            ? n.service
                            : (n.title != null ? n.title : "Job");
                    if (!label.isEmpty()) label += " • ";
                    label += serviceTitle;
                    tvNextJob.setText(label);
                } else {
                    tvNextJob.setText("No upcoming job");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(MechanicDashboardActivity.this,
                        error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyBookingToStats(BookingItem it,
                                     String mechId,
                                     int[] jobsToday,
                                     int[] pending,
                                     int[] inProgress,
                                     int[] completedTotal,
                                     double[] earnings,
                                     BookingItem[] nextUpcoming) {
        if (it == null) return;
        if (it.mechanicId == null || !mechId.equals(it.mechanicId)) return;

        String status = it.status == null ? "pending"
                : it.status.toLowerCase(Locale.US);

        // normalise legacy value
        if ("accepted".equals(status)) status = "confirmed";

        boolean isCancelled = "cancelled".equals(status);
        boolean isToday = it.date != null && todayStr.equals(it.date);

        if (!isCancelled) {
            if (isToday) {
                jobsToday[0]++;
            }

            if ("pending".equals(status)) {
                pending[0]++;
            } else if ("in_progress".equals(status)) {
                inProgress[0]++;
            } else if ("completed".equals(status)) {
                completedTotal[0]++;
                earnings[0] += it.price;
            }
        }

        // pick nearest upcoming job (date >= today)
        if (it.date != null && it.date.compareTo(todayStr) >= 0 && !isCancelled) {
            String newKey = (it.date == null ? "" : it.date) +
                    " " + (it.time == null ? "" : it.time);

            if (nextUpcoming[0] == null) {
                nextUpcoming[0] = it;
            } else {
                BookingItem current = nextUpcoming[0];
                String curKey = (current.date == null ? "" : current.date) +
                        " " + (current.time == null ? "" : current.time);
                if (newKey.compareTo(curKey) < 0) {
                    nextUpcoming[0] = it;
                }
            }
        }
    }
}
