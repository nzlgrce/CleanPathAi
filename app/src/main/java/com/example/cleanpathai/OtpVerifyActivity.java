package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;

public class OtpVerifyActivity extends AppCompatActivity {

    private EditText inputOtp;
    private Button btnVerify;

    private int correctOtp;
    private String email;

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.otp_verify_activity);

        inputOtp = findViewById(R.id.inputOtp);
        btnVerify = findViewById(R.id.btnVerify);

        correctOtp = getIntent().getIntExtra("otp", 0);
        email = getIntent().getStringExtra("email");

        auth = FirebaseAuth.getInstance();

        btnVerify.setOnClickListener(v -> {

            String enteredOtp = inputOtp.getText().toString().trim();

            if (!enteredOtp.equals(String.valueOf(correctOtp))) {
                Toast.makeText(this, "Incorrect OTP", Toast.LENGTH_SHORT).show();
                return;
            }

            // OTP VERIFIED
            Toast.makeText(this, "OTP Verified!", Toast.LENGTH_SHORT).show();

            // ⭐ Send Firebase reset-password email
            auth.sendPasswordResetEmail(email)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {

                            Toast.makeText(this,
                                    "A password reset link has been sent to your email.",
                                    Toast.LENGTH_LONG).show();

                            // Go back to Login
                            Intent intent = new Intent(this, LoginPageActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                            finish();

                        } else {
                            Toast.makeText(this,
                                    "Failed to send reset email: " + task.getException().getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }
}
