package com.example.cleanpathai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private static final String TAG = "EditProfileActivity";
    private static final int PICK_IMAGE = 100;
    private static final int CAPTURE_IMAGE = 200;

    private EditText inputName, inputEmail, inputPhone;
    private ImageView profileImage, btnBack;
    private FrameLayout btnChangePhoto;
    private Button btnSave;
    private ProgressBar progressBar, imgProgress;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseUser user;

    private Bitmap selectedImageBitmap = null;
    private String currentProfileImageUrl = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.edit_profile_activity);

        initializeViews();
        initializeFirebase();
        loadCurrentData();

        btnSave.setOnClickListener(v -> saveChanges());
        btnBack.setOnClickListener(v -> finish());
        btnChangePhoto.setOnClickListener(v -> showImagePickerDialog());
    }

    private void initializeViews() {
        inputName = findViewById(R.id.inputName);
        inputEmail = findViewById(R.id.inputEmail);
        inputPhone = findViewById(R.id.inputPhone);
        profileImage = findViewById(R.id.profileImage);
        btnChangePhoto = findViewById(R.id.btnChangePhoto);
        btnBack = findViewById(R.id.btnBack);
        btnSave = findViewById(R.id.btnSave);
        progressBar = findViewById(R.id.progressBar);
        imgProgress = findViewById(R.id.imgProgress);
    }

    private void initializeFirebase() {
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        user = auth.getCurrentUser();
    }

    private void loadCurrentData() {
        if (user == null) {
            Toast.makeText(this, "No user logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        // Try to get from server first, fallback to cache if offline
        db.collection("users")
                .document(user.getUid())
                .get(Source.SERVER) // Try server first
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        inputName.setText(doc.getString("fullName"));
                        inputEmail.setText(doc.getString("email"));
                        inputPhone.setText(doc.getString("phone"));
                        currentProfileImageUrl = doc.getString("profileImage");
                        loadProfileImage(currentProfileImageUrl);
                    } else {
                        // Use Firebase Auth data if Firestore doc doesn't exist
                        inputName.setText(user.getDisplayName() != null ? user.getDisplayName() : "");
                        inputEmail.setText(user.getEmail() != null ? user.getEmail() : "");
                        loadProfileImage(null);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading user data", e);
                    
                    // If server fails, try cache
                    if (e.getMessage() != null && (e.getMessage().contains("offline") || e.getMessage().contains("network") || e.getMessage().contains("UNAVAILABLE"))) {
                        // Try to get from cache
                        db.collection("users")
                                .document(user.getUid())
                                .get(Source.CACHE)
                                .addOnSuccessListener(doc -> {
                                    if (doc.exists()) {
                                        inputName.setText(doc.getString("fullName"));
                                        inputEmail.setText(doc.getString("email"));
                                        inputPhone.setText(doc.getString("phone"));
                                        currentProfileImageUrl = doc.getString("profileImage");
                                        loadProfileImage(currentProfileImageUrl);
                                        Toast.makeText(this, "Showing cached data (offline mode)", Toast.LENGTH_SHORT).show();
                                    } else {
                                        fallbackToAuthData();
                                    }
                                })
                                .addOnFailureListener(cacheError -> {
                                    fallbackToAuthData();
                                    Toast.makeText(this, "No internet connection. Using basic profile info.", Toast.LENGTH_LONG).show();
                                });
                    } else {
                        // Other error
                        fallbackToAuthData();
                        Toast.makeText(this, "Error loading data: " + (e.getMessage() != null ? e.getMessage() : "Unknown error"), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void fallbackToAuthData() {
        if (user != null) {
            inputName.setText(user.getDisplayName() != null ? user.getDisplayName() : "");
            inputEmail.setText(user.getEmail() != null ? user.getEmail() : "");
            loadProfileImage(null);
        }
    }

    private void loadProfileImage(String profileImageUrl) {
        imgProgress.setVisibility(View.VISIBLE);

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
                    .into(profileImage);
        } else {
            profileImage.setImageResource(R.drawable.person1);
        }

        imgProgress.setVisibility(View.GONE);
    }

    private void showImagePickerDialog() {
        // Simple implementation - just open gallery
        // You can enhance this with a dialog to choose camera or gallery
        openGallery();
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_IMAGE);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        startActivityForResult(intent, CAPTURE_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        try {
            if (requestCode == PICK_IMAGE) {
                Uri imgUri = data.getData();
                selectedImageBitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imgUri);
            } else if (requestCode == CAPTURE_IMAGE) {
                selectedImageBitmap = (Bitmap) data.getExtras().get("data");
            }

            if (selectedImageBitmap != null) {
                profileImage.setImageBitmap(selectedImageBitmap);
            }

        } catch (Exception e) {
            Toast.makeText(this, "Failed to load image!", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "onActivityResult error", e);
        }
    }

    private void saveChanges() {
        if (user == null) {
            Toast.makeText(this, "User not found", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = inputName.getText().toString().trim();
        String email = inputEmail.getText().toString().trim();
        String phone = inputPhone.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        // If new image selected, upload it first
        if (selectedImageBitmap != null) {
            uploadProfileImage(selectedImageBitmap, (imageUrl) -> {
                saveProfileData(name, email, phone, imageUrl);
            });
        } else {
            // No new image, just save profile data with existing image URL
            saveProfileData(name, email, phone, currentProfileImageUrl);
        }
    }

    private void uploadProfileImage(Bitmap bitmap, ImageUploadCallback callback) {
        imgProgress.setVisibility(View.VISIBLE);

        new Thread(() -> {
            try {
                String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
                String apiKey = BuildConfig.CLOUDINARY_API_KEY;
                String apiSecret = BuildConfig.CLOUDINARY_API_SECRET;

                if (cloudName == null || cloudName.isEmpty() ||
                        apiKey == null || apiKey.isEmpty() ||
                        apiSecret == null || apiSecret.isEmpty()) {
                    throw new IllegalStateException("Cloudinary credentials are not set");
                }

                Map<String, String> config = new HashMap<>();
                config.put("cloud_name", cloudName);
                config.put("api_key", apiKey);
                config.put("api_secret", apiSecret);

                Cloudinary cloudinary = new Cloudinary(config);

                // Convert bitmap to file
                File tempFile = bitmapToTempFile(bitmap);
                if (tempFile == null) {
                    throw new Exception("Failed to prepare image file");
                }

                Map uploadParams = new HashMap<>();
                uploadParams.put("folder", "profile_images");
                uploadParams.put("public_id", "profile_" + user.getUid());

                Map result = cloudinary.uploader().upload(tempFile, uploadParams);
                String cloudUrl = (String) result.get("secure_url");

                // Clean up temp file
                tempFile.delete();

                runOnUiThread(() -> {
                    imgProgress.setVisibility(View.GONE);
                    callback.onSuccess(cloudUrl);
                });

            } catch (Exception e) {
                Log.e(TAG, "Cloudinary upload error", e);
                runOnUiThread(() -> {
                    imgProgress.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to upload image: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                });
            }
        }).start();
    }

    private File bitmapToTempFile(Bitmap bitmap) {
        try {
            File file = new File(getCacheDir(), "profile_img_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            fos.flush();
            fos.close();
            return file;
        } catch (Exception e) {
            Log.e(TAG, "Failed to save temp image", e);
            return null;
        }
    }

    private void saveProfileData(String name, String email, String phone, String profileImageUrl) {
        Map<String, Object> map = new HashMap<>();
        map.put("fullName", name);
        map.put("email", email);
        map.put("phone", phone);
        if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
            map.put("profileImage", profileImageUrl);
        }

        // Use set() with merge instead of update() to handle both create and update cases
        // This will create the document if it doesn't exist, or update it if it does
        db.collection("users")
                .document(user.getUid())
                .set(map, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    // Also update Firebase Auth profile
                    updateFirebaseAuthProfile(name, profileImageUrl);
                    
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(this, "Profile updated successfully", Toast.LENGTH_SHORT).show();
                    finish(); // return to ProfileActivity
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    String errorMsg = e.getMessage();
                    if (errorMsg != null && errorMsg.contains("PERMISSION_DENIED")) {
                        Toast.makeText(this, "Update failed: Permission denied. Please check Firestore rules.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Update failed: " + (errorMsg != null ? errorMsg : "Unknown error"), Toast.LENGTH_SHORT).show();
                    }
                    Log.e(TAG, "Error updating profile", e);
                });
    }

    private void updateFirebaseAuthProfile(String name, String profileImageUrl) {
        // Update Firebase Auth display name if changed
        if (name != null && !name.isEmpty() && !name.equals(user.getDisplayName())) {
            com.google.firebase.auth.UserProfileChangeRequest profileUpdates = 
                new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build();
            
            user.updateProfile(profileUpdates)
                .addOnFailureListener(e -> Log.e(TAG, "Failed to update Auth profile", e));
        }
    }

    interface ImageUploadCallback {
        void onSuccess(String imageUrl);
    }
}
