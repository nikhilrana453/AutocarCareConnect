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
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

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

public class AdminAddServiceActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private EditText etTitle, etGarage, etPrice, etDuration;
    private Spinner spCategory;
    private Button btnPickImage, btnSave;
    private ImageView ivPreview;
    private ProgressBar progressUpload;

    private Uri selectedImageUri;
    private String uploadedImageUrl;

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

        etTitle        = findViewById(R.id.etTitle);
        etGarage       = findViewById(R.id.etGarage);
        etPrice        = findViewById(R.id.etPrice);
        etDuration     = findViewById(R.id.etDuration);
        spCategory     = findViewById(R.id.spCategory);
        btnPickImage   = findViewById(R.id.btnPickImage);
        btnSave        = findViewById(R.id.btnSave);
        ivPreview      = findViewById(R.id.ivPreview);
        progressUpload = findViewById(R.id.progressUpload);

        // Category dropdown
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Maintenance", "Tyres", "Brakes", "AC", "Diagnostics", "Other"}
        );
        spCategory.setAdapter(catAdapter);

        // Open system photo picker
        btnPickImage.setOnClickListener(v -> pickImage.launch("image/*"));

        // Save service (includes uploading image if needed)
        btnSave.setOnClickListener(v -> onSaveClicked());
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

        // Need an image either already uploaded or at least selected
        if (uploadedImageUrl == null && selectedImageUri == null) {
            Toast.makeText(this, "Please pick an image", Toast.LENGTH_SHORT).show();
            return;
        }

        // If image is already uploaded, just save service
        if (uploadedImageUrl != null) {
            saveService(title, garage, price, duration, category, uploadedImageUrl);
        } else {
            // Upload selected image to Cloudinary then save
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
                // Copy Uri content to a temporary file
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
                        // the image file itself
                        .addFormDataPart(
                                "file",
                                temp.getName(),
                                RequestBody.create(temp, MediaType.parse("image/*"))
                        )
                        // unsigned preset name
                        .addFormDataPart("upload_preset", CloudinaryConfig.UPLOAD_PRESET)
                        // send api_key as well (helps avoid 401 on some setups)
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
                    Toast.makeText(this, "Upload error: " + e.getMessage(), Toast.LENGTH_LONG).show();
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

        String id = ref.push().getKey();
        if (id == null) {
            Toast.makeText(this, "Error generating ID", Toast.LENGTH_SHORT).show();
            return;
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

        ref.child(id).setValue(item)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Service added", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }
}
