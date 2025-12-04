package com.example.autocarcareconnect;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class AdminServicesActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private RecyclerView rv;
    private ProgressBar progress;
    private TextView tvEmpty;

    private EditText etSearch;
    private Button catAll, catMaint, catTyres, catBrakes, catAC, catDiag;
    private Spinner spSort;

    private final List<ServiceRow> allRows = new ArrayList<>();
    private final List<ServiceRow> shownRows = new ArrayList<>();
    private ServiceAdapter adapter;

    private String currentCategory = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_services);
        Nav.setup(this);

        rv = findViewById(R.id.rvServices);
        progress = findViewById(R.id.progress);
        tvEmpty = findViewById(R.id.tvEmpty);

        etSearch = findViewById(R.id.etSearch);
        catAll   = findViewById(R.id.catAll);
        catMaint = findViewById(R.id.catMaint);
        catTyres = findViewById(R.id.catTyres);
        catBrakes= findViewById(R.id.catBrakes);
        catAC    = findViewById(R.id.catAC);
        catDiag  = findViewById(R.id.catDiag);
        spSort   = findViewById(R.id.spSort);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ServiceAdapter(shownRows);
        rv.setAdapter(adapter);

        setupSortSpinner();
        setupSearch();
        setupCategoryButtons();

        loadServices();
    }

    private void setupSortSpinner() {
        ArrayAdapter<String> spAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{
                        "Default",
                        "Price: Low to High",
                        "Price: High to Low",
                        "Name A–Z"
                }
        );
        spAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSort.setAdapter(spAdapter);
        spSort.setSelection(0);

        spSort.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                applyFilters();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    private void setupSearch() {
        if (etSearch == null) return;

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void setupCategoryButtons() {
        View.OnClickListener listener = v -> {
            if (v == catAll) currentCategory = "all";
            else if (v == catMaint) currentCategory = "maintenance";
            else if (v == catTyres) currentCategory = "tyres";
            else if (v == catBrakes) currentCategory = "brakes";
            else if (v == catAC) currentCategory = "ac";
            else if (v == catDiag) currentCategory = "diagnostics";

            applyFilters();
        };

        catAll.setOnClickListener(listener);
        catMaint.setOnClickListener(listener);
        catTyres.setOnClickListener(listener);
        catBrakes.setOnClickListener(listener);
        catAC.setOnClickListener(listener);
        catDiag.setOnClickListener(listener);
    }

    private void loadServices() {
        progress.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        allRows.clear();
        shownRows.clear();
        adapter.notifyDataSetChanged();

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("services");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                progress.setVisibility(View.GONE);
                allRows.clear();

                for (DataSnapshot s : snapshot.getChildren()) {
                    ServiceRow row = new ServiceRow();
                    row.id = s.getKey();
                    row.name = getString(s, "title");
                    row.garage = getString(s, "garage");

                    Object priceObj = s.child("price").getValue();
                    if (priceObj != null) {
                        String pStr = String.valueOf(priceObj);
                        row.priceText = pStr;
                        try {
                            row.priceValue = Double.parseDouble(pStr);
                        } catch (NumberFormatException e) {
                            row.priceValue = -1;
                        }
                    } else {
                        row.priceText = null;
                        row.priceValue = -1;
                    }

                    row.category = classifyCategory(row);
                    row.imageUrl = getString(s, "image");   // image url from DB

                    allRows.add(row);
                }

                applyFilters();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                tvEmpty.setText("Failed to load services: " + error.getMessage());
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private static String getString(DataSnapshot snap, String key) {
        Object v = snap.child(key).getValue();
        return v == null ? null : String.valueOf(v);
    }

    private String classifyCategory(ServiceRow row) {
        String text = "";
        if (row.name != null) text += row.name + " ";
        if (row.garage != null) text += row.garage;
        text = text.toLowerCase(Locale.US);

        if (text.contains("tyre") || text.contains("wheel")) return "tyres";
        if (text.contains("brake")) return "brakes";
        if (text.contains("ac") || text.contains("aircon") || text.contains("air con")) return "ac";
        if (text.contains("diag") || text.contains("scan")) return "diagnostics";
        if (text.contains("service") || text.contains("maint")) return "maintenance";
        return "all";
    }

    private void applyFilters() {
        shownRows.clear();

        String q = "";
        if (etSearch != null && etSearch.getText() != null) {
            q = etSearch.getText().toString().toLowerCase(Locale.US).trim();
        }

        for (ServiceRow row : allRows) {
            if (!q.isEmpty()) {
                String name = row.name != null ? row.name.toLowerCase(Locale.US) : "";
                String garage = row.garage != null ? row.garage.toLowerCase(Locale.US) : "";
                if (!name.contains(q) && !garage.contains(q)) continue;
            }

            if (!"all".equals(currentCategory)) {
                if (!currentCategory.equals(row.category)) continue;
            }

            shownRows.add(row);
        }

        sortShownRows();

        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(shownRows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void sortShownRows() {
        int pos = spSort.getSelectedItemPosition();
        switch (pos) {
            case 1: // price low-high
                Collections.sort(shownRows, Comparator.comparingDouble(r -> r.priceValue < 0 ? Double.MAX_VALUE : r.priceValue));
                break;
            case 2: // price high-low
                Collections.sort(shownRows, (a, b) -> {
                    double pa = a.priceValue < 0 ? Double.NEGATIVE_INFINITY : a.priceValue;
                    double pb = b.priceValue < 0 ? Double.NEGATIVE_INFINITY : b.priceValue;
                    return Double.compare(pb, pa);
                });
                break;
            case 3: // name A-Z
                Collections.sort(shownRows, (a, b) -> {
                    String na = a.name != null ? a.name : "";
                    String nb = b.name != null ? b.name : "";
                    return na.compareToIgnoreCase(nb);
                });
                break;
            case 0:
            default:
                // keep DB order
                break;
        }
    }

    private void showServiceOptions(ServiceRow row) {
        if (row.id == null) return;

        CharSequence[] options = {"Edit", "Delete", "Cancel"};
        new AlertDialog.Builder(this)
                .setTitle(row.name != null ? row.name : "Service options")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showEditServiceDialog(row);
                    } else if (which == 1) {
                        confirmDeleteService(row);
                    }
                })
                .show();
    }

    private void showEditServiceDialog(ServiceRow row) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad, pad, pad);

        EditText etName = new EditText(this);
        etName.setHint("Service name");
        etName.setText(row.name != null ? row.name : "");
        container.addView(etName);

        EditText etGarage = new EditText(this);
        etGarage.setHint("Garage");
        etGarage.setText(row.garage != null ? row.garage : "");
        container.addView(etGarage);

        EditText etPrice = new EditText(this);
        etPrice.setHint("Price");
        etPrice.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etPrice.setText(row.priceText != null ? row.priceText : "");
        container.addView(etPrice);

        new AlertDialog.Builder(this)
                .setTitle("Edit service")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String garage = etGarage.getText().toString().trim();
                    String priceStr = etPrice.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, "Name required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double priceVal = 0;
                    if (!priceStr.isEmpty()) {
                        try {
                            priceVal = Double.parseDouble(priceStr);
                        } catch (NumberFormatException e) {
                            Toast.makeText(this, "Invalid price", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }

                    DatabaseReference serviceRef = FirebaseDatabase.getInstance(DB_URL)
                            .getReference("services")
                            .child(row.id);

                    serviceRef.child("title").setValue(name);
                    serviceRef.child("garage").setValue(garage);
                    serviceRef.child("price").setValue(priceVal);

                    Toast.makeText(this, "Service updated", Toast.LENGTH_SHORT).show();
                    loadServices();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteService(ServiceRow row) {
        new AlertDialog.Builder(this)
                .setTitle("Delete service")
                .setMessage("Delete \"" + (row.name != null ? row.name : "this service") + "\"?")
                .setPositiveButton("Delete", (d, w) -> {
                    DatabaseReference serviceRef = FirebaseDatabase.getInstance(DB_URL)
                            .getReference("services")
                            .child(row.id);
                    serviceRef.removeValue();
                    Toast.makeText(this, "Service deleted", Toast.LENGTH_SHORT).show();
                    loadServices();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    static class ServiceRow {
        String id;
        String name;
        String garage;
        String priceText;
        double priceValue;
        String category;
        String imageUrl;
    }

    class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.VH> {

        private final List<ServiceRow> data;

        ServiceAdapter(List<ServiceRow> data) {
            this.data = data;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_admin_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            ServiceRow row = data.get(position);

            String title = row.name != null && !row.name.isEmpty()
                    ? row.name
                    : "Unnamed service";

            String sub = "";
            if (row.garage != null && !row.garage.isEmpty()) {
                sub += row.garage;
            }
            if (row.priceText != null && !row.priceText.isEmpty()) {
                if (!sub.isEmpty()) sub += "   •   ";
                sub += "Price: " + row.priceText;
            }
            if (sub.isEmpty()) sub = "No details";

            h.title.setText(title);
            h.subtitle.setText(sub);

            // load image thumbnail if available
            if (row.imageUrl != null && row.imageUrl.startsWith("http")) {
                Glide.with(h.itemView.getContext())
                        .load(row.imageUrl)
                        .placeholder(R.drawable.ic_services)
                        .error(R.drawable.ic_services)
                        .into(h.icon);
            } else {
                h.icon.setImageResource(R.drawable.ic_services);
            }

            h.itemView.setOnClickListener(v -> showServiceOptions(row));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView title, subtitle;
            ImageView icon;

            VH(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.tvTitleAdminRow);
                subtitle = itemView.findViewById(R.id.tvSubtitleAdminRow);
                icon = itemView.findViewById(R.id.ivIconAdminRow);
            }
        }
    }
}
