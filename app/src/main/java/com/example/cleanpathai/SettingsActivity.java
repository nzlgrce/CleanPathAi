package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout rowEditProfile, rowAbout, rowLogout;
    private Switch switchNotif;
    private ImageView btnBack;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.settings_activity);

        initViews();
        setupListeners();
        btnBack.setOnClickListener(v -> finish());
    }

    // ------------------------------------------------
    // 🔹 Initialize Views
    // ------------------------------------------------
    private void initViews() {
        rowEditProfile = findViewById(R.id.rowEditProfile);
        rowAbout = findViewById(R.id.rowAbout);
        rowLogout = findViewById(R.id.rowLogout);
        switchNotif = findViewById(R.id.switchNotif);
        mAuth = FirebaseAuth.getInstance();
        btnBack = findViewById(R.id.btnBack);
    }

    // ------------------------------------------------
    // 🔹 Listeners
    // ------------------------------------------------
    private void setupListeners() {

        // Open Edit Profile
        rowEditProfile.setOnClickListener(v -> {
            startActivity(new Intent(SettingsActivity.this, EditProfileActivity.class));
        });

//        //  About
//        rowAbout.setOnClickListener(v ->
//                Toast.makeText(this, "CleanPath AI Version 1.0", Toast.LENGTH_SHORT).show()
//        );

        rowAbout.setOnClickListener(v -> showAboutDialog());

        //  Notification Switch
        switchNotif.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Toast.makeText(
                    this,
                    isChecked ? "Notifications Enabled" : "Notifications Disabled",
                    Toast.LENGTH_SHORT
            ).show();
        });

//        // 👉 Logout
//        rowLogout.setOnClickListener(v -> {
//            // Sign out from Firebase
//            mAuth.signOut();
//            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
//            // Redirect to login page
//            Intent intent = new Intent(SettingsActivity.this, LoginPageActivity.class);
//            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
//            startActivity(intent);
//            finish();
//        });

        rowLogout.setOnClickListener(v -> showLogoutDialog());

    }

    private void showLogoutDialog() {

        AlertDialog.Builder builder = new AlertDialog.Builder(SettingsActivity.this);
        builder.setTitle("Logout Confirmation");
        builder.setMessage("Are you sure you want to log out of CleanPath AI?");

        builder.setPositiveButton("Yes", (dialog, which) -> {

            mAuth.signOut();

            Toast.makeText(SettingsActivity.this,
                    "Logged out successfully",
                    Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(SettingsActivity.this, LoginPageActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void showAboutDialog() {

        AlertDialog.Builder builder = new AlertDialog.Builder(SettingsActivity.this);
        builder.setTitle("About CleanPath AI");

        ScrollView scrollView = new ScrollView(this);
        TextView aboutText = new TextView(this);

        aboutText.setText(
                "CleanPath AI\n\n" +
                        "Version 1.0\n\n" +
                        "CleanPath AI is a smart environmental reporting system " +
                        "that allows users to report waste, pollution, and community issues " +
                        "in real time.\n\n" +
                        "Features:\n" +
                        "• AI-powered waste detection\n" +
                        "• Real-time reporting\n" +
                        "• Community engagement\n" +
                        "• User profile management\n\n" +
                        "Our mission is to build a cleaner and smarter community " +
                        "through technology and collaboration.\n\n" +
                        "© 2026 CleanPath AI Team"
        );

        aboutText.setPadding(60, 40, 60, 40);
        aboutText.setTextSize(15);

        scrollView.addView(aboutText);
        builder.setView(scrollView);

        builder.setPositiveButton("OK", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();
    }

}
