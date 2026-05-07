package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;

import java.util.Random;

public class ForgotPasswordActivity extends AppCompatActivity {

    private TextInputEditText inputEmail;
    private Button btnResetPassword;
    private TextView backToLogin;

    private FirebaseAuth auth;
    private EmailService emailService;

    private static final String CHANNEL_ID = "reset_password_channel";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.forgot_password_activity);

        initViews();
        initFirebase();
        initEmailService();
        createNotificationChannel();
        setListeners();
    }

    private void initViews() {
        inputEmail = findViewById(R.id.inputEmail);
        btnResetPassword = findViewById(R.id.btnResetPassword);
        backToLogin = findViewById(R.id.backToLogin);
    }

    private void initFirebase() {
        auth = FirebaseAuth.getInstance();
    }

    private void initEmailService() {
        emailService = new EmailService(this);
    }

    private void setListeners() {

        // RESET PASSWORD + SEND OTP
        btnResetPassword.setOnClickListener(v -> {
            String email = inputEmail.getText().toString().trim();

            if (TextUtils.isEmpty(email)) {
                inputEmail.setError("Enter your email");
                return;
            }

            // Generate OTP
            int otp = new Random().nextInt(900000) + 100000;

            // Send OTP via email service
            emailService.sendOtpEmail(email, otp, new EmailService.EmailCallback() {
                @Override
                public void onSuccess() {
                    runOnUiThread(() -> {
                        // Show OTP using notification (as backup)
                        showOtpNotification(otp);

                        // Also send Firebase password reset email
                        auth.sendPasswordResetEmail(email)
                                .addOnSuccessListener(aVoid -> {
                                    // Go to OTP Verification screen
                                    Intent intent = new Intent(ForgotPasswordActivity.this, OtpVerifyActivity.class);
                                    intent.putExtra("email", email);
                                    intent.putExtra("otp", otp);
                                    startActivity(intent);

                                    Toast.makeText(ForgotPasswordActivity.this, 
                                            "OTP has been sent to your email. Please check your inbox.", 
                                            Toast.LENGTH_LONG).show();
                                })
                                .addOnFailureListener(e -> {
                                    // Even if Firebase email fails, OTP was sent via EmailService
                                    Intent intent = new Intent(ForgotPasswordActivity.this, OtpVerifyActivity.class);
                                    intent.putExtra("email", email);
                                    intent.putExtra("otp", otp);
                                    startActivity(intent);

                                    Toast.makeText(ForgotPasswordActivity.this, 
                                            "OTP sent to your email. Please check your inbox.", 
                                            Toast.LENGTH_LONG).show();
                                });
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        // Only show error if it's a critical email sending failure
                        if (error.contains("Email service error") || error.contains("Failed to send email")) {
                            Toast.makeText(ForgotPasswordActivity.this, 
                                    "Email service unavailable. OTP shown in notification.", 
                                    Toast.LENGTH_LONG).show();
                        } else {
                            // For other errors (like Firestore), silently continue
                            // OTP is still valid via intent
                        }
                        
                        // Fallback: show OTP in notification
                        showOtpNotification(otp);
                        
                        // Go to OTP Verification screen
                        Intent intent = new Intent(ForgotPasswordActivity.this, OtpVerifyActivity.class);
                        intent.putExtra("email", email);
                        intent.putExtra("otp", otp);
                        startActivity(intent);
                    });
                }
            });
        });

        // GO BACK TO LOGIN
        backToLogin.setOnClickListener(v ->
                startActivity(new Intent(ForgotPasswordActivity.this, LoginPageActivity.class))
        );
    }

    private void showOtpNotification(int otp) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_email)
                .setContentTitle("CleanPath AI - OTP Code")
                .setContentText("Your password reset OTP: " + otp)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManagerCompat manager = NotificationManagerCompat.from(this);
        manager.notify(1002, builder.build());
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            String name = "Password Reset OTP";
            String description = "OTP for password reset verification";

            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(description);

            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }
}
