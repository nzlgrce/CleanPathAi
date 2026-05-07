package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class ProfileActivity extends AppCompatActivity {

    private TextView txtName;
    private EditText txtPhone, profileEmail;
    private ImageView imgProfile, btnBack;
    private Button btnEdit;
    private ProgressBar progressBar, imgProgress;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseUser user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.profile_activity);

        initializeViews();
        initializeFirebase();
        loadUserData();

        btnEdit.setOnClickListener(v -> {
            startActivity(new Intent(ProfileActivity.this, EditProfileActivity.class));
        });

        btnBack.setOnClickListener(v -> {
            finish();
        });
    }

    private void initializeViews() {
        imgProfile = findViewById(R.id.imgProfile);
        txtName = findViewById(R.id.txtName);
        txtPhone = findViewById(R.id.txtPhone);
        profileEmail = findViewById(R.id.profileEmail);
        btnEdit = findViewById(R.id.btnEdit);
        btnBack = findViewById(R.id.btnBack);
        progressBar = findViewById(R.id.progressBar);
        imgProgress = findViewById(R.id.imgProgress);

        // Disable editing
        txtPhone.setFocusable(false);
        profileEmail.setFocusable(false);
        txtPhone.setClickable(false);
        profileEmail.setClickable(false);
    }

    private void initializeFirebase() {
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        user = auth.getCurrentUser();
    }

    private void loadUserData() {
        if (user == null) {
            Toast.makeText(this, "User not logged in.", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        // Try to get from cache first if offline, then server
        db.collection("users")
                .document(user.getUid())
                .get(Source.SERVER) // Try server first
                .addOnSuccessListener(document -> {
                    progressBar.setVisibility(View.GONE);

                    if (document.exists()) {
                        String fullName = document.getString("fullName");
                        String phone = document.getString("phone");
                        String email = document.getString("email");
                        String profileImageUrl = document.getString("profileImage");

                        txtName.setText(fullName != null ? fullName : "User");
                        txtPhone.setText(phone != null ? phone : "");
                        profileEmail.setText(email != null ? email : user.getEmail());

                        // Load profile picture
                        loadProfileImage(profileImageUrl);
                    } else {
                        // If document doesn't exist, use Firebase Auth data
                        txtName.setText(user.getDisplayName() != null ? user.getDisplayName() : "User");
                        profileEmail.setText(user.getEmail() != null ? user.getEmail() : "");
                        loadProfileImage(null);
                    }
                })
                .addOnFailureListener(e -> {
                    // If server fails, try cache
                    if (e.getMessage() != null && (e.getMessage().contains("offline") || e.getMessage().contains("network") || e.getMessage().contains("UNAVAILABLE"))) {
                        // Try to get from cache
                        db.collection("users")
                                .document(user.getUid())
                                .get(Source.CACHE)
                                .addOnSuccessListener(document -> {
                                    progressBar.setVisibility(View.GONE);
                                    if (document.exists()) {
                                        String fullName = document.getString("fullName");
                                        String phone = document.getString("phone");
                                        String email = document.getString("email");
                                        String profileImageUrl = document.getString("profileImage");

                                        txtName.setText(fullName != null ? fullName : "User");
                                        txtPhone.setText(phone != null ? phone : "");
                                        profileEmail.setText(email != null ? email : user.getEmail());
                                        loadProfileImage(profileImageUrl);
                                        Toast.makeText(this, "Showing cached data (offline mode)", Toast.LENGTH_SHORT).show();
                                    } else {
                                        // No cache, use Firebase Auth data
                                        fallbackToAuthData();
                                    }
                                })
                                .addOnFailureListener(cacheError -> {
                                    progressBar.setVisibility(View.GONE);
                                    fallbackToAuthData();
                                    Toast.makeText(this, "No internet connection. Using basic profile info.", Toast.LENGTH_LONG).show();
                                });
                    } else {
                        // Other error
                        progressBar.setVisibility(View.GONE);
                        fallbackToAuthData();
                        Toast.makeText(this, "Failed to load data: " + (e.getMessage() != null ? e.getMessage() : "Unknown error"), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void fallbackToAuthData() {
        if (user != null) {
            txtName.setText(user.getDisplayName() != null ? user.getDisplayName() : "User");
            profileEmail.setText(user.getEmail() != null ? user.getEmail() : "");
            loadProfileImage(null);
        }
    }

    private void loadProfileImage(String profileImageUrl) {
        imgProgress.setVisibility(View.VISIBLE);

        // Priority: Firestore profileImage > Firebase Auth photoUrl > default
        String imageUrl = null;

        if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
            imageUrl = profileImageUrl;
        } else if (user.getPhotoUrl() != null) {
            imageUrl = user.getPhotoUrl().toString();
        }

        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.person1)
                    .error(R.drawable.person1)
                    .circleCrop()
                    .into(imgProfile);
        } else {
            // Use default image
            imgProfile.setImageResource(R.drawable.person1);
        }

        imgProgress.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserData(); // Auto-refresh when coming back from edit screen
    }
}
