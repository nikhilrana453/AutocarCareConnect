package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.button.MaterialButton;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;

public class Login extends AppCompatActivity {

    private TextInputEditText etEmail, etPassword;
    private CircularProgressIndicator progress;
    private FirebaseAuth auth;

    private static final String TAG = "LOGIN";
    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        FirebaseApp.initializeApp(this);
        auth = FirebaseAuth.getInstance();

        // match with NEW login XML IDs
        etEmail    = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        progress   = findViewById(R.id.progress);

        MaterialButton btnLogin      = findViewById(R.id.btnLogin);
        View tvGoRegister            = findViewById(R.id.tvGoRegister);

        btnLogin.setOnClickListener(v -> doLogin());
        tvGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, Register.class)));
    }

    private void doLogin() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String pass  = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Required");
            return;
        }
        if (TextUtils.isEmpty(pass)) {
            etPassword.setError("Required");
            return;
        }

        progress.setVisibility(View.VISIBLE);

        auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener(task -> {
                    progress.setVisibility(View.GONE);

                    if (task.isSuccessful()) {
                        Log.d(TAG, "Login successful");
                        fetchRoleAndOpenDashboard();
                    } else {
                        Exception e = task.getException();
                        Log.e(TAG, "Login failed", e);
                        Toast.makeText(this,
                                e != null ? e.getMessage() : "Login failed",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    Log.e(TAG, "Auth error", e);
                    Toast.makeText(this,
                            "Error: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void fetchRoleAndOpenDashboard() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "User missing after login", Toast.LENGTH_LONG).show();
            return;
        }

        String uid = user.getUid();

        DatabaseReference roleRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users")
                .child(uid)
                .child("role");

        roleRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String role = snapshot.getValue(String.class);

                if (role == null || role.trim().isEmpty())
                    role = "customer";

                openDashboard(role);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(Login.this,
                        "Role fetch failed: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
                openDashboard("customer");
            }
        });
    }

    private void openDashboard(String role) {
        Intent i;

        if (role.equalsIgnoreCase("admin")) {
            i = new Intent(this, AdminDashboardActivity.class);
        } else if (role.equalsIgnoreCase("mechanic")) {
            i = new Intent(this, MechanicDashboardActivity.class);
        } else {
            i = new Intent(this, HomeActivity.class);
        }

        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }
}
