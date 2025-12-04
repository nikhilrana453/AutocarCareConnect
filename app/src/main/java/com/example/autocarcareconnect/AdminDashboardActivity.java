package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.Locale;
import java.util.Map;

public class AdminDashboardActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private TextView tvGreeting, tvSubTitle;
    private TextView tvStatUsers, tvStatMechanics,
            tvStatBookings, tvStatPending,
            tvStatRevenue, tvStatServices;
    private ProgressBar progress;

    private LinearLayout rowManageServices, rowManageBookings,
            rowManageUsers, rowManageGarages, rowAddService;
    private Button btnLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        // bottom nav for admin
        Nav.setup(this);

        tvGreeting      = findViewById(R.id.tvGreeting);
        tvSubTitle      = findViewById(R.id.tvSubTitle);
        tvStatUsers     = findViewById(R.id.tvStatUsers);
        tvStatMechanics = findViewById(R.id.tvStatMechanics);
        tvStatBookings  = findViewById(R.id.tvStatBookings);
        tvStatPending   = findViewById(R.id.tvStatPending);
        tvStatRevenue   = findViewById(R.id.tvStatRevenue);
        tvStatServices  = findViewById(R.id.tvStatServices);
        progress        = findViewById(R.id.progress);

        rowManageServices = findViewById(R.id.rowManageServices);
        rowManageBookings = findViewById(R.id.rowManageBookings);
        rowManageUsers    = findViewById(R.id.rowManageUsers);
        rowManageGarages  = findViewById(R.id.rowManageGarages);
        rowAddService     = findViewById(R.id.rowAddService);
        btnLogout         = findViewById(R.id.btnLogout);

        setupHeader();
        setupQuickActions();
        setupLogout();
        loadStats();
    }

    private void setupHeader() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u != null && u.getEmail() != null) {
            tvGreeting.setText("Welcome, " + u.getEmail());
            tvSubTitle.setText("Admin overview for AutoCare Connect");
        } else {
            tvGreeting.setText("Admin Dashboard");
            tvSubTitle.setText("Signed out");
        }
    }

    private void setupQuickActions() {
        rowManageServices.setOnClickListener(v ->
                startActivity(new Intent(this, AdminServicesActivity.class)));

        rowManageBookings.setOnClickListener(v ->
                startActivity(new Intent(this, AdminAllBookingsActivity.class)));

        rowManageUsers.setOnClickListener(v ->
                startActivity(new Intent(this, AdminUsersActivity.class)));

        rowManageGarages.setOnClickListener(v ->
                startActivity(new Intent(this, AdminGaragesActivity.class)));

        if (rowAddService != null) {
            rowAddService.setOnClickListener(v ->
                    startActivity(new Intent(this, AdminAddServiceActivity.class)));
        }
    }

    private void setupLogout() {
        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();

            Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show();

            Intent i = new Intent(this, Login.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        });
    }

    private void loadStats() {
        progress.setVisibility(View.VISIBLE);
        loadUserStats();
    }

    private void loadUserStats() {
        DatabaseReference usersRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users");

        usersRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                int totalUsers = 0;
                int mechanics  = 0;

                for (DataSnapshot s : snapshot.getChildren()) {
                    totalUsers++;
                    String role = s.child("role").getValue(String.class);
                    if (role != null && role.trim().equalsIgnoreCase("mechanic")) {
                        mechanics++;
                    }
                }

                tvStatUsers.setText(String.valueOf(totalUsers));
                tvStatMechanics.setText("Mechanics: " + mechanics);

                // after users loaded, load bookings + services
                loadBookingStats();
                loadServiceStats();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                Toast.makeText(AdminDashboardActivity.this,
                        "Failed to load user stats: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadBookingStats() {
        DatabaseReference bookingsRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("bookings");

        bookingsRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                int totalBookings = 0;
                int pendingBookings = 0;
                double revenue = 0.0;

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object topVal = s.getValue();
                    if (!(topVal instanceof Map)) continue;

                    // ───── Structure 1: /bookings/{bookingId} ─────
                    if (s.hasChild("status") || s.hasChild("date") || s.hasChild("serviceId")) {

                        String status = s.child("status").getValue(String.class);
                        totalBookings++;

                        if (status != null &&
                                status.trim().toLowerCase(Locale.US).startsWith("pend")) {
                            pendingBookings++;
                        }

                        Object priceObj = s.child("price").getValue();
                        if (priceObj instanceof Number) {
                            revenue += ((Number) priceObj).doubleValue();
                        } else if (priceObj instanceof String) {
                            try {
                                revenue += Double.parseDouble((String) priceObj);
                            } catch (NumberFormatException ignore) {}
                        }

                        // ───── Structure 2: /bookings/{userId}/{bookingId} ─────
                    } else {

                        for (DataSnapshot child : s.getChildren()) {

                            // skip meta children like "userId"
                            if ("userId".equals(child.getKey())) {
                                continue;
                            }

                            Object innerVal = child.getValue();
                            if (!(innerVal instanceof Map)) continue;

                            String status = child.child("status").getValue(String.class);
                            totalBookings++;

                            if (status != null &&
                                    status.trim().toLowerCase(Locale.US).startsWith("pend")) {
                                pendingBookings++;
                            }

                            Object priceObj = child.child("price").getValue();
                            if (priceObj instanceof Number) {
                                revenue += ((Number) priceObj).doubleValue();
                            } else if (priceObj instanceof String) {
                                try {
                                    revenue += Double.parseDouble((String) priceObj);
                                } catch (NumberFormatException ignore) {}
                            }
                        }
                    }
                }

                tvStatBookings.setText(String.valueOf(totalBookings));
                tvStatPending.setText("Pending: " + pendingBookings);
                String revenueText = String.format(Locale.US, "$%.2f", revenue);
                tvStatRevenue.setText(revenueText);

                progress.setVisibility(View.GONE);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                Toast.makeText(AdminDashboardActivity.this,
                        "Failed to load bookings: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadServiceStats() {
        DatabaseReference servicesRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("services");

        servicesRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = 0;
                for (DataSnapshot s : snapshot.getChildren()) {
                    count++;
                }
                tvStatServices.setText(String.valueOf(count));
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                // optional stat, so ignore error here
            }
        });
    }
}
