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
import java.util.List;
import java.util.Locale;

public class AdminUsersActivity extends AppCompatActivity {

    private static final String DB_URL =
            "https://autocareconnect1-default-rtdb.firebaseio.com/";

    private RecyclerView rv;
    private ProgressBar progress;
    private TextView tvEmpty;
    private EditText etSearchUsers;

    private final List<UserRow> allRows = new ArrayList<>();
    private final List<UserRow> shownRows = new ArrayList<>();
    private UserAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_users);
        Nav.setup(this);

        rv = findViewById(R.id.rvUsers);
        progress = findViewById(R.id.progress);
        tvEmpty = findViewById(R.id.tvEmpty);
        etSearchUsers = findViewById(R.id.etSearchUsers);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(shownRows);
        rv.setAdapter(adapter);

        if (etSearchUsers != null) {
            etSearchUsers.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    applyFilter();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        loadUsers();
    }

    private void loadUsers() {
        progress.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        allRows.clear();
        shownRows.clear();
        adapter.notifyDataSetChanged();

        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                progress.setVisibility(View.GONE);
                allRows.clear();

                for (DataSnapshot s : snapshot.getChildren()) {
                    UserRow row = new UserRow();
                    row.id     = s.getKey();
                    row.name   = s.child("name").getValue(String.class);
                    row.email  = s.child("email").getValue(String.class);
                    row.role   = s.child("role").getValue(String.class);
                    row.status = s.child("status").getValue(String.class);
                    allRows.add(row);
                }

                applyFilter();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                progress.setVisibility(View.GONE);
                tvEmpty.setText("Failed to load users: " + error.getMessage());
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private void applyFilter() {
        shownRows.clear();

        String q = "";
        if (etSearchUsers != null && etSearchUsers.getText() != null) {
            q = etSearchUsers.getText().toString().toLowerCase(Locale.US).trim();
        }

        for (UserRow row : allRows) {
            if (!q.isEmpty()) {
                String name  = row.name != null ? row.name.toLowerCase(Locale.US) : "";
                String email = row.email != null ? row.email.toLowerCase(Locale.US) : "";
                if (!name.contains(q) && !email.contains(q)) {
                    continue;
                }
            }
            shownRows.add(row);
        }

        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(shownRows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showUserOptions(UserRow row) {
        if (row.id == null) return;

        CharSequence[] options = {"Verify / Approve", "Block user", "Unblock user", "Cancel"};

        new AlertDialog.Builder(this)
                .setTitle(row.name != null ? row.name : "User options")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        setUserStatus(row, "approved", "User verified");
                    } else if (which == 1) {
                        setUserStatus(row, "blocked", "User blocked");
                    } else if (which == 2) {
                        setUserStatus(row, "active", "User unblocked");
                    }
                })
                .show();
    }

    private void setUserStatus(UserRow row, String status, String toast) {
        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users")
                .child(row.id)
                .child("status");

        ref.setValue(status);
        Toast.makeText(this, toast, Toast.LENGTH_SHORT).show();
        loadUsers();
    }

    static class UserRow {
        String id;
        String name;
        String email;
        String role;
        String status;
    }

    class UserAdapter extends RecyclerView.Adapter<UserAdapter.VH> {

        private final List<UserRow> data;

        UserAdapter(List<UserRow> data) {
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
            UserRow row = data.get(position);

            String title = row.name != null && !row.name.isEmpty()
                    ? row.name
                    : (row.email != null ? row.email : "Unknown user");

            String role = row.role != null ? row.role : "customer";
            String status = row.status != null ? row.status : "active";

            String sub = (row.email != null ? row.email : "-") +
                    "   •   Role: " + role +
                    "   •   Status: " + status;

            h.title.setText(title);
            h.subtitle.setText(sub);

            // Hide image on Users page (item_admin_card is shared)
            if (h.icon != null) {
                h.icon.setVisibility(View.GONE);
            }

            h.itemView.setOnClickListener(v -> showUserOptions(row));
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
                icon     = itemView.findViewById(R.id.ivIconAdminRow); // from item_admin_card
            }
        }
    }

}
