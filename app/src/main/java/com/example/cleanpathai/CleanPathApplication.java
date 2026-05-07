package com.example.cleanpathai;

import android.app.Application;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

public class CleanPathApplication extends Application {

    private static final String TAG = "CleanPathApplication";

    @Override
    public void onCreate() {
        super.onCreate();

        try {
            // Enable Firestore offline persistence
            // Initialize on main thread to avoid threading issues
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            
            // Use try-catch to handle any initialization errors gracefully
            FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true) // Enable offline persistence
                    .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED) // Unlimited cache
                    .build();
            db.setFirestoreSettings(settings);
            
            Log.d(TAG, "Firebase Firestore initialized successfully");
        } catch (Exception e) {
            // Log error but don't crash the app
            Log.e(TAG, "Error initializing Firebase Firestore settings", e);
        }
    }
}


