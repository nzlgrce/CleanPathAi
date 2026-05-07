package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {

    private RecyclerView recyclerNotifications;
    private LinearLayout emptyState;
    private TextView tvClearAll;

    private ImageView btnBack;
    private NotificationsAdapter adapter;
    private List<NotificationModel> notificationsList = new ArrayList<>();
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private ListenerRegistration notificationsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.notifications_activity);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        initViews();
        setupRecycler();
        loadNotifications();
        markAllNotificationsAsRead();
        setupListeners();

        btnBack.setOnClickListener(v -> {
            finish();
        });
    }

    private void initViews() {
        recyclerNotifications = findViewById(R.id.recyclerNotifications);
        emptyState = findViewById(R.id.emptyState);
        tvClearAll = findViewById(R.id.tvClearAll);
        btnBack = findViewById(R.id.btnBack);
    }

    private void setupRecycler() {
        recyclerNotifications.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationsAdapter(notificationsList, this);
        recyclerNotifications.setAdapter(adapter);
    }

    private void setupListeners() {
        tvClearAll.setOnClickListener(v -> confirmClearAllNotifications());
    }

    private void loadNotifications() {
        String userId = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getUid() : null;
        if (userId == null) {
            showEmptyState();
            return;
        }

        // Remove existing listener if any
        if (notificationsListener != null) {
            notificationsListener.remove();
        }

        // Load notifications without orderBy (avoids index requirement)
        // We'll sort in memory instead
        notificationsListener = db.collection("notifications")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        android.util.Log.e("NotificationsActivity", "Error loading notifications: " + error.getMessage());
                        String errorMsg = error.getMessage();
                        if (errorMsg != null && errorMsg.contains("PERMISSION_DENIED")) {
                            Toast.makeText(this, "Permission denied. Please check Firestore rules.", Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this, "Failed to load notifications: " + errorMsg, Toast.LENGTH_SHORT).show();
                        }
                        showEmptyState();
                        return;
                    }

                    if (value == null || value.isEmpty()) {
                        showEmptyState();
                        return;
                    }

                    hideEmptyState();
                    notificationsList.clear();

                    for (DocumentSnapshot doc : value.getDocuments()) {
                        NotificationModel notification = doc.toObject(NotificationModel.class);
                        if (notification != null) {
                            notification.setId(doc.getId());
                            notificationsList.add(notification);
                        }
                    }

                    // Sort by timestamp descending (newest first) in memory
                    notificationsList.sort((n1, n2) -> Long.compare(n2.getTimestamp(), n1.getTimestamp()));
                    adapter.notifyDataSetChanged();
                });
    }

    public void markAsRead(String notificationId) {
        FirebaseFirestore.getInstance()
                .collection("notifications")
                .document(notificationId)
                .update("isRead", true);
    }

    private void markAllNotificationsAsRead() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("notifications")
                .whereEqualTo("userId", currentUser.getUid())
                .whereEqualTo("isRead", false)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        doc.getReference().update("isRead", true);
                    }
                });
    }
    private void confirmClearAllNotifications() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Clear All Notifications")
                .setMessage("Are you sure you want to clear all notifications? This action cannot be undone.")
                .setPositiveButton("Yes", (dialog, which) -> clearAllNotifications())
                .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void clearAllNotifications() {
        String userId = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getUid() : null;
        if (userId == null) return;

        db.collection("notifications")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        doc.getReference().delete();
                    }
                    Toast.makeText(this, "All notifications cleared", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to clear notifications", Toast.LENGTH_SHORT).show();
                });
    }

    private void showEmptyState() {
        emptyState.setVisibility(View.VISIBLE);
        recyclerNotifications.setVisibility(View.GONE);
    }

    private void hideEmptyState() {
        emptyState.setVisibility(View.GONE);
        recyclerNotifications.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
        }
    }
}
