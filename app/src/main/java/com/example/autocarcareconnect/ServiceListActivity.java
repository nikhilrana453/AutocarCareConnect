package com.example.autocarcareconnect;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.autocarcareconnect.model.ServiceItem;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ServiceListActivity extends AppCompatActivity implements ServiceAdapter.Listener {

    private final List<ServiceItem> all = new ArrayList<>();
    private final List<ServiceItem> shown = new ArrayList<>();
    private ServiceAdapter adapter;

    private ProgressBar progress;
    private EditText etSearch;
    private Spinner spSort;

    private Button catAll, catMaint, catTyres, catBrakes, catAC, catDiag;
    private String activeCategory = "All";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_service_list);

        RecyclerView rv = findViewById(R.id.rvServices);
        progress = findViewById(R.id.progress);
        etSearch = findViewById(R.id.etSearch);
        spSort = findViewById(R.id.spSort);

        catAll = findViewById(R.id.catAll);
        catMaint = findViewById(R.id.catMaint);
        catTyres = findViewById(R.id.catTyres);
        catBrakes = findViewById(R.id.catBrakes);
        catAC = findViewById(R.id.catAC);
        catDiag = findViewById(R.id.catDiag);

        View.OnClickListener cats = v -> {
            if (v == catAll) activeCategory = "All";
            else if (v == catMaint) activeCategory = "Maintenance";
            else if (v == catTyres) activeCategory = "Tyres";
            else if (v == catBrakes) activeCategory = "Brakes";
            else if (v == catAC) activeCategory = "AC";
            else if (v == catDiag) activeCategory = "Diagnostics";
            refreshFilters();
        };
        catAll.setOnClickListener(cats);
        catMaint.setOnClickListener(cats);
        catTyres.setOnClickListener(cats);
        catBrakes.setOnClickListener(cats);
        catAC.setOnClickListener(cats);
        catDiag.setOnClickListener(cats);

        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Sort: Recommended", "Price ↑", "Price ↓", "Duration ↑", "Duration ↓", "Rating ↓"});
        spSort.setAdapter(sortAdapter);
        spSort.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { applySort(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        LinearLayoutManager lm = new LinearLayoutManager(this);
        rv.setLayoutManager(lm);
        rv.addItemDecoration(new DividerItemDecoration(this, lm.getOrientation()));
        adapter = new ServiceAdapter(shown, this);
        rv.setAdapter(adapter);

        Nav.setup(this); // bottom nav

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshFilters(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadServices();
    }

    private void loadServices() {
        progress.setVisibility(View.VISIBLE);
        DatabaseReference ref = FirebaseDatabase
                .getInstance("https://autocareconnect1-default-rtdb.firebaseio.com/")
                .getReference("services");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snap) {
                all.clear();
                for (DataSnapshot s : snap.getChildren()) {
                    ServiceItem item = s.getValue(ServiceItem.class);
                    if (item != null && item.active) {
                        item.id = s.getKey();
                        all.add(item);
                    }
                }
                refreshFilters();
                progress.setVisibility(View.GONE);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { progress.setVisibility(View.GONE); }
        });
    }

    private void refreshFilters() {
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.US);
        shown.clear();
        for (ServiceItem it : all) {
            boolean matchSearch = q.isEmpty()
                    || (it.title != null && it.title.toLowerCase(Locale.US).contains(q))
                    || (it.garage != null && it.garage.toLowerCase(Locale.US).contains(q));
            boolean matchCategory = "All".equals(activeCategory)
                    || (it.category != null && it.category.equalsIgnoreCase(activeCategory));
            if (matchSearch && matchCategory) shown.add(it);
        }
        applySort();
    }

    private void applySort() {
        int pos = spSort.getSelectedItemPosition();
        if (pos == 1) shown.sort(Comparator.comparingDouble(i -> i.price));
        else if (pos == 2) shown.sort((a, b) -> Double.compare(b.price, a.price));
        else if (pos == 3) shown.sort(Comparator.comparingInt(i -> i.durationMin));
        else if (pos == 4) shown.sort((a, b) -> Integer.compare(b.durationMin, a.durationMin));
        else if (pos == 5) shown.sort((a, b) -> Double.compare(b.rating, a.rating));
        else shown.sort((a, b) -> { // Recommended
                int f = Boolean.compare(b.featured, a.featured);
                if (f != 0) return f;
                int r = Double.compare(b.rating, a.rating);
                if (r != 0) return r;
                return Double.compare(a.price, b.price);
            });
        adapter.notifyDataSetChanged();
    }

    @Override public void onServiceClick(ServiceItem item) {
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() == null) {
            // Not logged in → go to Login and tell it to open Booking afterward
            Intent i = new Intent(this, Login.class)
                    .putExtra("next", "BOOK")
                    .putExtra("serviceId", item.id)
                    .putExtra("title", item.title)
                    .putExtra("price", item.price)
                    .putExtra("garage", item.garage);
            i.putExtra("image", item.image);
            startActivity(i);
        } else {
            // Logged in → go straight to booking
            Intent i = new Intent(this, BookingActivity.class);
            i.putExtra("serviceId", item.id);
            i.putExtra("title", item.title);
            i.putExtra("price", item.price);
            i.putExtra("garage", item.garage);
            i.putExtra("image", item.image);
            startActivity(i);
        }
    }
}
