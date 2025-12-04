package com.example.autocarcareconnect;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatSpinner;

import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class BookingActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    // Intent extras (optional, for pre-selected service)
    private String serviceId;
    private String title;
    private String garage;
    private double price;
    private String imageUrl;

    // UI
    private TextView tvSummary;
    private EditText etDate, etTime, etCarPlate, etNotes;
    private Button btnConfirm;
    private ImageView ivServiceImage;
    private AppCompatSpinner spService;

    // Date / time helpers
    private final Calendar calendar = Calendar.getInstance();
    private final SimpleDateFormat dbDateFormat =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat dbTimeFormat =
            new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat displayDateFormat =
            new SimpleDateFormat("EEE, d MMM yyyy", Locale.US);
    private final SimpleDateFormat displayTimeFormat =
            new SimpleDateFormat("h:mm a", Locale.US);

    private String selectedDateForDb = null; // yyyy-MM-dd
    private String selectedTimeForDb = null; // HH:mm

    // Regex (safety net)
    private static final Pattern DATE_PATTERN =
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME_PATTERN =
            Pattern.compile("^(\\d{1,2}:\\d{2})(\\s?[APap][Mm])?$");

    // Service list for spinner
    private final List<ServiceOption> serviceOptions = new ArrayList<>();
    private ArrayAdapter<String> serviceAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);

        // Read values from ServiceListActivity (may be null if opened from Home)
        serviceId = getIntent().getStringExtra("serviceId");
        title     = getIntent().getStringExtra("title");   // can be null
        garage    = getIntent().getStringExtra("garage");
        price     = getIntent().getDoubleExtra("price", 0);
        imageUrl  = getIntent().getStringExtra("image");

        // Bind UI
        tvSummary      = findViewById(R.id.tvSummary);
        etDate         = findViewById(R.id.etDate);
        etTime         = findViewById(R.id.etTime);
        etCarPlate     = findViewById(R.id.etCarPlate);
        etNotes        = findViewById(R.id.etNotes);
        btnConfirm     = findViewById(R.id.btnConfirm);
        ivServiceImage = findViewById(R.id.ivServiceImage);
        spService      = findViewById(R.id.spService);

        setupServiceSpinner();
        loadServicesFromFirebase();

        // Default date/time = now + 1 hour
        long now = System.currentTimeMillis();
        calendar.setTimeInMillis(now + 60 * 60 * 1000);
        updateDateField();
        updateTimeField();

        etDate.setOnClickListener(v -> showDatePicker());
        etTime.setOnClickListener(v -> showTimePicker());
        btnConfirm.setOnClickListener(v -> onConfirm());

        Nav.setup(this);
    }

    // ---------- SERVICE DROPDOWN ----------

    private void setupServiceSpinner() {
        serviceAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new ArrayList<>()
        );
        serviceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spService.setAdapter(serviceAdapter);

        spService.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                if (position < 0 || position >= serviceOptions.size()) return;

                ServiceOption opt = serviceOptions.get(position);
                // Update current selection
                serviceId = opt.id;
                title     = opt.title;
                garage    = opt.garage;
                price     = opt.price;
                imageUrl  = opt.image;

                updateSummaryAndImage();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // no-op
            }
        });
    }

    private void loadServicesFromFirebase() {
        DatabaseReference servicesRef = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("services");

        servicesRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                serviceOptions.clear();
                List<String> labels = new ArrayList<>();

                for (DataSnapshot s : snapshot.getChildren()) {
                    String id      = s.getKey();
                    String title   = s.child("title").getValue(String.class);
                    String garage  = s.child("garage").getValue(String.class);
                    Double priceD  = s.child("price").getValue(Double.class);
                    String image   = s.child("image").getValue(String.class);

                    if (id == null || title == null) continue;

                    ServiceOption opt = new ServiceOption();
                    opt.id     = id;
                    opt.title  = title;
                    opt.garage = garage != null ? garage : "Garage";
                    opt.price  = priceD != null ? priceD : 0.0;
                    opt.image  = image;

                    serviceOptions.add(opt);
                    labels.add(opt.title + " • " + opt.garage);
                }

                serviceAdapter.clear();
                serviceAdapter.addAll(labels);
                serviceAdapter.notifyDataSetChanged();

                if (serviceOptions.isEmpty()) {
                    Toast.makeText(BookingActivity.this,
                            "No services available. Please contact admin.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                // If we came with a pre-selected serviceId, set that in the spinner
                int preselectIndex = -1;
                if (serviceId != null) {
                    for (int i = 0; i < serviceOptions.size(); i++) {
                        if (serviceId.equals(serviceOptions.get(i).id)) {
                            preselectIndex = i;
                            break;
                        }
                    }
                }

                if (preselectIndex >= 0) {
                    spService.setSelection(preselectIndex);
                } else {
                    // No preselect -> choose first service by default
                    spService.setSelection(0);
                }
                // onItemSelected will fire and call updateSummaryAndImage()
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(BookingActivity.this,
                        "Failed to load services: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateSummaryAndImage() {
        if (title == null) title = "Service";
        if (garage == null) garage = "Garage";

        tvSummary.setText(
                String.format(Locale.US,
                        "%s • %s — $%.2f", title, garage, price)
        );

        if (imageUrl != null && imageUrl.startsWith("http")) {
            ivServiceImage.setVisibility(ImageView.VISIBLE);
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_car_placeholder)
                    .into(ivServiceImage);
        } else {
            // hide image if we don't have one
            ivServiceImage.setVisibility(ImageView.GONE);
        }
    }

    // ---------- DATE & TIME PICKERS ----------

    private void showDatePicker() {
        int year  = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day   = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog dlg = new DatePickerDialog(
                this,
                (view, y, m, d) -> {
                    calendar.set(Calendar.YEAR, y);
                    calendar.set(Calendar.MONTH, m);
                    calendar.set(Calendar.DAY_OF_MONTH, d);
                    updateDateField();
                },
                year, month, day
        );
        dlg.getDatePicker().setMinDate(System.currentTimeMillis());
        dlg.show();
    }

    private void showTimePicker() {
        int hour   = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);

        TimePickerDialog dlg = new TimePickerDialog(
                this,
                (view, h, m) -> {
                    calendar.set(Calendar.HOUR_OF_DAY, h);
                    calendar.set(Calendar.MINUTE, m);
                    calendar.set(Calendar.SECOND, 0);
                    updateTimeField();
                },
                hour,
                minute,
                false
        );
        dlg.show();
    }

    private void updateDateField() {
        selectedDateForDb = dbDateFormat.format(calendar.getTime());
        String display = displayDateFormat.format(calendar.getTime());

        etDate.setText(display);
        etDate.setTag(selectedDateForDb);
    }

    private void updateTimeField() {
        selectedTimeForDb = dbTimeFormat.format(calendar.getTime());
        String display = displayTimeFormat.format(calendar.getTime());

        etTime.setText(display);
        etTime.setTag(selectedTimeForDb);
    }

    // ---------- CONFIRM BOOKING ----------

    private void onConfirm() {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current == null) {
            Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, Login.class));
            return;
        }

        if (serviceId == null) {
            Toast.makeText(this, "Please select a service", Toast.LENGTH_SHORT).show();
            spService.requestFocus();
            return;
        }

        String plate = etCarPlate.getText().toString().trim();
        String notes = etNotes.getText().toString().trim();

        String date = selectedDateForDb != null
                ? selectedDateForDb
                : (etDate.getTag() != null ? etDate.getTag().toString() : "");
        String time = selectedTimeForDb != null
                ? selectedTimeForDb
                : (etTime.getTag() != null ? etTime.getTag().toString() : "");

        if (TextUtils.isEmpty(date)) {
            etDate.setError("Please select a date");
            etDate.requestFocus();
            return;
        }
        if (!DATE_PATTERN.matcher(date).matches()) {
            etDate.setError("Invalid date format");
            etDate.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(time)) {
            etTime.setError("Please select a time");
            etTime.requestFocus();
            return;
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            etTime.setError("Invalid time format");
            etTime.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(plate)) {
            etCarPlate.setError("Please enter car plate");
            etCarPlate.requestFocus();
            return;
        }

        String uid       = current.getUid();
        String userEmail = current.getEmail() != null ? current.getEmail() : "";

        DatabaseReference bookingsRef = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("bookings");

        String key = bookingsRef.push().getKey();
        if (key == null) {
            Toast.makeText(this, "Try again", Toast.LENGTH_SHORT).show();
            return;
        }

        btnConfirm.setEnabled(false);

        // Simple auto mechanic assignment: first mechanic found
        DatabaseReference usersRef = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("users");

        Query q = usersRef.orderByChild("role")
                .equalTo("mechanic")
                .limitToFirst(1);

        q.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                String mechanicId = null;
                String mechanicName = null;

                for (DataSnapshot s : snapshot.getChildren()) {
                    mechanicId = s.getKey();
                    mechanicName = s.child("name").getValue(String.class);
                    break;
                }

                Map<String, Object> b = new HashMap<>();
                b.put("id", key);
                b.put("userId", uid);
                b.put("userEmail", userEmail);
                b.put("mechanicId", mechanicId);
                b.put("mechanicName", mechanicName);

                b.put("serviceId", serviceId);
                b.put("title", title != null ? title : "");
                b.put("service", title != null ? title : "");
                b.put("garage", garage != null ? garage : "");
                b.put("price", price);
                b.put("date", date);
                b.put("time", time);
                b.put("plate", plate);
                b.put("notes", notes);
                b.put("status", "pending");
                b.put("createdAt", System.currentTimeMillis());
                b.put("image", imageUrl);

                bookingsRef.child(key).setValue(b)
                        .addOnSuccessListener(unused -> {
                            Toast.makeText(BookingActivity.this,
                                    "Booked successfully!",
                                    Toast.LENGTH_SHORT).show();
                            startActivity(new Intent(BookingActivity.this,
                                    MyBookingsActivity.class));
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            btnConfirm.setEnabled(true);
                            Toast.makeText(BookingActivity.this,
                                    "Failed: " + e.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                btnConfirm.setEnabled(true);
                Toast.makeText(BookingActivity.this,
                        "Failed to assign mechanic: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ---------- Helper types ----------

    private static String nz(String s, String def) {
        return s == null ? def : s;
    }

    private static class ServiceOption {
        String id;
        String title;
        String garage;
        double price;
        String image;
    }
}
