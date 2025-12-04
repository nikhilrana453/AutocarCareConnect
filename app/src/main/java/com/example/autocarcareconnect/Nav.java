package com.example.autocarcareconnect;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class Nav {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    // Call this in every Activity after setContentView(...)
    public static void setup(Activity a) {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            setupUserNav(a);
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        FirebaseDatabase.getInstance(DB_URL)
                .getReference("users")
                .child(uid)
                .child("role")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot s) {
                        String role = s.getValue(String.class);

                        if (role == null) {
                            setupUserNav(a);
                            return;
                        }

                        role = role.toLowerCase();

                        switch (role) {
                            case "admin":
                                setupAdminNav(a);
                                break;
                            case "mechanic":
                                setupMechanicNav(a);
                                break;
                            default:
                                setupUserNav(a);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        setupUserNav(a);
                    }
                });
    }

    // ------------------------------------------------------
    // USER NAVIGATION (Home, Services, Bookings, Profile)
    // ------------------------------------------------------
    private static void setupUserNav(Activity a) {
        set(a, R.id.navHome, HomeActivity.class);
        set(a, R.id.navServices, ServiceListActivity.class);
        set(a, R.id.navBookings, MyBookingsActivity.class);
        set(a, R.id.navProfile, ProfileActivity.class);
    }

    // ------------------------------------------------------
    // ADMIN NAVIGATION (Dashboard, Services, Bookings, Users)
    // ------------------------------------------------------
    private static void setupAdminNav(Activity a) {
        set(a, R.id.navAdminHome, AdminDashboardActivity.class);
        set(a, R.id.navAdminServices, AdminServicesActivity.class);
        set(a, R.id.navAdminBookings, AdminAllBookingsActivity.class);
        set(a, R.id.navAdminUsers, AdminUsersActivity.class);
    }

    // ------------------------------------------------------
    // MECHANIC NAVIGATION (Dashboard, Jobs, Schedule, My Services)
    // ------------------------------------------------------
    private static void setupMechanicNav(Activity a) {
        set(a, R.id.navMechHome, MechanicDashboardActivity.class);
        set(a, R.id.navMechJobs, MechanicJobsActivity.class);
        set(a, R.id.navMechSchedule, MechanicScheduleActivity.class);
        set(a, R.id.navMechServices, MechanicMyServicesActivity.class);

        // visually highlight current tab
        highlightActive(a);
    }

    // ------------------------------------------------------
    // HELPER: Safe click mapping
    // ------------------------------------------------------
    private static void set(Activity a, int viewId, Class<?> dest) {
        View v = a.findViewById(viewId);
        if (v == null || dest == null) return;

        Class<?> current = a.getClass();

        v.setOnClickListener(btn -> {
            if (!current.equals(dest)) {
                Intent i = new Intent(a, dest);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                a.startActivity(i);
            }
        });
    }

    // ------------------------------------------------------
    // HELPER: Highlight active mechanic tab (simple alpha change)
    // ------------------------------------------------------
    private static void highlightActive(Activity a) {
        int[] ids = {
                R.id.navMechHome,
                R.id.navMechJobs,
                R.id.navMechSchedule,
                R.id.navMechServices
        };

        Class<?> current = a.getClass();

        for (int id : ids) {
            View tab = a.findViewById(id);
            if (tab == null) continue;

            Class<?> target = getActivityFromTab(id);
            if (target != null && current.equals(target)) {
                tab.setAlpha(1f);      // active
            } else {
                tab.setAlpha(0.5f);    // inactive
            }
        }
    }

    private static Class<?> getActivityFromTab(int id) {
        if (id == R.id.navMechHome) {
            return MechanicDashboardActivity.class;
        } else if (id == R.id.navMechJobs) {
            return MechanicJobsActivity.class;
        } else if (id == R.id.navMechSchedule) {
            return MechanicScheduleActivity.class;
        } else if (id == R.id.navMechServices) {
            return MechanicMyServicesActivity.class;
        } else {
            return null;
        }
    }
}
