package com.example.cleanpathai;

import android.content.Context;
import android.util.Log;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;
import java.util.Calendar;

/**
 * Service to manage daily tip notifications
 */
public class DailyTipService {
    
    private static final String TAG = "DailyTipService";
    private static final String PREF_LAST_TIP_DATE = "last_tip_date";
    private static final String PREF_TIP_INDEX = "tip_index";
    
    private Context context;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    
    public DailyTipService(Context context) {
        this.context = context.getApplicationContext();
        this.db = FirebaseFirestore.getInstance();
        this.mAuth = FirebaseAuth.getInstance();
    }
    
    /**
     * Create and send a daily tip notification
     */
    public void createDailyTipNotification() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Log.d(TAG, "User not logged in, skipping daily tip");
            return;
        }
        
        // Check if tip was already sent today
        if (wasTipSentToday()) {
            Log.d(TAG, "Tip already sent today, skipping");
            return;
        }
        
        // Get a tip (rotate through tips based on day)
        int dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        TipsData.Tip tip = TipsData.getTipByIndex(dayOfYear);
        
        // Create notification in Firestore
        createNotificationInFirestore(currentUser.getUid(), tip);
        
        // Update last tip date
        updateLastTipDate();
    }
    
    /**
     * Check if tip was already sent today
     */
    private boolean wasTipSentToday() {
        android.content.SharedPreferences prefs = context.getSharedPreferences("DailyTips", Context.MODE_PRIVATE);
        long lastTipDate = prefs.getLong(PREF_LAST_TIP_DATE, 0);
        long today = Calendar.getInstance().getTimeInMillis();
        
        // Check if last tip was today (within 24 hours)
        Calendar lastTipCal = Calendar.getInstance();
        lastTipCal.setTimeInMillis(lastTipDate);
        
        Calendar todayCal = Calendar.getInstance();
        todayCal.setTimeInMillis(today);
        
        // Compare year, month, and day
        return lastTipCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
               lastTipCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR);
    }
    
    /**
     * Update last tip date in shared preferences
     */
    private void updateLastTipDate() {
        android.content.SharedPreferences prefs = context.getSharedPreferences("DailyTips", Context.MODE_PRIVATE);
        android.content.SharedPreferences.Editor editor = prefs.edit();
        editor.putLong(PREF_LAST_TIP_DATE, Calendar.getInstance().getTimeInMillis());
        editor.apply();
    }
    
    /**
     * Create notification in Firestore
     */
    private void createNotificationInFirestore(String userId, TipsData.Tip tip) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("userId", userId);
        notification.put("title", "💡 Daily Tip: " + tip.getTitle());
        notification.put("message", tip.getMessage());
        notification.put("type", "daily_tip");
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("isRead", false);
        notification.put("reportId", null); // No report linked to tips
        
        db.collection("notifications")
                .add(notification)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Daily tip notification created successfully: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create daily tip notification", e);
                });
    }
    
    /**
     * Check and send tip if needed (called periodically)
     */
    public void checkAndSendDailyTip() {
        // Check if tip should be sent today
        if (!wasTipSentToday()) {
            createDailyTipNotification();
        }
    }
}










