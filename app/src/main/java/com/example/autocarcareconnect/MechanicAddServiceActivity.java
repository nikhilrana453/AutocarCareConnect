// app/src/main/java/com/example/autocarcareconnect/MechanicAddServiceActivity.java
package com.example.autocarcareconnect;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.autocarcareconnect.model.ServiceItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Mechanic "Add / Edit Service".
 * Uses activity_admin_add_service.xml layout.
 */
public class MechanicAddServiceActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private EditText etTitle, etGarage, etPrice, etDuration;
    private Spinner spCategory;
    private Button btnPickImage, btnSave;
    private ImageView ivPreview;
    private ProgressBar progressUpload;

    private Uri selectedImageUri;
    private String uploadedImageUrl;

    // if not null -> editing existing service
    private String editingServiceId = null;

    // System photo picker
    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    ivPreview.setImageURI(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_add_service);
        Nav.setup(this);
        etTitle        = findViewById(R.id.etTitle);
        etGarage       = findViewById(R.id.etGarage);
        etPrice        = findViewById(R.id.etPrice);
        etDuration     = findViewById(R.id.etDuration);
        spCategory     = findViewById(R.id.spCategory);
        btnPickImage   = findViewById(R.id.btnPickImage);
        btnSave        = findViewById(R.id.btnSave);
        ivPreview      = findViewById(R.id.ivPreview);
        progressUpload = findViewById(R.id.progressUpload);

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Maintenance", "Tyres", "Brakes", "AC", "Diagnostics", "Other"}
        );
        spCategory.setAdapter(catAdapter);

        btnPickImage.setOnClickListener(v -> pickImage.launch("image/*"));
        btnSave.setOnClickListener(v -> onSaveClicked());

        // are we editing?
        editingServiceId = getIntent().getStringExtra("serviceId");
        if (editingServiceId != null) {
            setTitle("Edit service");
            loadExistingService(editingServiceId);
        } else {
            setTitle("Add service");
        }
    }

    private void loadExistingService(String id) {
        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("services")
                .child(id);

        progressUpload.setVisibility(View.VISIBLE);

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                progressUpload.setVisibility(View.GONE);
                ServiceItem item = snapshot.getValue(ServiceItem.class);
                if (item == null) return;

                etTitle.setText(item.title);
                etGarage.setText(item.garage);
                etPrice.setText(String.valueOf(item.price));
                etDuration.setText(String.valueOf(item.durationMin));

                if (item.category != null) {
                    ArrayAdapter adapter = (ArrayAdapter) spCategory.getAdapter();
                    int pos = adapter.getPosition(item.category);
                    if (pos >= 0) spCategory.setSelection(pos);
                }

                if (item.image != null && !item.image.isEmpty()) {
                    uploadedImageUrl = item.image;
                    Glide.with(MechanicAddServiceActivity.this)
                            .load(item.image)
                            .into(ivPreview);
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                progressUpload.setVisibility(View.GONE);
                Toast.makeText(MechanicAddServiceActivity.this,
                        error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void onSaveClicked() {
        String title    = etTitle.getText().toString().trim();
        String garage   = etGarage.getText().toString().trim();
        String priceStr = etPrice.getText().toString().trim();
        String durStr   = etDuration.getText().toString().trim();
        String category = (String) spCategory.getSelectedItem();

        if (TextUtils.isEmpty(title)) {
            etTitle.setError("Title required");
            etTitle.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(priceStr)) {
            etPrice.setError("Price required");
            etPrice.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(durStr)) {
            etDuration.setError("Duration required");
            etDuration.requestFocus();
            return;
        }

        double price;
        int duration;
        try {
            price = Double.parseDouble(priceStr);
        } catch (NumberFormatException e) {
            etPrice.setError("Invalid price");
            etPrice.requestFocus();
            return;
        }
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException e) {
            etDuration.setError("Invalid duration");
            etDuration.requestFocus();
            return;
        }

        if (uploadedImageUrl == null && selectedImageUri == null) {
            Toast.makeText(this, "Please pick an image", Toast.LENGTH_SHORT).show();
            return;
        }

        if (uploadedImageUrl != null && selectedImageUri == null) {
            // re-using existing uploaded image
            saveService(title, garage, price, duration, category, uploadedImageUrl);
        } else {
            uploadAndSave(title, garage, price, duration, category, selectedImageUri);
        }
    }

    private void uploadAndSave(String title,
                               String garage,
                               double price,
                               int duration,
                               String category,
                               Uri imageUri) {

        progressUpload.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        new Thread(() -> {
            try {
                File temp = File.createTempFile("svc_", ".jpg", getCacheDir());
                try (InputStream in = getContentResolver().openInputStream(imageUri);
                     OutputStream out = new FileOutputStream(temp)) {

                    byte[] buf = new byte[4096];
                    int len;
                    while ((len = Objects.requireNonNull(in).read(buf)) > 0) {
                        out.write(buf, 0, len);
                    }
                }

                OkHttpClient client = new OkHttpClient();

                RequestBody requestBody = new MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart(
                                "file",
                                temp.getName(),
                                RequestBody.create(temp, MediaType.parse("image/*"))
                        )
                        .addFormDataPart("upload_preset", CloudinaryConfig.UPLOAD_PRESET)
                        .addFormDataPart("api_key", CloudinaryConfig.API_KEY)
                        .build();

                String url = "https://api.cloudinary.com/v1_1/"
                        + CloudinaryConfig.CLOUD_NAME
                        + "/image/upload";

                Request request = new Request.Builder()
                        .url(url)
                        .post(requestBody)
                        .build();

                Response response = client.newCall(request).execute();

                if (!response.isSuccessful()) {
                    String msg = response.body() != null ? response.body().string() : response.message();
                    throw new Exception("Upload failed: " + msg);
                }

                String responseStr = response.body() != null ? response.body().string() : "";
                JSONObject json = new JSONObject(responseStr);
                uploadedImageUrl = json.getString("secure_url");

                runOnUiThread(() -> {
                    progressUpload.setVisibility(View.GONE);
                    btnSave.setEnabled(true);

                    Glide.with(this).load(uploadedImageUrl).into(ivPreview);
                    Toast.makeText(this, "Image uploaded", Toast.LENGTH_SHORT).show();

                    saveService(title, garage, price, duration, category, uploadedImageUrl);
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressUpload.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(this, "Upload error: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void saveService(String title,
                             String garage,
                             double price,
                             int duration,
                             String category,
                             String imageUrl) {

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("services");

        // new id or existing
        String id;
        if (editingServiceId == null) {
            id = ref.push().getKey();
            if (id == null) {
                Toast.makeText(this, "Error generating ID", Toast.LENGTH_SHORT).show();
                return;
            }
        } else {
            id = editingServiceId;
        }

        ServiceItem item = new ServiceItem();
        item.id          = id;
        item.title       = title;
        item.garage      = garage;
        item.price       = price;
        item.durationMin = duration;
        item.image       = imageUrl;
        item.active      = true;
        item.category    = category;
        item.rating      = 0;
        item.featured    = false;

        // link to mechanic
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            item.ownerId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        ref.child(id).setValue(item)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this,
                            editingServiceId == null ? "Service added" : "Service updated",
                            Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }
}
