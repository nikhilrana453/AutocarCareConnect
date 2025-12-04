// app/src/main/java/com/example/autocarcareconnect/MechanicMyServicesActivity.java
package com.example.autocarcareconnect;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.autocarcareconnect.model.ServiceItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MechanicMyServicesActivity extends AppCompatActivity
        implements MechanicServiceAdapter.Listener {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private TextView tvSubtitle, tvEmpty;
    private Button btnAdd;

    private final List<ServiceItem> items = new ArrayList<>();
    private MechanicServiceAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mechanic_my_services);

        swipe = findViewById(R.id.swipeMyServices);
        rv = findViewById(R.id.rvMyServices);
        tvSubtitle = findViewById(R.id.tvMyServicesSubtitle);
        tvEmpty = findViewById(R.id.emptyMyServices);
        btnAdd = findViewById(R.id.btnAddService);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MechanicServiceAdapter(items, this);
        rv.setAdapter(adapter);

        swipe.setOnRefreshListener(this::load);
        btnAdd.setOnClickListener(v ->
                startActivity(new Intent(this, MechanicAddServiceActivity.class)));

        Nav.setup(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, "Please log in", Toast.LENGTH_SHORT).show();
            swipe.setRefreshing(false);
            return;
        }

        final String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        DatabaseReference ref = FirebaseDatabase
                .getInstance(DB_URL)
                .getReference("services");

        swipe.setRefreshing(true);

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();

                for (DataSnapshot s : snapshot.getChildren()) {
                    Object val = s.getValue();
                    if (!(val instanceof Map)) continue;

                    ServiceItem item = s.getValue(ServiceItem.class);
                    if (item == null) continue;

                    if (item.id == null || item.id.isEmpty()) {
                        item.id = s.getKey();
                    }

                    if (item.ownerId != null && item.ownerId.equals(uid)) {
                        items.add(0, item);
                    }
                }

                adapter.notifyDataSetChanged();

                boolean empty = items.isEmpty();
                tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                tvSubtitle.setText(
                        empty
                                ? "You haven't added any services yet."
                                : "You have " + items.size() + " active service(s)."
                );

                swipe.setRefreshing(false);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                swipe.setRefreshing(false);
                Toast.makeText(MechanicMyServicesActivity.this,
                        error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onEdit(@NonNull ServiceItem item) {
        if (item.id == null || item.id.isEmpty()) {
            Toast.makeText(this, "Missing service id", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, MechanicAddServiceActivity.class);
        i.putExtra("serviceId", item.id);
        startActivity(i);
    }

    @Override
    public void onDelete(@NonNull ServiceItem item) {
        if (item.id == null || item.id.isEmpty()) {
            Toast.makeText(this, "Missing service id", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete service")
                .setMessage("Are you sure you want to delete this service?")
                .setPositiveButton("Delete", (DialogInterface dialog, int which) -> {
                    FirebaseDatabase.getInstance(DB_URL)
                            .getReference("services")
                            .child(item.id)
                            .removeValue()
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Service deleted", Toast.LENGTH_SHORT).show();
                                load();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
