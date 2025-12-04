package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Register extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    // Single admin UID (only this user is treated as admin)
    private static final String ADMIN_UID = "nSpeQxPWcLS5VNwIt1QwxwTmVYD3";

    private EditText etName, etPhone, etEmail, etPassword, etCarMake, etCarModel, etPlate;
    private Spinner spRole;
    private ProgressBar progress;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_register);

        FirebaseApp.initializeApp(this);
        auth = FirebaseAuth.getInstance();

        // Inputs
        etName     = findViewById(R.id.etName);
        etPhone    = findViewById(R.id.etPhone);
        etEmail    = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etCarMake  = findViewById(R.id.etCarMake);
        etCarModel = findViewById(R.id.etCarModel);
        etPlate    = findViewById(R.id.etPlate);
        spRole     = findViewById(R.id.spRole);
        progress   = findViewById(R.id.progress);

        // Roles spinner (values from res/values/arrays.xml -> R.array.roles)
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.roles, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spRole.setAdapter(adapter);

        // Register button
        findViewById(R.id.btnRegister).setOnClickListener(v -> doRegister());

        // “Already have an account? Login”
        TextView tvGoLogin = findViewById(R.id.tvGoLogin);
        if (tvGoLogin != null) {
            tvGoLogin.setOnClickListener(v -> {
                startActivity(new Intent(Register.this, Login.class));
                finish();
            });
        }
    }

    private void doRegister() {
        String name  = text(etName);
        String phone = text(etPhone);
        String email = text(etEmail);
        String pass  = text(etPassword);
        String make  = text(etCarMake);
        String model = text(etCarModel);
        String plate = text(etPlate).toUpperCase(Locale.US);

        String role = spRole.getSelectedItem() == null
                ? "customer"
                : spRole.getSelectedItem().toString().trim().toLowerCase(Locale.US);

        // Optional safety: nobody can choose “admin” from spinner
        if ("admin".equals(role)) {
            role = "customer";
        }

        // Basic validation
        if (TextUtils.isEmpty(name)) {
            etName.setError("Required");
            etName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Required");
            etEmail.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(pass) || pass.length() < 6) {
            etPassword.setError("Min 6 characters");
            etPassword.requestFocus();
            return;
        }

        progress.setVisibility(View.VISIBLE);

        String finalRole1 = role;
        auth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener(t -> {
                    if (!t.isSuccessful()) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(this,
                                t.getException() != null ? t.getException().getMessage() : "Auth failed",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    FirebaseUser user = auth.getCurrentUser();
                    String uid = user != null ? user.getUid() : null;
                    if (uid == null) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(this, "No UID returned", Toast.LENGTH_LONG).show();
                        return;
                    }

                    // role must be final/effectively final for lambdas
                    final String finalRole = finalRole1;

                    Map<String, Object> profile = new HashMap<>();
                    profile.put("name", name);
                    profile.put("email", email);
                    profile.put("role", finalRole);   // usually "customer" or "mechanic"
                    profile.put("phone", phone);
                    profile.put("carMake", make);
                    profile.put("carModel", model);
                    profile.put("plate", plate);

                    FirebaseDatabase.getInstance(DB_URL)
                            .getReference("users").child(uid)
                            .setValue(profile)
                            .addOnCompleteListener(save -> {
                                progress.setVisibility(View.GONE);
                                if (save.isSuccessful()) {
                                    Toast.makeText(this, "Registered successfully", Toast.LENGTH_SHORT).show();
                                    openDashboardForRole(finalRole);
                                } else {
                                    Toast.makeText(this, "Profile save failed", Toast.LENGTH_LONG).show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                progress.setVisibility(View.GONE);
                                Toast.makeText(this, "DB write error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    Toast.makeText(this, "Auth error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private static String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // If already signed in, skip register and route by role / admin UID
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            fetchRoleAndOpenDashboard();
        }
    }

    /** Fetch role from DB for existing logged-in user and open correct dashboard. */
    private void fetchRoleAndOpenDashboard() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        progress.setVisibility(View.VISIBLE);

        String uid = user.getUid();

        // If this UID is the single admin, no need to read DB
        if (ADMIN_UID.equals(uid)) {
            progress.setVisibility(View.GONE);
            openDashboardForRole("admin");
            return;
        }

        DatabaseReference roleRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users")
                .child(uid)
                .child("role");

        roleRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                progress.setVisibility(View.GONE);
                String role = snapshot.getValue(String.class);
                if (role == null || role.trim().isEmpty()) {
                    role = "customer";
                }
                openDashboardForRole(role);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                progress.setVisibility(View.GONE);
                Toast.makeText(Register.this,
                        "Failed to load role: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
                openDashboardForRole("customer"); // fallback
            }
        });
    }

    /** Open Admin / Mechanic / User dashboard based on role + hard-coded admin UID. */
    private void openDashboardForRole(String role) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        String uid = u != null ? u.getUid() : null;

        Intent i;
        if (uid != null && uid.equals(ADMIN_UID)) {
            // Only this UID is admin
            i = new Intent(this, AdminDashboardActivity.class);
        } else if ("mechanic".equalsIgnoreCase(role)) {
            i = new Intent(this, MechanicDashboardActivity.class);
        } else {
            // customer or anything else
            i = new Intent(this, HomeActivity.class);
        }

        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }
}
