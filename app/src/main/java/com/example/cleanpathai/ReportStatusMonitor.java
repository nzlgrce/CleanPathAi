package com.example.cleanpathai;

import android.content.SharedPreferences;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;

/**
 * Monitors report status changes and creates notifications
 */
public class ReportStatusMonitor {
    
    private static final String TAG = "ReportStatusMonitor";
    private static final String PREFS_NAME = "ReportStatusMonitor";
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private ListenerRegistration statusListener;
    private SharedPreferences prefs;
    
    public ReportStatusMonitor(android.content.Context context) {
        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE);
    }
    
    /**
     * Start monitoring report status changes for the current user
     */
    public void startMonitoring() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Log.d(TAG, "No user logged in, skipping status monitoring");
            return;
        }
        
        // Listen to reports where status changes
        statusListener = db.collection("reports")
                .whereEqualTo("userId", currentUser.getUid())
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        Log.e(TAG, "Error listening to report changes", e);
                        return;
                    }
                    
                    if (snapshots == null) return;
                    
                    for (DocumentChange dc : snapshots.getDocumentChanges()) {
                        if (dc.getType() == DocumentChange.Type.MODIFIED) {
                            DocumentSnapshot doc = dc.getDocument();
                            String reportId = doc.getId();
                            
                            // Get old status from cache or previous state
                            String oldStatus = getLastKnownStatus(reportId);
                            String newStatus = doc.getString("status");
                            
                            // Get report data
                            String category = doc.getString("category");
                            String location = doc.getString("location");
                            
                            if (category == null) category = "waste";
                            if (location == null) location = "your location";
                            
                            // Only create notification if status actually changed
                            if (newStatus != null && !newStatus.equals(oldStatus)) {
                                Log.d(TAG, "Status change detected for report " + reportId + ": " + oldStatus + " -> " + newStatus);
                                handleStatusChange(reportId, category, location, newStatus, oldStatus);
                                // Save new status
                                saveLastKnownStatus(reportId, newStatus);
                            }
                        } else if (dc.getType() == DocumentChange.Type.ADDED) {
                            // For new reports, save initial status
                            DocumentSnapshot doc = dc.getDocument();
                            String reportId = doc.getId();
                            String status = doc.getString("status");
                            if (status != null) {
                                saveLastKnownStatus(reportId, status);
                            }
                        }
                    }
                });
    }
    
    private String getLastKnownStatus(String reportId) {
        return prefs.getString("status_" + reportId, null);
    }
    
    private void saveLastKnownStatus(String reportId, String status) {
        prefs.edit().putString("status_" + reportId, status).apply();
    }
    
    /**
     * Stop monitoring report status changes
     */
    public void stopMonitoring() {
        if (statusListener != null) {
            statusListener.remove();
            statusListener = null;
        }
    }
    
    /**
     * Handle status change and create appropriate notification
     */
    private void handleStatusChange(String reportId, String category, String location, String newStatus, String oldStatus) {
        if (newStatus == null) return;
        
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) return;
        
        String title = "";
        String message = "";
        String type = "";
        
        String newStatusLower = newStatus.toLowerCase();
        String oldStatusLower = oldStatus != null ? oldStatus.toLowerCase() : "";
        
        // Priority: Check for resolved status first (most important for user)
        switch (newStatusLower) {
            case "received":
            case "pending":
                if (oldStatus == null || !oldStatus.equalsIgnoreCase("received")) {
                    title = "Report Received";
                    message = "Your " + category + " report at " + location + " has been received and is under review.";
                    type = "report_received";
                }
                break;
                
            case "processing":
            case "in_progress":
            case "approved":
                if (oldStatus == null || (!oldStatus.equalsIgnoreCase("processing") && 
                    !oldStatus.equalsIgnoreCase("in_progress") && 
                    !oldStatus.equalsIgnoreCase("approved"))) {
                    title = "Report Being Processed";
                    message = "Your " + category + " report at " + location + " is now being processed by our team.";
                    type = "report_processing";
                }
                break;
                
            case "resolved":
            case "completed":
            case "cleaned":
                // Create notification if status changed from pending to resolved
                // This is the most important notification for users
                if (oldStatus == null || oldStatusLower.equals("pending") || 
                    (!oldStatusLower.equals("resolved") && 
                     !oldStatusLower.equals("completed") && 
                     !oldStatusLower.equals("cleaned"))) {
                    title = "✅ Report Resolved!";
                    message = "Great news! Your " + category + " waste report at " + location + " has been resolved and cleaned. Thank you for helping keep our community clean!";
                    type = "report_resolved";
                    Log.d(TAG, "✅ RESOLVED notification created: " + (oldStatus != null ? oldStatus : "null") + " -> " + newStatus + " for report: " + reportId);
                } else {
                    Log.d(TAG, "Skipping resolved notification - already resolved. Old: " + oldStatus + ", New: " + newStatus);
                }
                break;
        }
        
        // Create notification if status changed
        if (!title.isEmpty() && !message.isEmpty()) {
            createStatusNotification(currentUser.getUid(), reportId, title, message, type);
        }
    }
    
    /**
     * Create a notification in Firestore
     */
    private void createStatusNotification(String userId, String reportId, String title, String message, String type) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("userId", userId);
        notification.put("title", title);
        notification.put("message", message);
        notification.put("type", type);
        notification.put("reportId", reportId);
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("isRead", false);
        
        db.collection("notifications")
                .add(notification)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Status notification created successfully: " + type + " for report: " + reportId);
                    Log.d(TAG, "Notification ID: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create status notification for report: " + reportId, e);
                });
    }
}

