package com.example.cleanpathai;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

import androidx.appcompat.app.AlertDialog;

public class ViewReportsActivity extends AppCompatActivity {

    private RecyclerView recyclerReports;
    private EditText inputSearch;
    private ImageButton btnVoiceSearch;
    private MaterialButton btnDelete;
    private ReportsAdapter reportsAdapter;
    private final List<ReportModel> originalList = new ArrayList<>();
    private final List<ReportModel> filteredList = new ArrayList<>();
    private final List<ReportModel> reportsList = new ArrayList<>();

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private ListenerRegistration reportsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.view_reports_activity);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        initViews();
        setupRecycler();
        loadReports();
        setupSearch();
    }

    // Initialize UI Components
    private void initViews() {
        recyclerReports = findViewById(R.id.recyclerReports);
        inputSearch = findViewById(R.id.inputSearch);
        btnVoiceSearch = findViewById(R.id.btnVoiceSearch);
        btnDelete = findViewById(R.id.btnDelete);

        // Handle back button
        ImageView btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Voice search button click listener
        if (btnVoiceSearch != null) {
            btnVoiceSearch.setOnClickListener(v -> {
                Toast.makeText(this, "Voice search feature coming soon!", Toast.LENGTH_SHORT).show();
                // TODO: Implement voice search functionality
            });
        }

        ChipGroup chipGroup = findViewById(R.id.chipGroupFilter);
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> applyFilters());
    }

    // Set up RecyclerView
    private void setupRecycler() {
        recyclerReports.setLayoutManager(new LinearLayoutManager(this));
        reportsAdapter = new ReportsAdapter(new ArrayList<>());
        reportsAdapter.setOnDeleteClickListener(this::deleteReport);
        recyclerReports.setAdapter(reportsAdapter);
    }

    // Load reports from Firestore
    private void loadReports() {

        if (auth.getCurrentUser() == null) {
            return; // removed message
        }

        if (reportsListener != null) {
            reportsListener.remove();
        }

        reportsListener = db.collection("reports")
                .whereEqualTo("userId", auth.getCurrentUser().getUid())
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        return; // silent error handling
                    }

                    if (snapshot == null) return;

                    reportsList.clear();

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        ReportModel report = doc.toObject(ReportModel.class);
                        if (report != null) {
                            report.setId(doc.getId());
                            reportsList.add(report);
                        }
                    }
                    originalList.addAll(reportsList);
                    filteredList.clear();
                    filteredList.addAll(originalList);
                    reportsAdapter.updateList(filteredList);
                });
    }

    // Search Filter
    private void setupSearch() {
        inputSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }
        });
    }

    // Search through list
    private void filterReports(String query) {
        if (query.isEmpty()) {
            reportsAdapter.updateList(new ArrayList<>(reportsList));
            return;
        }

        List<ReportModel> filtered = new ArrayList<>();

        for (ReportModel item : reportsList) {
            if (matchesQuery(item, query)) {
                filtered.add(item);
            }
        }

        reportsAdapter.updateList(filtered);
    }

    private void applyFilters() {

        String query = inputSearch.getText().toString().toLowerCase().trim();

        ChipGroup chipGroup = findViewById(R.id.chipGroupFilter);
        int checkedId = chipGroup.getCheckedChipId();

        String selectedStatus = "";

        if (checkedId == R.id.chipPending) {
            selectedStatus = "pending";
        } else if (checkedId == R.id.chipResolved) {
            selectedStatus = "resolved";
        }

        filteredList.clear();

        for (ReportModel report : originalList) {

            boolean matchesStatus =
                    selectedStatus.isEmpty() ||
                            (report.getStatus() != null &&
                                    report.getStatus().toLowerCase().contains(selectedStatus));

            boolean matchesSearch =
                    query.isEmpty() || matchesQuery(report, query);

            if (matchesStatus && matchesSearch) {
                filteredList.add(report);
            }
        }

        reportsAdapter.updateList(filteredList);
    }

    private boolean matchesQuery(ReportModel item, String query) {
        query = query.toLowerCase();

        return (item.getCategory() != null && item.getCategory().toLowerCase().contains(query)) ||
                (item.getDescription() != null && item.getDescription().toLowerCase().contains(query)) ||
                (item.getStatus() != null && item.getStatus().toLowerCase().contains(query));
    }

    // Delete report from Firestore
    private void deleteReport(ReportModel report) {
        if (report == null || report.getId() == null || report.getId().isEmpty()) {
            Toast.makeText(this, "Error: Invalid report.", Toast.LENGTH_SHORT).show();
            return;
        }

        String status = report.getStatus() != null ? report.getStatus().toLowerCase().trim() : "";
        boolean isResolved = status.equals("resolved") || 
                            status.equals("approved") || 
                            status.equals("completed");

        if (!isResolved) {
            Toast.makeText(this, "Cannot delete. Waste is not resolved yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show confirmation dialog
        new AlertDialog.Builder(this)
                .setTitle("Delete Report")
                .setMessage("Are you sure you want to delete this report? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Delete from Firestore
                    db.collection("reports")
                            .document(report.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Report deleted successfully.", Toast.LENGTH_SHORT).show();
                                // The listener will automatically update the list
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(this, "Failed to delete report: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
    }
}
