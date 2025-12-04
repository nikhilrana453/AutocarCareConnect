package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class HomeActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    // Header
    private TextView tvWelcome;
    private TextView tvUserName;
    private TextView tvLoginLink;
    private TextView tvRegisterLink;
    private TextView tvBookingCount;   // bookings number under header

    // Quick actions
    private MaterialCardView cardBookService;
    private MaterialCardView cardMyBookings;
    private MaterialCardView cardServices;
    private MaterialCardView cardProfile;

    // Popular services
    private TextView tvPopularSeeAll;

    // Recent booking
    private TextView tvRecentHeading;
    private MaterialCardView cardRecentBooking;
    private TextView tvRecentTitle;
    private TextView tvRecentStatus;
    private TextView tvRecentSubtitle;
    private TextView tvRecentPrice;
    private TextView tvRecentSeeAll;
    private MaterialButton btnRecentGoToBookings;

    // Auth
    private FirebaseAuth auth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        // Decide where to go: admin / mechanic dashboard or normal home
        if (currentUser != null) {
            String uid = currentUser.getUid();

            DatabaseReference roleRef = FirebaseDatabase
                    .getInstance(DB_URL)
                    .getReference("users")
                    .child(uid)
                    .child("role");

            roleRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    String role = snapshot.getValue(String.class);
                    if (role == null) role = "customer";

                    if ("admin".equalsIgnoreCase(role)) {
                        // Go straight to admin dashboard
                        Intent i = new Intent(HomeActivity.this, AdminDashboardActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    } else if ("mechanic".equalsIgnoreCase(role)) {
                        // Go straight to mechanic dashboard
                        Intent i = new Intent(HomeActivity.this, MechanicDashboardActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    } else {
                        // Normal logged-in customer
                        initUi();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    // If anything fails, just show normal home
                    initUi();
                }
            });
        } else {
            // No user logged in → show guest home
            initUi();
        }
    }

    /**
     * Set up the regular Home UI (guest or customer).
     * Called only when we are not redirecting to admin/mechanic dashboard.
     */
    private void initUi() {
        initViews();
        setupHeader();
        setupAuthLinks();
        setupQuickActions();
        setupPopularSection();
        setupRecentBookingSection();
        Nav.setup(this); // bottom nav
    }

    private void initViews() {
        // Header
        tvWelcome      = findViewById(R.id.tv_welcome);
        tvUserName     = findViewById(R.id.tv_user_name);
        tvLoginLink    = findViewById(R.id.tv_login_link);
        tvRegisterLink = findViewById(R.id.tv_register_link);
        tvBookingCount = findViewById(R.id.tv_booking_count);

        // Quick actions
        cardBookService = findViewById(R.id.card_book_service);
        cardMyBookings  = findViewById(R.id.card_my_bookings);
        cardServices    = findViewById(R.id.card_services);
        cardProfile     = findViewById(R.id.card_profile);

        // Popular services
        tvPopularSeeAll = findViewById(R.id.tv_popular_see_all);

        // Recent booking
        tvRecentHeading       = findViewById(R.id.tv_recent_heading);
        cardRecentBooking     = findViewById(R.id.card_recent_booking);
        tvRecentTitle         = findViewById(R.id.tv_recent_title);
        tvRecentStatus        = findViewById(R.id.tv_recent_status);
        tvRecentSubtitle      = findViewById(R.id.tv_recent_subtitle);
        tvRecentPrice         = findViewById(R.id.tv_recent_price);
        tvRecentSeeAll        = findViewById(R.id.tv_recent_see_all);
        btnRecentGoToBookings = findViewById(R.id.btn_recent_go_to_bookings);
    }

    private void setupHeader() {
        tvWelcome.setText("WELCOME BACK,");

        currentUser = auth.getCurrentUser(); // refresh
        if (currentUser != null) {
            String name = currentUser.getDisplayName();
            if (name == null || name.trim().isEmpty()) {
                name = currentUser.getEmail();
            }
            if (name == null || name.trim().isEmpty()) {
                name = "User";
            }
            tvUserName.setText(name);

            // start live booking count for this user
            startBookingCountListener(currentUser.getUid());
        } else {
            tvUserName.setText("Guest");
            if (tvBookingCount != null) {
                tvBookingCount.setText("0");
            }
        }
    }

    private void setupAuthLinks() {
        if (currentUser != null) {
            tvLoginLink.setVisibility(View.GONE);
            tvRegisterLink.setVisibility(View.GONE);
        } else {
            tvLoginLink.setVisibility(View.VISIBLE);
            tvRegisterLink.setVisibility(View.VISIBLE);

            tvLoginLink.setOnClickListener(v -> {
                Intent i = new Intent(HomeActivity.this, Login.class);
                startActivity(i);
            });

            tvRegisterLink.setOnClickListener(v -> {
                Intent i = new Intent(HomeActivity.this, Register.class);
                startActivity(i);
            });
        }
    }

    private void setupQuickActions() {
        // Book Service -> need login
        cardBookService.setOnClickListener(v -> {
            if (!ensureLoggedIn()) return;
            Intent i = new Intent(HomeActivity.this, BookingActivity.class);
            startActivity(i);
        });

        // My Bookings -> need login
        cardMyBookings.setOnClickListener(v -> {
            if (!ensureLoggedIn()) return;
            Intent i = new Intent(HomeActivity.this, MyBookingsActivity.class);
            startActivity(i);
        });

        // Services -> allowed for guest
        cardServices.setOnClickListener(v -> {
            Intent i = new Intent(HomeActivity.this, ServiceListActivity.class);
            startActivity(i);
        });

        // Profile -> need login
        cardProfile.setOnClickListener(v -> {
            if (!ensureLoggedIn()) return;
            Intent i = new Intent(HomeActivity.this, ProfileActivity.class);
            startActivity(i);
        });
    }

    private void setupPopularSection() {
        tvPopularSeeAll.setOnClickListener(v -> {
            Intent i = new Intent(HomeActivity.this, ServiceListActivity.class);
            startActivity(i);
        });
    }

    private void setupRecentBookingSection() {
        if (currentUser == null) {
            // Guest: show card but as "Login to view"
            tvRecentHeading.setText("Recent Booking");

            tvRecentTitle.setText("No bookings yet");
            tvRecentStatus.setText("Login");
            tvRecentStatus.setTextColor(
                    ContextCompat.getColor(this, R.color.text_secondary)
            );
            tvRecentSubtitle.setText("Login to see your upcoming bookings");
            tvRecentPrice.setText("$0.00");

            View.OnClickListener goLogin = v -> ensureLoggedIn();

            tvRecentSeeAll.setOnClickListener(goLogin);
            btnRecentGoToBookings.setOnClickListener(goLogin);
            cardRecentBooking.setOnClickListener(goLogin);
        } else {
            // Logged in: clicking goes to bookings list
            View.OnClickListener openBookings = v -> {
                Intent i = new Intent(HomeActivity.this, MyBookingsActivity.class);
                startActivity(i);
            };

            tvRecentSeeAll.setOnClickListener(openBookings);
            btnRecentGoToBookings.setOnClickListener(openBookings);
            cardRecentBooking.setOnClickListener(openBookings);

            // later you can load real last booking from Firebase and update the texts
        }
    }

    /**
     * Make sure user is logged in before doing restricted actions.
     * @return true if user is logged in, false if redirected to Login.
     */
    private boolean ensureLoggedIn() {
        currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            return true;
        }

        Toast.makeText(this, "Please login to continue", Toast.LENGTH_SHORT).show();
        Intent i = new Intent(HomeActivity.this, Login.class);
        startActivity(i);
        return false;
    }

    /**
     * Live booking count for header.
     */
    private void startBookingCountListener(String uid) {
        if (tvBookingCount == null) return;

        DatabaseReference bookingsRef = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("bookings");

        bookingsRef.orderByChild("userId").equalTo(uid)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        int count = 0;
                        for (DataSnapshot s : snapshot.getChildren()) {
                            String status = s.child("status").getValue(String.class);
                            // ignore cancelled bookings
                            if (status == null || !status.equalsIgnoreCase("cancelled")) {
                                count++;
                            }
                        }
                        tvBookingCount.setText(String.valueOf(count));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        tvBookingCount.setText("0");
                    }
                });
    }
}
