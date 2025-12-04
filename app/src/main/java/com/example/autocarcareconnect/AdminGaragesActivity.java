package com.example.autocarcareconnect;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminGaragesActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private RecyclerView rvGarages;
    private TextView tvEmpty;
    private ProgressBar progress;
    private EditText etSearch;

    private final List<GarageRow> allRows = new ArrayList<>();
    private final List<GarageRow> shownRows = new ArrayList<>();
    private GarageAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_garages);
        Nav.setup(this);

        rvGarages = findViewById(R.id.rvGarages);
        tvEmpty   = findViewById(R.id.tvEmpty);
        progress  = findViewById(R.id.progress);
        etSearch  = findViewById(R.id.etSearchGarages);

        rvGarages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new GarageAdapter(shownRows);
        rvGarages.setAdapter(adapter);

        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    applyFilter();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        loadGarages();
    }

    private void loadGarages() {
        progress.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        allRows.clear();
        shownRows.clear();
        adapter.notifyDataSetChanged();

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("services");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                progress.setVisibility(View.GONE);
                allRows.clear();

                Map<String, Integer> counts = new LinkedHashMap<>();

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object gObj = s.child("garage").getValue();
                    if (gObj == null) continue;

                    String garageName = String.valueOf(gObj).trim();
                    if (garageName.isEmpty()) continue;

                    int current = counts.containsKey(garageName)
                            ? counts.get(garageName)
                            : 0;
                    counts.put(garageName, current + 1);
                }

                for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                    GarageRow row = new GarageRow();
                    row.name = entry.getKey();
                    row.serviceCount = entry.getValue();
                    allRows.add(row);
                }

                applyFilter();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                tvEmpty.setText("Failed to load garages: " + error.getMessage());
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private void applyFilter() {
        shownRows.clear();

        String q = "";
        if (etSearch != null && etSearch.getText() != null) {
            q = etSearch.getText().toString().toLowerCase(Locale.US).trim();
        }

        for (GarageRow row : allRows) {
            if (!q.isEmpty()) {
                String name = row.name != null ? row.name.toLowerCase(Locale.US) : "";
                if (!name.contains(q)) continue;
            }
            shownRows.add(row);
        }

        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(shownRows.isEmpty() ? View.VISIBLE : View.GONE);
        if (shownRows.isEmpty()) {
            tvEmpty.setText("No garages found.");
        }
    }

    private void showGarageOptions(GarageRow row) {
        if (row.name == null || row.name.isEmpty()) return;

        CharSequence[] options = {
                "Edit / Rename",
                "Delete all services of this garage",
                "Cancel"
        };

        new AlertDialog.Builder(this)
                .setTitle(row.name)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showEditGarageDialog(row);
                    } else if (which == 1) {
                        confirmDeleteGarage(row);
                    }
                })
                .show();
    }

    private void showEditGarageDialog(GarageRow row) {
        final EditText et = new EditText(this);
        et.setHint("New garage name");
        et.setText(row.name);
        et.setSelection(et.getText().length());
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        et.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("Rename garage")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = et.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Name required", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (newName.equals(row.name)) return;

                    progress.setVisibility(View.VISIBLE);

                    DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                            .getReference("services");

                    ref.addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                            List<DatabaseReference> toUpdate = new ArrayList<>();

                            for (DataSnapshot s : snapshot.getChildren()) {
                                Object gObj = s.child("garage").getValue();
                                if (gObj == null) continue;
                                String gName = String.valueOf(gObj).trim();
                                if (gName.equals(row.name)) {
                                    toUpdate.add(s.getRef());
                                }
                            }

                            for (DatabaseReference svcRef : toUpdate) {
                                svcRef.child("garage").setValue(newName);
                            }

                            Toast.makeText(AdminGaragesActivity.this,
                                    "Renamed in " + toUpdate.size() + " service(s)",
                                    Toast.LENGTH_SHORT).show();
                            progress.setVisibility(View.GONE);
                            loadGarages();
                        }

                        @Override public void onCancelled(@NonNull DatabaseError error) {
                            progress.setVisibility(View.GONE);
                            Toast.makeText(AdminGaragesActivity.this,
                                    "Rename failed: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteGarage(GarageRow row) {
        new AlertDialog.Builder(this)
                .setTitle("Delete garage")
                .setMessage("Delete all services for \"" + row.name + "\"?\n\n" +
                        "This will remove those services from the app.")
                .setPositiveButton("Delete", (d, w) -> {
                    progress.setVisibility(View.VISIBLE);

                    DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                            .getReference("services");

                    ref.addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                            List<DatabaseReference> toDelete = new ArrayList<>();

                            for (DataSnapshot s : snapshot.getChildren()) {
                                Object gObj = s.child("garage").getValue();
                                if (gObj == null) continue;
                                String gName = String.valueOf(gObj).trim();
                                if (gName.equals(row.name)) {
                                    toDelete.add(s.getRef());
                                }
                            }

                            for (DatabaseReference svcRef : toDelete) {
                                svcRef.removeValue();
                            }

                            Toast.makeText(AdminGaragesActivity.this,
                                    "Deleted " + toDelete.size() + " service(s)",
                                    Toast.LENGTH_SHORT).show();
                            progress.setVisibility(View.GONE);
                            loadGarages();
                        }

                        @Override public void onCancelled(@NonNull DatabaseError error) {
                            progress.setVisibility(View.GONE);
                            Toast.makeText(AdminGaragesActivity.this,
                                    "Delete failed: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    static class GarageRow {
        String name;
        int serviceCount;
    }

    class GarageAdapter extends RecyclerView.Adapter<GarageAdapter.VH> {

        private final List<GarageRow> data;

        GarageAdapter(List<GarageRow> data) {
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
            GarageRow row = data.get(position);

            h.title.setText(row.name);
            String subtitle = row.serviceCount + " service";
            if (row.serviceCount != 1) subtitle += "s";
            h.subtitle.setText(subtitle);

            // 🔥 Hide the image ONLY on the garages page
            if (h.icon != null) {
                h.icon.setVisibility(View.GONE);
            }

            h.itemView.setOnClickListener(v -> showGarageOptions(row));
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
                title    = itemView.findViewById(R.id.tvTitleAdminRow);
                subtitle = itemView.findViewById(R.id.tvSubtitleAdminRow);
                icon     = itemView.findViewById(R.id.ivIconAdminRow); // from item_admin_card.xml
            }
        }
    }
}
