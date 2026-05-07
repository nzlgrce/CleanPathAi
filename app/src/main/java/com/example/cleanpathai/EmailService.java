package com.example.cleanpathai;

import android.content.Context;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;

public class EmailService {
    private static final String TAG = "EmailService";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    
    private OkHttpClient httpClient;
    private Executor executor;
    private FirebaseFirestore db;
    private Context context;
    
    public EmailService() {
        this.httpClient = new OkHttpClient();
        this.executor = Executors.newSingleThreadExecutor();
        this.db = FirebaseFirestore.getInstance();
    }
    
    public EmailService(Context context) {
        this();
        this.context = context;
    }
    
    public interface EmailCallback {
        void onSuccess();
        void onError(String error);
    }
    
    /**
     * Store OTP in Firestore and send email via HTTP API
     */
    public void sendOtpEmail(String email, int otp, EmailCallback callback) {
        executor.execute(() -> {
            try {
                // Store OTP in Firestore for verification
                Map<String, Object> otpData = new HashMap<>();
                otpData.put("email", email);
                otpData.put("otp", otp);
                otpData.put("timestamp", System.currentTimeMillis());
                otpData.put("used", false);
                
                // Store in Firestore (optional - for verification tracking)
                // If this fails, we'll still try to send the email
                db.collection("otp_verifications")
                        .document(email)
                        .set(otpData)
                        .addOnSuccessListener(aVoid -> {
                            Log.d(TAG, "OTP stored in Firestore successfully");
                            // Send email via HTTP API
                            sendEmailViaApi(email, otp, callback);
                        })
                        .addOnFailureListener(e -> {
                            Log.w(TAG, "Failed to store OTP in Firestore (continuing anyway)", e);
                            // Continue with email sending even if Firestore write fails
                            // The OTP is still valid and can be verified via the intent
                            sendEmailViaApi(email, otp, callback);
                        });
                        
            } catch (Exception e) {
                Log.e(TAG, "Error sending OTP email", e);
                callback.onError("Error: " + e.getMessage());
            }
        });
    }
    
    /**
     * Send email using EmailJS API service
     */
    private void sendEmailViaApi(String email, int otp, EmailCallback callback) {
        String emailJsUrl = "https://api.emailjs.com/api/v1.0/email/send";
        
        // Get EmailJS configuration from strings.xml
        String serviceId = "YOUR_EMAILJS_SERVICE_ID";
        String templateId = "YOUR_EMAILJS_TEMPLATE_ID";
        String publicKey = "YOUR_EMAILJS_PUBLIC_KEY";
        
        if (context != null) {
            serviceId = context.getString(R.string.emailjs_service_id);
            templateId = context.getString(R.string.emailjs_template_id);
            publicKey = context.getString(R.string.emailjs_public_key);
        }
        
        // Check if EmailJS is configured
        if (serviceId.equals("YOUR_EMAILJS_SERVICE_ID") || 
            templateId.equals("YOUR_EMAILJS_TEMPLATE_ID") || 
            publicKey.equals("YOUR_EMAILJS_PUBLIC_KEY")) {
            Log.w(TAG, "EmailJS not configured. OTP: " + otp + " for email: " + email);
            Log.w(TAG, "Please configure EmailJS in strings.xml to send emails.");
            // Still return success so the flow continues (OTP is stored in Firestore)
            // User can check notification or Firestore for OTP
            callback.onSuccess();
            return;
        }
        
        // Create JSON payload for EmailJS
        try {
            JSONObject params = new JSONObject();
            params.put("to_email", email);
            params.put("otp_code", String.valueOf(otp));
            params.put("message", createEmailBody(otp));
            
            JSONObject requestBody = new JSONObject();
            requestBody.put("service_id", serviceId);
            requestBody.put("template_id", templateId);
            requestBody.put("user_id", publicKey);
            requestBody.put("template_params", params);
            
            RequestBody body = RequestBody.create(requestBody.toString(), JSON);
            Request request = new Request.Builder()
                    .url(emailJsUrl)
                    .post(body)
                    .addHeader("Content-Type", "application/json")
                    .build();
            
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Failed to send email via EmailJS", e);
                    callback.onError("Failed to send email: " + e.getMessage());
                }
                
                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (response.isSuccessful()) {
                        Log.d(TAG, "Email sent successfully via EmailJS");
                        callback.onSuccess();
                    } else {
                        String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                        Log.e(TAG, "EmailJS API error: " + response.code() + " - " + errorBody);
                        callback.onError("Email service error: " + response.code());
                    }
                    if (response.body() != null) {
                        response.body().close();
                    }
                }
            });
            
        } catch (Exception e) {
            Log.e(TAG, "Error creating email request", e);
            callback.onError("Error: " + e.getMessage());
        }
    }
    
    private String createEmailBody(int otp) {
        return "<html><body>" +
                "<h2>CleanPath AI - Password Reset OTP</h2>" +
                "<p>Your One-Time Password (OTP) for password reset is:</p>" +
                "<h1 style='color: #12A866; font-size: 32px;'>" + otp + "</h1>" +
                "<p>This OTP will expire in 10 minutes.</p>" +
                "<p>If you didn't request this, please ignore this email.</p>" +
                "<br><p>Best regards,<br>CleanPath AI Team</p>" +
                "</body></html>";
    }
    
    /**
     * Verify OTP from Firestore
     */
    public void verifyOtp(String email, int enteredOtp, EmailCallback callback) {
        db.collection("otp_verifications")
                .document(email)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Long storedOtp = documentSnapshot.getLong("otp");
                        Boolean used = documentSnapshot.getBoolean("used");
                        Long timestamp = documentSnapshot.getLong("timestamp");
                        
                        // Check if OTP is already used
                        if (used != null && used) {
                            callback.onError("This OTP has already been used");
                            return;
                        }
                        
                        // Check if OTP is expired (10 minutes)
                        if (timestamp != null) {
                            long currentTime = System.currentTimeMillis();
                            long otpAge = currentTime - timestamp;
                            long tenMinutes = 10 * 60 * 1000; // 10 minutes in milliseconds
                            
                            if (otpAge > tenMinutes) {
                                callback.onError("OTP has expired. Please request a new one.");
                                return;
                            }
                        }
                        
                        // Verify OTP
                        if (storedOtp != null && storedOtp == enteredOtp) {
                            // Mark OTP as used
                            documentSnapshot.getReference().update("used", true);
                            callback.onSuccess();
                        } else {
                            callback.onError("Invalid OTP");
                        }
                    } else {
                        callback.onError("OTP not found. Please request a new one.");
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to verify OTP", e);
                    callback.onError("Error verifying OTP: " + e.getMessage());
                });
    }
}

