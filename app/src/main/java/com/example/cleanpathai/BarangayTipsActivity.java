package com.example.cleanpathai;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

public class BarangayTipsActivity extends AppCompatActivity {

    private static final String TAG = "BarangayTipsActivity";
    ImageButton btnBackTop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.barangay_tips_activity);

        btnBackTop = findViewById(R.id.btnBackTop);

        // Add null check to prevent crash
        if (btnBackTop != null) {
        btnBackTop.setOnClickListener(v -> {
            finish(); // Just go back to previous page
        });
        } else {
            Log.e(TAG, "btnBackTop not found in layout!");
            // Still allow back navigation via system back button
        }
    }
}
