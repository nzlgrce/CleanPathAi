package com.example.cleanpathai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentActivity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.util.Log;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReportWasteActivity extends AppCompatActivity {

    private static final String TAG = "ReportWasteActivity";

    private ImageView imgPreview, btnBack;
    private Button btnCamera, btnGallery, btnSubmit, btnAnalyze;
    private Button btnSelectLocation;
    private EditText etDescription, etRisk;
    private TextView tvProgress;
    private Spinner spCategory;
    private View loadingOverlay;
    private TextView tvLoadingText;
    private TextView tvSelectedLocation;
    private double selectedLatitude = 9.735619;
    private double selectedLongitude = 123.812421;

    private static final int PICK_IMAGE = 100;
    private static final int CAPTURE_IMAGE = 200;
    private Bitmap selectedImage = null;

    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private OpenRouterService openRouterService;
    private boolean isAnalyzing = false;

    // Fixed location
    private static final String FIXED_LOCATION = "Tagbilaran City, Bohol";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.report_waste_activity);

        initViews();
        initFirestore();
        initStorage();

        // Initialize OpenRouter Service
        openRouterService = new OpenRouterService(this);

        btnGallery.setOnClickListener(v -> openGallery());
        btnCamera.setOnClickListener(v -> openCamera());
        btnAnalyze.setOnClickListener(v -> {
            if (!isAnalyzing) {
                showLoading("Analyzing image with AI...");
                analyzeImageWithAI();
            }
        });
        btnSubmit.setOnClickListener(v -> showSubmitConfirmation());

        // Set up location selection button
        btnSelectLocation.setOnClickListener(v -> selectLocationOnMap());

        btnBack.setOnClickListener(v -> finish());
    }

    private void initFirestore() {
        db = FirebaseFirestore.getInstance();
    }

    private void initStorage() {
        storage = FirebaseStorage.getInstance();
    }

    private void initViews() {
        imgPreview = findViewById(R.id.imgPreview);
        btnBack = findViewById(R.id.btnBack);
        btnCamera = findViewById(R.id.btnCamera);
        btnGallery = findViewById(R.id.btnGallery);
        btnAnalyze = findViewById(R.id.btnAnalyze);
        btnSubmit = findViewById(R.id.btnSubmit);
        tvProgress = findViewById(R.id.tvProgress);
        loadingOverlay = findViewById(R.id.loadingOverlay);
        tvLoadingText = findViewById(R.id.tvLoadingText);
        btnSelectLocation = findViewById(R.id.btnSelectLocation);

        spCategory = findViewById(R.id.spCategory);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.waste_categories,
                R.layout.spinner_item
        );

        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spCategory.setAdapter(adapter);

        etDescription = findViewById(R.id.etDescription);
        etRisk = findViewById(R.id.etRisk);
        tvSelectedLocation = findViewById(R.id.tvSelectedLocation);

        // Verify all views are properly initialized
        if (etDescription == null) {
            Log.e(TAG, "etDescription is null! Check your layout file.");
        }
        if (etRisk == null) {
            Log.e(TAG, "etRisk is null! Check your layout file.");
        }
        if (spCategory == null) {
            Log.e(TAG, "spCategory is null! Check your layout file.");
        }

        // Make description scrollable inside the ScrollView
        if (etDescription != null) {
            etDescription.setMovementMethod(new android.text.method.ScrollingMovementMethod());
            etDescription.setVerticalScrollBarEnabled(true);
            etDescription.setScrollContainer(true);

            // Handle nested scrolling - allow the EditText to scroll independently
            etDescription.setOnTouchListener((v, event) -> {
                if (v.hasFocus()) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    switch (event.getAction() & android.view.MotionEvent.ACTION_MASK) {
                        case android.view.MotionEvent.ACTION_UP:
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            break;
                    }
                }
                return false;
            });

            etDescription.setFocusable(true);
            etDescription.setFocusableInTouchMode(true);
        }

        // Set up risk field
        if (etRisk != null) {
            etRisk.setFocusable(false);
            etRisk.setClickable(true);
            etRisk.setOnClickListener(v -> showRiskLevelDialog());
        }
    }

    private void showRiskLevelDialog() {
        String[] riskOptions = {
                "Low Risk - Paper, Biodegradable",
                "Moderate Risk - Plastic, Metal",
                "High Risk - Hazardous, Electronic Waste, Glass"
        };

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Select Risk Level")
                .setItems(riskOptions, (dialog, which) -> {

                    String selectedRisk = "";

                    switch (which) {
                        case 0:
                            selectedRisk = "Low Risk";
                            break;
                        case 1:
                            selectedRisk = "Moderate Risk";
                            break;
                        case 2:
                            selectedRisk = "High Risk";
                            break;
                    }

                    if (etRisk != null) {
                        etRisk.setText(selectedRisk);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------- IMAGE PICKERS ----------------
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

        // Handle result from MapSelectionActivity
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null) {
            selectedLatitude = data.getDoubleExtra("latitude", 9.735619);
            selectedLongitude = data.getDoubleExtra("longitude", 123.812421);

            // Update the location display
            if (tvSelectedLocation != null) {
                String locationText = String.format("Lat: %.6f, Lng: %.6f", selectedLatitude, selectedLongitude);
                tvSelectedLocation.setText(locationText);
            }

            Toast.makeText(this, "Location selected successfully!", Toast.LENGTH_SHORT).show();
            return; // Exit early since we've handled the map selection
        }

        // Handle image picking results
        if (resultCode != RESULT_OK || data == null) return;

        try {
            if (requestCode == PICK_IMAGE) {
                Uri imgUri = data.getData();
                selectedImage = MediaStore.Images.Media.getBitmap(getContentResolver(), imgUri);
            } else if (requestCode == CAPTURE_IMAGE) {
                selectedImage = (Bitmap) data.getExtras().get("data");
            }

            imgPreview.setImageBitmap(selectedImage);

            // Clear previous AI fields with null checks
            if (spCategory != null) {
                spCategory.setSelection(0); // Reset to first item
            }
            if (etRisk != null) {
                etRisk.setText("");
            }
            if (etDescription != null) {
                etDescription.setText("");
            }
            if (tvProgress != null) {
                tvProgress.setText("");
                tvProgress.setVisibility(View.GONE);
            }

        } catch (Exception e) {
            Toast.makeText(this, "Failed to load image!", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "onActivityResult error", e);
        }
    }

    // Location Based Detector
    private String getAddressFromLatLng(double latitude, double longitude) {
        try {
            android.location.Geocoder geocoder =
                    new android.location.Geocoder(this, java.util.Locale.getDefault());

            java.util.List<android.location.Address> addresses =
                    geocoder.getFromLocation(latitude, longitude, 1);

            if (addresses != null && !addresses.isEmpty()) {
                android.location.Address address = addresses.get(0);
                return address.getAddressLine(0); // full address
            }

        } catch (Exception e) {
            Log.e(TAG, "Geocoder error", e);
        }

        return "Unknown Location";
    }

    // ---------------- AI ANALYSIS ----------------
    private void analyzeImageWithAI() {
        if (selectedImage == null) {
            Toast.makeText(this, "Please select or capture an image first.", Toast.LENGTH_SHORT).show();
            hideLoading();
            return;
        }

        if (isAnalyzing) {
            Toast.makeText(this, "Analysis already in progress...", Toast.LENGTH_SHORT).show();
            return;
        }

        isAnalyzing = true;

        if (tvProgress != null) {
            tvProgress.setText("Analyzing image with AI...");
            tvProgress.setVisibility(View.VISIBLE);
        }
        btnAnalyze.setEnabled(false);

        openRouterService.analyzeImage(selectedImage, new OpenRouterService.OpenRouterCallback() {
            @Override
            public void onSuccess(String response) {
                runOnUiThread(() -> {
                    Log.d(TAG, "AI Analysis successful: " + response);
                    handleAIResponse(response);
                    hideLoading();
                    btnAnalyze.setEnabled(true);
                    isAnalyzing = false;

                    if (tvProgress != null) {
                        tvProgress.setText("✓ AI analysis complete!");
                        tvProgress.setVisibility(View.VISIBLE);
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    Log.e(TAG, "AI Analysis error: " + error);
                    isAnalyzing = false;

                    String errorMsg = error;
                    boolean shouldFallback = false;

                    if (error.contains("429") || error.contains("Rate limit")) {
                        errorMsg = "AI is currently busy. Using offline detection...";
                        shouldFallback = true;
                    } else if (error.contains("quota") || error.contains("insufficient")) {
                        errorMsg = "AI quota exceeded. Using offline detection...";
                        shouldFallback = true;
                    } else if (error.contains("Connection") || error.contains("Network")) {
                        errorMsg = "No internet connection. Using offline detection...";
                        shouldFallback = true;
                    } else {
                        errorMsg = "AI unavailable. Using offline detection...";
                        shouldFallback = true;
                    }

                    Toast.makeText(ReportWasteActivity.this, errorMsg, Toast.LENGTH_LONG).show();

                    if (tvProgress != null) {
                        tvProgress.setText("Switching to offline detection...");
                        tvProgress.setVisibility(View.VISIBLE);
                    }

                    if (shouldFallback) {
                        // Fallback to ML Kit after a short delay
                        new Handler().postDelayed(() -> {
                            analyzeImageWithMLKit();
                        }, 1000);
                    } else {
                        hideLoading();
                        btnAnalyze.setEnabled(true);
                    }
                });
            }
        });
    }

    private void handleAIResponse(String response) {
        if (response == null || response.trim().isEmpty()) {
            Toast.makeText(this, "AI returned empty response. Using offline detection...", Toast.LENGTH_SHORT).show();
            analyzeImageWithMLKit();
            return;
        }

        OpenRouterService.WasteAnalysisResult result = openRouterService.parseWasteAnalysis(response);
        if (result == null) {
            Toast.makeText(this, "Failed to parse AI response. Using offline detection...", Toast.LENGTH_SHORT).show();
            analyzeImageWithMLKit();
            return;
        }

        // Set spinner selection with null check
        if (spCategory != null && result.category != null && !result.category.isEmpty()) {
            setSpinnerSelection(spCategory, result.category);
        }

        // Set risk with null check
        if (etRisk != null) {
            String riskText = result.risk != null && !result.risk.isEmpty() ? result.risk : "Unknown";
            etRisk.setText(riskText);
        }

        // Set description with null check
        if (etDescription != null) {
            String descText = result.description != null && !result.description.isEmpty()
                    ? result.description
                    : response;
            etDescription.setText(descText);
        }

        Toast.makeText(this, "✓ AI analysis completed successfully!", Toast.LENGTH_SHORT).show();
    }

    // ---------------- ML KIT ANALYSIS (FALLBACK) ----------------
    private void analyzeImageWithMLKit() {
        if (selectedImage == null) {
            Toast.makeText(this, "Please select or capture an image first.", Toast.LENGTH_SHORT).show();
            hideLoading();
            btnAnalyze.setEnabled(true);
            return;
        }

        showLoading("Running offline AI detection...");

        InputImage image;
        try {
            image = InputImage.fromBitmap(selectedImage, 0);
        } catch (Exception e) {
            Toast.makeText(this, "Failed to create image for analysis.", Toast.LENGTH_SHORT).show();
            if (tvProgress != null) {
                tvProgress.setText("");
                tvProgress.setVisibility(View.GONE);
            }
            hideLoading();
            btnAnalyze.setEnabled(true);
            return;
        }

        ImageLabelerOptions options = new ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.45f)
                .build();

        ImageLabeler labeler = ImageLabeling.getClient(options);

        labeler.process(image)
                .addOnSuccessListener(this::handleMlkitLabels)
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Offline detection failed. Please fill manually.", Toast.LENGTH_LONG).show();
                    if (tvProgress != null) {
                        tvProgress.setText("Detection failed. Please fill fields manually.");
                        tvProgress.setVisibility(View.VISIBLE);
                    }
                    hideLoading();
                    btnAnalyze.setEnabled(true);
                    Log.e(TAG, "MLKit failure", e);
                });
    }

    private void handleMlkitLabels(List<ImageLabel> labels) {
        if (labels == null || labels.isEmpty()) {
            if (tvProgress != null) {
                tvProgress.setText("No waste detected. Please fill fields manually.");
                tvProgress.setVisibility(View.VISIBLE);
            }
            Toast.makeText(this, "Could not detect waste type. Please select manually.", Toast.LENGTH_LONG).show();
            hideLoading();
            btnAnalyze.setEnabled(true);
            return;
        }

        StringBuilder descBuilder = new StringBuilder();
        String decidedCategory = "Unknown";
        String decidedRisk = "Unknown";

        int limit = Math.min(labels.size(), 5);
        for (int i = 0; i < limit; i++) {
            ImageLabel label = labels.get(i);
            String text = label.getText();
            float confidence = label.getConfidence();

            descBuilder.append(text).append(" (").append(String.format("%.0f%%", confidence * 100)).append(")");
            if (i < limit - 1) descBuilder.append(", ");

            String cat = mapLabelToCategory(text.toLowerCase());
            if (!cat.equals("Unknown")) {
                decidedCategory = cat;
                decidedRisk = mapCategoryToRisk(cat);
                if (confidence >= 0.6f) break;
            }
        }

        if (decidedCategory.equals("Unknown") && !labels.isEmpty()) {
            ImageLabel top = labels.get(0);
            decidedCategory = mapLabelToCategory(top.getText().toLowerCase());
            decidedRisk = mapCategoryToRisk(decidedCategory);
        }

        // Set values with null checks
        if (spCategory != null) {
            setSpinnerSelection(spCategory, decidedCategory);
        }

        if (etRisk != null) {
            etRisk.setText(decidedRisk);
        }

        if (etDescription != null) {
            String finalDesc = "Detected: " + descBuilder.toString();
            etDescription.setText(finalDesc);
        }

        if (tvProgress != null) {
            tvProgress.setText("✓ Offline detection complete!");
            tvProgress.setVisibility(View.VISIBLE);
        }

        Toast.makeText(this, "✓ Offline detection completed!", Toast.LENGTH_SHORT).show();
        hideLoading();
        btnAnalyze.setEnabled(true);
    }

    /**
     * Launch MapSelectionActivity to select a location
     */
    private void selectLocationOnMap() {
        Intent intent = new Intent(this, MapSelectionActivity.class);
        startActivityForResult(intent, 1001);
    }

    private String mapLabelToCategory(@NonNull String label) {
        if (label.contains("plastic") || label.contains("bottle")) return "Plastic Waste";
        if (label.contains("glass")) return "Glass Waste";
        if (label.contains("metal") || label.contains("can") || label.contains("aluminum")) return "Metal Waste";
        if (label.contains("paper") || label.contains("cardboard")) return "Paper/Cardboard";
        if (label.contains("food") || label.contains("banana") || label.contains("apple") || label.contains("organic")) return "Biodegradable Waste";
        if (label.contains("hazard") || label.contains("battery") || label.contains("chemical") || label.contains("needle")) return "Hazardous Waste";
        if (label.contains("electronic") || label.contains("computer") || label.contains("phone")) return "Electronic Waste";
        if (label.contains("garbage") || label.contains("trash") || label.contains("rubbish") || label.contains("litter")) return "General Waste";
        return "General Waste";
    }

    private String mapCategoryToRisk(String category) {
        switch (category) {
            case "Hazardous Waste":
            case "Electronic Waste":
                return "High Risk";
            case "Plastic Waste":
            case "Metal Waste":
            case "Glass Waste":
                return "Moderate Risk";
            case "Biodegradable Waste":
            case "Paper/Cardboard":
                return "Low Risk";
            default:
                return "Unknown";
        }
    }

    // ---------------- CLOUDINARY UPLOAD (ASYNC) ----------------
    private void uploadFileToCloudinaryAsync(File fileToUpload, UploadCallback callback) {
        if (tvProgress != null) {
            tvProgress.setText("Uploading image...");
            tvProgress.setVisibility(View.VISIBLE);
        }
        btnSubmit.setEnabled(false);

        new Thread(() -> {
            try {
                String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
                String apiKey = BuildConfig.CLOUDINARY_API_KEY;
                String apiSecret = BuildConfig.CLOUDINARY_API_SECRET;

                if (cloudName == null || cloudName.isEmpty() ||
                        apiKey == null || apiKey.isEmpty() ||
                        apiSecret == null || apiSecret.isEmpty()) {
                    throw new IllegalStateException("Cloudinary credentials are not set (BuildConfig).");
                }

                Map<String, String> config = new HashMap<>();
                config.put("cloud_name", cloudName);
                config.put("api_key", apiKey);
                config.put("api_secret", apiSecret);

                Cloudinary cloudinary = new Cloudinary(config);

                Map result = cloudinary.uploader().upload(fileToUpload, ObjectUtils.emptyMap());
                String cloudUrl = (String) result.get("secure_url");

                runOnUiThread(() -> {
                    if (tvProgress != null) {
                        tvProgress.setText("Upload complete.");
                        tvProgress.setVisibility(View.VISIBLE);
                    }
                    btnSubmit.setEnabled(true);
                    callback.onSuccess(cloudUrl);
                });

            } catch (Exception e) {
                Log.e(TAG, "Cloudinary upload error", e);
                runOnUiThread(() -> {
                    if (tvProgress != null) {
                        tvProgress.setText("");
                        tvProgress.setVisibility(View.GONE);
                    }
                    btnSubmit.setEnabled(true);
                    callback.onError(e);
                });
            }
        }).start();
    }

    interface UploadCallback {
        void onSuccess(String url);
        void onError(Exception e);
    }

    private void showSubmitConfirmation() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Confirm Report Submission")
                .setMessage("Are you sure you want to submit this waste report?")
                .setPositiveButton("Yes", (dialog, which) -> submitReportInternal())
                .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                .show();
    }

    // ---------------- REPORT SUBMISSION ----------------
    private void submitReportInternal() {
        if (selectedImage == null) {
            Toast.makeText(this, "Select or capture an image before submitting.", Toast.LENGTH_SHORT).show();
            return;
        }

        String category = spCategory != null ? spCategory.getSelectedItem().toString() : "Unknown";
        String description = etDescription != null ? etDescription.getText().toString().trim() : "";
        String risk = etRisk != null ? etRisk.getText().toString().trim() : "";
        String fullLocation = getAddressFromLatLng(selectedLatitude, selectedLongitude);

        // Validation - ensure required fields are filled
        if (category.equals("Select Category")) {
            Toast.makeText(this, "Please select a category.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (description.isEmpty()) {
            Toast.makeText(this, "Please enter a description or use AI to analyze.", Toast.LENGTH_SHORT).show();
            if (etDescription != null) {
                etDescription.requestFocus();
            }
            return;
        }

        // Set default risk if not provided (and update UI)
        final String finalRisk;
        if (risk.isEmpty()) {
            finalRisk = "Unknown";
            if (etRisk != null) {
                etRisk.setText(finalRisk);
            }
        } else {
            finalRisk = risk;
        }

        // Use the full location with details
        final String finalLocation = fullLocation;

        // Create final variables for use in inner class
        final String finalCategory = category;
        final String finalDescription = description;

        if (tvProgress != null) {
            tvProgress.setText("Preparing image...");
            tvProgress.setVisibility(View.VISIBLE);
        }

        File tempFile = bitmapToTempFile(selectedImage);
        if (tempFile == null) {
            Toast.makeText(this, "Failed to prepare image.", Toast.LENGTH_SHORT).show();
            if (tvProgress != null) {
                tvProgress.setText("");
                tvProgress.setVisibility(View.GONE);
            }
            return;
        }

        // Upload to Cloudinary
        uploadFileToCloudinaryAsync(tempFile, new UploadCallback() {
            @Override
            public void onSuccess(String url) {
                // Save report to Firestore with cloudinary url
                saveReportToFirestore(finalCategory, finalDescription, finalRisk, finalLocation, url);
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(ReportWasteActivity.this, "Upload failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                if (tvProgress != null) {
                    tvProgress.setText("");
                    tvProgress.setVisibility(View.GONE);
                }
                btnSubmit.setEnabled(true);
            }
        });
    }

    private void setSpinnerSelection(Spinner spinner, String value) {
        if (spinner == null || value == null) return;

        ArrayAdapter adapter = (ArrayAdapter) spinner.getAdapter();
        if (adapter == null) return;

        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItem(i).toString().equalsIgnoreCase(value)) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private File bitmapToTempFile(Bitmap bitmap) {
        try {
            File file = new File(getCacheDir(), "report_img_" + System.currentTimeMillis() + ".jpg");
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

    private void saveReportToFirestore(String category, String description, String risk, String location, String imageUrl) {
        if (tvProgress != null) {
            tvProgress.setText("Saving report...");
            tvProgress.setVisibility(View.VISIBLE);
        }
        btnSubmit.setEnabled(false);

        Map<String, Object> report = new HashMap<>();
        report.put("category", category);
        report.put("description", description);
        report.put("risk", risk);
        report.put("location", location);
        report.put("latitude", selectedLatitude);
        report.put("longitude", selectedLongitude);
        report.put("imageUrl", imageUrl);
        report.put("timestamp", System.currentTimeMillis());
        report.put("status", "pending");
        report.put("address", location);

        // Add optional user id if auth present
        com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            report.put("userId", currentUser.getUid());
        }

        db.collection("reports")
                .add(report)
                .addOnSuccessListener(documentReference -> {
                    String reportId = documentReference.getId();
                    createNotification(reportId, category, location);

                    Toast.makeText(this, "✓ Report submitted successfully!", Toast.LENGTH_LONG).show();
                    if (tvProgress != null) {
                        tvProgress.setText("");
                        tvProgress.setVisibility(View.GONE);
                    }
                    btnSubmit.setEnabled(true);

                    // Safely navigate to ViewReportsActivity
                    Intent i = new Intent(ReportWasteActivity.this, ViewReportsActivity.class);
                    i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(i);
                    finish();
                })
                .addOnFailureListener(e -> {
                    String errorMsg = e.getMessage();
                    if (errorMsg != null && errorMsg.contains("PERMISSION_DENIED")) {
                        Toast.makeText(this, "Permission denied. Please check Firestore rules.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Failed to save report: " + errorMsg, Toast.LENGTH_SHORT).show();
                    }
                    if (tvProgress != null) {
                        tvProgress.setText("");
                        tvProgress.setVisibility(View.GONE);
                    }
                    btnSubmit.setEnabled(true);
                    Log.e(TAG, "Failed to save report", e);
                });
    }

    private void showLoading(String message) {
        runOnUiThread(() -> {
            if (loadingOverlay != null) {
                loadingOverlay.setVisibility(View.VISIBLE);
            }
            if (tvLoadingText != null) {
                tvLoadingText.setText(message);
            }
        });
    }

    private void hideLoading() {
        runOnUiThread(() -> {
            if (loadingOverlay != null) {
                loadingOverlay.setVisibility(View.GONE);
            }
        });
    }

    // ---------------- NOTIFICATION CREATION ----------------
    private void createNotification(String reportId, String category, String location) {
        com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        Map<String, Object> notification = new HashMap<>();
        notification.put("userId", currentUser.getUid());
        notification.put("title", "✅ Report Submitted Successfully");
        notification.put("message", "Your " + category + " waste report at " + location + " has been submitted and is now under review. Thank you for helping keep our community clean!");
        notification.put("type", "report_submitted");
        notification.put("reportId", reportId);
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("isRead", false);

        db.collection("notifications")
                .add(notification)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Notification created successfully for report: " + reportId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create notification", e);
                });
    }
}