package com.example.autocarcareconnect;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.View;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.autocarcareconnect.model.UserProfile;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class
ProfileActivity extends AppCompatActivity {

    private static final String DB_URL = "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private TextView tvAvatar, tvNameHeader, tvEmail;
    private EditText etName, etPhone, etStreet, etCity, etMake, etModel, etPlate;
    private Button btnSave, btnResetPass, btnLogout, btnDelete;
    private ProgressBar progress;

    private DatabaseReference profileRef;
    private UserProfile loaded; // snapshot of server values

    private final TextWatcher dirtyWatcher = new TextWatcher() {
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) { updateSaveState(); }
        @Override public void afterTextChanged(Editable s) { updateSaveState(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_profile);

        tvAvatar = findViewById(R.id.tvAvatar);
        tvNameHeader = findViewById(R.id.tvNameHeader);
        tvEmail = findViewById(R.id.tvEmail);
        etName = findViewById(R.id.etName);
        etPhone = findViewById(R.id.etPhone);
        etStreet = findViewById(R.id.etStreet);
        etCity = findViewById(R.id.etCity);
        etMake = findViewById(R.id.etMake);
        etModel = findViewById(R.id.etModel);
        etPlate = findViewById(R.id.etPlate);
        btnSave = findViewById(R.id.btnSave);
        btnResetPass = findViewById(R.id.btnResetPass);
        btnLogout = findViewById(R.id.btnLogout);
        btnDelete = findViewById(R.id.btnDelete);
        progress = findViewById(R.id.progress);

        // Input rules
        etPhone.setKeyListener(DigitsKeyListener.getInstance("0123456789"));
        etPhone.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(15) });
        etPlate.setFilters(new InputFilter[]{ (source, start, end, dest, dstart, dend) ->
                source == null ? null : source.toString().toUpperCase(Locale.US) });

        attachWatchers();

        btnSave.setOnClickListener(v -> save());
        btnResetPass.setOnClickListener(v -> resetPassword());
        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, HomeActivity.class));
// back to router/landing
            finish();
        });
        btnDelete.setOnClickListener(v -> confirmDelete());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvEmail.setText(user.getEmail());

        profileRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users").child(user.getUid()).child("profile");

        load();
        Nav.setup(this);
    }

    private void attachWatchers() {
        etName.addTextChangedListener(dirtyWatcher);
        etPhone.addTextChangedListener(dirtyWatcher);
        etStreet.addTextChangedListener(dirtyWatcher);
        etCity.addTextChangedListener(dirtyWatcher);
        etMake.addTextChangedListener(dirtyWatcher);
        etModel.addTextChangedListener(dirtyWatcher);
        etPlate.addTextChangedListener(dirtyWatcher);
    }

    private void load() {
        setBusy(true);
        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) {
                setBusy(false);
                loaded = s.getValue(UserProfile.class);
                if (loaded == null) loaded = new UserProfile();
                bind(loaded);
                updateSaveState();
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {
                setBusy(false);
                Toast.makeText(ProfileActivity.this, "Load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bind(@NonNull UserProfile p) {
        etName.setText(nz(p.name));
        etPhone.setText(nz(p.phone));
        etStreet.setText(nz(p.street));
        etCity.setText(nz(p.city));
        etMake.setText(nz(p.carMake));
        etModel.setText(nz(p.carModel));
        etPlate.setText(nz(p.plate));

        tvNameHeader.setText(nz(p.name).isEmpty() ? "Your name" : p.name);
        tvAvatar.setText(initials(nz(p.name)));
    }

    private void save() {
        String name  = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String street= etStreet.getText().toString().trim();
        String city  = etCity.getText().toString().trim();
        String make  = etMake.getText().toString().trim();
        String model = etModel.getText().toString().trim();
        String plate = etPlate.getText().toString().trim().toUpperCase(Locale.US);

        if (name.isEmpty()) { etName.setError("Required"); etName.requestFocus(); return; }
        if (phone.length() < 7 || phone.length() > 15) {
            etPhone.setError("Enter 7–15 digits"); etPhone.requestFocus(); return;
        }

        setBusy(true);
        Map<String, Object> map = new HashMap<>();
        map.put("name", name);
        map.put("phone", phone);
        map.put("street", street);
        map.put("city", city);
        map.put("carMake", make);
        map.put("carModel", model);
        map.put("plate", plate);

        profileRef.updateChildren(map).addOnCompleteListener(t -> {
            setBusy(false);
            if (t.isSuccessful()) {
                Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show();
                if (loaded == null) loaded = new UserProfile();
                loaded.name = name; loaded.phone = phone;
                loaded.street = street; loaded.city = city;
                loaded.carMake = make; loaded.carModel = model; loaded.plate = plate;
                tvNameHeader.setText(name);
                tvAvatar.setText(initials(name));
                updateSaveState();
            } else {
                Toast.makeText(this, "Save failed", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void resetPassword() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || u.getEmail() == null) {
            Toast.makeText(this, "No email on account", Toast.LENGTH_SHORT).show();
            return;
        }
        FirebaseAuth.getInstance().sendPasswordResetEmail(u.getEmail())
                .addOnSuccessListener(x -> Toast.makeText(this, "Password reset email sent", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete account?")
                .setMessage("This removes your profile and bookings. You may need to re-login to confirm.")
                .setPositiveButton("Delete", (d, w) -> doDelete())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void doDelete() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;

        setBusy(true);
        // Remove user node; then try delete auth user
        DatabaseReference userRoot = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users").child(u.getUid());
        userRoot.removeValue().addOnCompleteListener(t -> {
            u.delete().addOnCompleteListener(del -> {
                setBusy(false);
                if (del.isSuccessful()) {
                    Toast.makeText(this, "Account deleted", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(this, Login.class));
                    finish();

                    finish();
                } else {
                    Toast.makeText(this, "Delete failed. Please re-login and try again.", Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void updateSaveState() {
        if (loaded == null) { btnSave.setEnabled(false); return; }
        boolean changed =
                neq(etName.getText(), loaded.name)   ||
                        neq(etPhone.getText(), loaded.phone) ||
                        neq(etStreet.getText(), loaded.street) ||
                        neq(etCity.getText(), loaded.city)   ||
                        neq(etMake.getText(), loaded.carMake)||
                        neq(etModel.getText(), loaded.carModel)||
                        neq(etPlate.getText(), loaded.plate);
        btnSave.setEnabled(changed);
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnSave.setEnabled(!busy);
        btnResetPass.setEnabled(!busy);
        btnLogout.setEnabled(!busy);
        btnDelete.setEnabled(!busy);
    }

    private static boolean neq(CharSequence a, String b) {
        String sa = a == null ? "" : a.toString();
        String sb = b == null ? "" : b;
        return !sa.equals(sb);
    }
    private static String nz(String s) { return s == null ? "" : s; }

    private static String initials(String name) {
        if (name.isEmpty()) return "YOU";
        String[] parts = name.trim().split("\\s+");
        String one = parts[0].substring(0, 1).toUpperCase(Locale.US);
        String two = parts.length > 1 ? parts[1].substring(0, 1).toUpperCase(Locale.US) : "";
        return one + two;
    }
}
