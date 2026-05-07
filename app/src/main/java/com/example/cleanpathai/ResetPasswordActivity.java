package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;

public class ResetPasswordActivity extends AppCompatActivity {

    private EditText newPassword, confirmPassword;
    private Button btnUpdate;

    private String oobCode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.reset_password_activity);

        newPassword = findViewById(R.id.newPassword);
        confirmPassword = findViewById(R.id.confirmPassword);
        btnUpdate = findViewById(R.id.btnUpdatePassword);

        // -----------------------------------------------------------
        // 1. Read oobCode from Firebase dynamic link
        // -----------------------------------------------------------
        Uri data = getIntent().getData();
        if (data != null) {
            oobCode = data.getQueryParameter("oobCode");
        }

        if (oobCode == null) {
            Toast.makeText(this, "Invalid or missing reset code", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // -----------------------------------------------------------
        // 2. Verify the reset code
        // -----------------------------------------------------------
        FirebaseAuth.getInstance()
                .verifyPasswordResetCode(oobCode)
                .addOnSuccessListener(email -> {

                    // -----------------------------------------------------------
                    // 3. Button to update password
                    // -----------------------------------------------------------
                    btnUpdate.setOnClickListener(v -> {

                        String newPass = newPassword.getText().toString().trim();
                        String confirmPass = confirmPassword.getText().toString().trim();

                        if (newPass.isEmpty() || confirmPass.isEmpty()) {
                            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        if (!newPass.equals(confirmPass)) {
                            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        if (newPass.length() < 6) {
                            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        // -----------------------------------------------------------
                        // 4. Confirm password reset using oobCode
                        // -----------------------------------------------------------
                        FirebaseAuth.getInstance()
                                .confirmPasswordReset(oobCode, newPass)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toast.makeText(this,
                                                "Password reset successful!",
                                                Toast.LENGTH_LONG).show();

                                        Intent intent = new Intent(this, LoginPageActivity.class);
                                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                        startActivity(intent);
                                        finish();

                                    } else {
                                        Toast.makeText(this,
                                                "Reset failed: " + task.getException().getMessage(),
                                                Toast.LENGTH_LONG).show();
                                    }
                                });

                    });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this,
                            "Reset link expired or invalid",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }
}
