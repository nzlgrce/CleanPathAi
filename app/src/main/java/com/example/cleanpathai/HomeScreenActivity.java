package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class HomeScreenActivity extends AppCompatActivity {

    private ImageView btnProfile, btnNotifications, btnSettings;
    private LinearLayout btnReportWaste, btnViewReports, btnChatAI, btnBarangayTips;
    private LinearLayout recentActivityList;
    private TextView tvUserName;
    private TextView tvNotificationBadge, tvAiInsight;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private GeminiService geminiService;
    private SharedPreferences sharedPreferences;
    private ListenerRegistration reportsListener;
    private ListenerRegistration notificationsListener;
    private ReportStatusMonitor statusMonitor;
    private static final String PREFS_NAME = "CleanPathAI_Prefs";
    private static final String KEY_LAST_INSIGHT_DATE = "last_insight_date";
    private static final String KEY_CURRENT_INSIGHT = "current_insight";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.home_screen_activity);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        geminiService = new GeminiService(this);
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        initViews();
        loadUserName();
        setupListeners();
        loadRecentReports();
        loadNotificationCount();
        loadDailyInsight();
        
        // Schedule daily tip notifications
        scheduleDailyTips();
        
        // Start monitoring report status changes
        statusMonitor = new ReportStatusMonitor(this);
        statusMonitor.startMonitoring();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh notification count when returning to home
        loadNotificationCount();
        loadRecentReports();
        loadDailyInsight(); // Check if new insight is needed
        
        // Check and send daily tip if needed (when user opens app)
        checkDailyTipNow();
        
        // Restart status monitoring
        if (statusMonitor != null) {
            statusMonitor.startMonitoring();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Remove listeners when activity is paused to prevent idle stream warnings
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
        }
        if (statusMonitor != null) {
            statusMonitor.stopMonitoring();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clean up listeners
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
        }
        if (statusMonitor != null) {
            statusMonitor.stopMonitoring();
            statusMonitor = null;
        }
    }

    private void initViews() {
        View profileView = findViewById(R.id.btnProfile);       // Profile icon
        tvUserName = findViewById(R.id.tvUserName);
        if (profileView instanceof ImageView) {
            btnProfile = (ImageView) profileView;
        }
        View notificationsView = findViewById(R.id.btnNotifications);
        if (notificationsView instanceof ImageView) {
            btnNotifications = (ImageView) notificationsView;
        }
        View settingsView = findViewById(R.id.btnSettings);
        if (settingsView instanceof ImageView) {
            btnSettings = (ImageView) settingsView;
        }

        View viewReportWaste = findViewById(R.id.btnReportWaste);
        if (viewReportWaste instanceof LinearLayout) {
            btnReportWaste = (LinearLayout) viewReportWaste;
        }
        View viewViewReports = findViewById(R.id.btnViewReports);
        if (viewViewReports instanceof LinearLayout) {
            btnViewReports = (LinearLayout) viewViewReports;
        }
        View viewChatAI = findViewById(R.id.btnChatAI);
        if (viewChatAI instanceof LinearLayout) {
            btnChatAI = (LinearLayout) viewChatAI;
        }
        View viewBarangayTips = findViewById(R.id.btnBarangayTips);
        if (viewBarangayTips instanceof LinearLayout) {
            btnBarangayTips = (LinearLayout) viewBarangayTips;
        }
        
        recentActivityList = findViewById(R.id.recentActivityList);
        tvAiInsight = findViewById(R.id.tvAiInsight);
    }

    private void setupListeners() {

        // PROFILE ICON → ProfileActivity
        if (btnProfile != null) {
            btnProfile.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, ProfileActivity.class));
            });
        }

        // NOTIFICATIONS
        if (btnNotifications != null) {
            btnNotifications.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, NotificationsActivity.class));
            });
        }

        // SETTINGS
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, SettingsActivity.class));
            });
        }

        // REPORT WASTE
        if (btnReportWaste != null) {
            btnReportWaste.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, ReportWasteActivity.class));
            });
        }

        // VIEW REPORTS
        if (btnViewReports != null) {
            btnViewReports.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, ViewReportsActivity.class));
            });
        }

        // CHAT AI
        if (btnChatAI != null) {
            btnChatAI.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, ChatAiActivity.class));
            });
        }

        // BARANGAY TIPS
        if (btnBarangayTips != null) {
            btnBarangayTips.setOnClickListener(v -> {
                startActivity(new Intent(HomeScreenActivity.this, BarangayTipsActivity.class));
            });
        }
    }

    // Load recent reports from Firestore
    private void loadRecentReports() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null || recentActivityList == null) return;

        // Clear existing items
        recentActivityList.removeAllViews();

        // Remove existing listener if any
        if (reportsListener != null) {
            reportsListener.remove();
        }
        
        reportsListener = db.collection("reports")
                .whereEqualTo("userId", currentUser.getUid())
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(3) // Show only 3 most recent
                .addSnapshotListener((value, error) -> {
                    if (error != null || recentActivityList == null) return;

                    if (value == null || value.isEmpty()) {
                        // Show placeholder if no reports
                        addPlaceholderReport();
                        return;
                    }

                    recentActivityList.removeAllViews();

                    for (DocumentSnapshot doc : value.getDocuments()) {
                        String category = doc.getString("category");
                        String location = doc.getString("location");
                        long timestamp = doc.getLong("timestamp") != null ? doc.getLong("timestamp") : 0;
                        
                        addRecentReportItem(category, location, timestamp);
                    }
                });
    }

    private void addRecentReportItem(String category, String location, long timestamp) {
        if (recentActivityList == null) return;
        
        View reportItem = getLayoutInflater().inflate(R.layout.item_recent_report, recentActivityList, false);
        
        TextView tvMessage = reportItem.findViewById(R.id.tvRecentMessage);
        TextView tvTime = reportItem.findViewById(R.id.tvRecentTime);
        
        String locationText = !TextUtils.isEmpty(location) ? location : "Unknown location";
        tvMessage.setText("You reported " + category + " at " + locationText + ".");
        tvTime.setText(formatTime(timestamp));
        
        reportItem.setOnClickListener(v -> {
            startActivity(new Intent(HomeScreenActivity.this, ViewReportsActivity.class));
        });
        
        recentActivityList.addView(reportItem);
    }

    private void addPlaceholderReport() {
        if (recentActivityList == null) return;
        
        View reportItem = getLayoutInflater().inflate(R.layout.item_recent_report, recentActivityList, false);
        
        TextView tvMessage = reportItem.findViewById(R.id.tvRecentMessage);
        TextView tvTime = reportItem.findViewById(R.id.tvRecentTime);
        
        tvMessage.setText("No recent reports. Submit your first waste report!");
        tvTime.setText("");
        
        recentActivityList.addView(reportItem);
    }

    private void loadUserName() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) return;

        String userId = currentUser.getUid();

        db.collection("users").document(userId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("fullName");

                        if (tvUserName != null && name != null) {
                            tvUserName.setText(name);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    if (tvUserName != null) {
                        tvUserName.setText("User");
                    }
                });
    }
    private String formatTime(long timestamp) {
        if (timestamp == 0) return "";
        
        long now = System.currentTimeMillis();
        long diff = now - timestamp;
        
        if (diff < 60000) { // Less than 1 minute
            return "Just now";
        } else if (diff < 3600000) { // Less than 1 hour
            return (diff / 60000) + " minutes ago";
        } else if (diff < 86400000) { // Less than 1 day
            return (diff / 3600000) + " hours ago";
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
            return sdf.format(new Date(timestamp));
        }
    }

    // Load notification count for badge
    private void loadNotificationCount() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) return;

        // Remove existing listener if any
        if (notificationsListener != null) {
            notificationsListener.remove();
        }

        notificationsListener = db.collection("notifications")
                .whereEqualTo("userId", currentUser.getUid())
                .whereEqualTo("isRead", false)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;

                    int unreadCount = value != null ? value.size() : 0;
                    showNotificationBadge(unreadCount);
                });
    }

    private void showNotificationBadge(int count) {
        TextView badgeText = findViewById(R.id.tvNotificationBadge);
        if (badgeText != null) {
            if (count > 0) {
                badgeText.setText(String.valueOf(count > 99 ? "99+" : count));
                badgeText.setVisibility(View.VISIBLE);
            } else {
                badgeText.setVisibility(View.GONE);
            }
        }
    }

    // Load AI insight - generates new insight every time app opens
    private void loadDailyInsight() {
        if (tvAiInsight == null) return;

        // Generate a new insight every time the app is opened
        // Get current timestamp for unique identifier
        String timestamp = String.valueOf(System.currentTimeMillis());
        generateDailyInsight(timestamp);
    }

    private void generateDailyInsight(String timestamp) {
        // Show loading message
        tvAiInsight.setText("Loading new insight...");

        // Create a prompt for motivational quote about CleanPath AI - exactly 6 words
        String prompt = "Generate a single inspiring motivational quote about keeping our community clean, " +
                "waste management, environmental responsibility, or community cleanliness for CleanPath AI app. " +
                "CRITICAL: The quote must be EXACTLY 6 WORDS ONLY - count carefully, no more, no less. " +
                "It must be ONE SENTENCE with exactly 6 words. " +
                "Make it powerful and motivating. " +
                "Output ONLY the 6-word quote, nothing else - no greetings, no explanations, no extra text.";

        geminiService.sendMessage(prompt, new GeminiService.GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                runOnUiThread(() -> {
                    // Clean up the response (remove markdown, extra formatting, ensure single sentence)
                    String cleanInsight = cleanInsightText(response);
                    
                    // Save to SharedPreferences (for fallback if needed)
                    SharedPreferences.Editor editor = sharedPreferences.edit();
                    editor.putString(KEY_LAST_INSIGHT_DATE, timestamp);
                    editor.putString(KEY_CURRENT_INSIGHT, cleanInsight);
                    editor.apply();

                    // Display the insight
                    tvAiInsight.setText(cleanInsight);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    // If error, try to show cached insight or fallback message
                    String cachedInsight = sharedPreferences.getString(KEY_CURRENT_INSIGHT, "");
                    if (!cachedInsight.isEmpty()) {
                        tvAiInsight.setText(cachedInsight);
                    } else {
                        tvAiInsight.setText("Clean community, brighter future together.");
                    }
                });
            }
        });
    }

    private String cleanInsightText(String text) {
        if (text == null || text.isEmpty()) {
            return "Clean community, brighter future together.";
        }

        // Remove markdown formatting, quotes, and extra whitespace
        String cleaned = text.trim()
                .replaceAll("^[\"']|[\"']$", "") // Remove surrounding quotes
                .replaceAll("\\*\\*([^*]+)\\*\\*", "$1") // Remove bold markdown
                .replaceAll("\\*([^*]+)\\*", "$1") // Remove italic markdown
                .replaceAll("^#+\\s*", "") // Remove markdown headers
                .replaceAll("\\n+", " ") // Replace newlines with spaces
                .replaceAll("\\s+", " ") // Replace multiple spaces with single space
                .trim();

        // Ensure it's only ONE sentence - take first sentence if multiple
        String[] sentences = cleaned.split("[.!?]+");
        if (sentences.length > 0) {
            cleaned = sentences[0].trim();
        }

        // Extract exactly 6 words - STRICT enforcement
        String[] words = cleaned.split("\\s+");
        
        // Filter out empty strings and punctuation-only tokens
        java.util.List<String> validWords = new java.util.ArrayList<>();
        for (String word : words) {
            String trimmed = word.trim();
            if (!trimmed.isEmpty()) {
                // Remove punctuation from word boundaries but keep the word
                trimmed = trimmed.replaceAll("^[.!?,;:\"']+|[.!?,;:\"']+$", "");
                if (!trimmed.isEmpty() && !trimmed.matches("^[.!?,;:\"']+$")) {
                    validWords.add(trimmed.toLowerCase());
                }
            }
        }
        
        // ENSURE EXACTLY 6 WORDS - no more, no less
        if (validWords.size() == 6) {
            // Perfect! Exactly 6 words
            cleaned = String.join(" ", validWords);
        } else if (validWords.size() > 6) {
            // More than 6 words - take only first 6
            StringBuilder sixWords = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                if (i > 0) sixWords.append(" ");
                sixWords.append(validWords.get(i));
            }
            cleaned = sixWords.toString();
        } else if (validWords.size() > 0 && validWords.size() < 6) {
            // Less than 6 words - use fallback quote
            cleaned = "Clean community, brighter future together.";
        } else {
            // No valid words found - use fallback
            cleaned = "Clean community, brighter future together.";
        }

        // Capitalize first letter of first word
        if (!cleaned.isEmpty()) {
            cleaned = cleaned.substring(0, 1).toUpperCase() + cleaned.substring(1);
        }

        // Add period at the end
        cleaned = cleaned.trim();
        if (!cleaned.isEmpty() && !cleaned.matches(".*[.!?]$")) {
            cleaned += ".";
        }

        // Final validation: Count words to ensure exactly 6
        String[] finalWords = cleaned.replaceAll("[.!?]$", "").split("\\s+");
        if (finalWords.length != 6) {
            // If still not 6 words, use fallback
            return "Clean community, brighter future together.";
        }

        return cleaned;
    }
    
    /**
     * Schedule daily tip notifications using WorkManager
     */
    private void scheduleDailyTips() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            // Schedule the daily tip work
            DailyTipScheduler.scheduleDailyTipWork(this);
        }
    }
    
    /**
     * Check and send daily tip immediately if needed
     * This is called when app resumes to ensure tips are sent even if work schedule is delayed
     */
    private void checkDailyTipNow() {
        com.google.firebase.auth.FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            // Check and send tip if not sent today
            DailyTipScheduler.checkAndSendTipNow(this);
        }
    }
    
    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }
    
    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        int id = item.getItemId();
        
        if (id == R.id.action_map) {
            startActivity(new Intent(HomeScreenActivity.this, MapActivity.class));
            return true;
        }
        
        return super.onOptionsItemSelected(item);
    }
}
