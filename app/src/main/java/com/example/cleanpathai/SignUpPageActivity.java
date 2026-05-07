package com.example.cleanpathai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ScrollView;

public class SignUpPageActivity extends AppCompatActivity {

    EditText inputFullName, inputPhone, inputEmail, inputPassword, inputConfirmPassword;
    Button btnSignUp;
    TextView goToLogin;
    TextView txtTerms;
    CheckBox checkUserAgreement;

    FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.signup_page);

        mAuth = FirebaseAuth.getInstance();
        inputFullName = findViewById(R.id.inputFullName);
        inputPhone = findViewById(R.id.inputPhone);
        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        inputConfirmPassword = findViewById(R.id.inputConfirmPassword);
        checkUserAgreement = findViewById(R.id.checkUserAgreement);
        txtTerms = findViewById(R.id.txtTerms);
        txtTerms.setOnClickListener(v -> showTermsDialog());
        btnSignUp = findViewById(R.id.btnLogin);
        goToLogin = findViewById(R.id.goToLogin);

        btnSignUp.setOnClickListener(v -> signUpUser());
        goToLogin.setOnClickListener(v ->
                startActivity(new Intent(SignUpPageActivity.this, LoginPageActivity.class)));
    }

    private void showTermsDialog() {

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Terms & Conditions");

        ScrollView scrollView = new ScrollView(this);
        TextView termsText = new TextView(this);

        termsText.setText(
                "Welcome to CleanPath AI.\n\n" +
                        "By creating an account, you agree to:\n\n" +
                        "1. Provide accurate information.\n" +
                        "2. Use the app responsibly.\n" +
                        "3. Not misuse or abuse the reporting system.\n" +
                        "4. Respect community guidelines.\n\n" +
                        "Your data will be securely stored and used only " +
                        "for improving CleanPath AI services.\n\n" +
                        "Thank you for supporting a cleaner community!"
        );

        termsText.setPadding(40, 40, 40, 40);
        termsText.setTextSize(14);

        scrollView.addView(termsText);
        builder.setView(scrollView);

        builder.setPositiveButton("Accept", (dialog, which) -> {
            checkUserAgreement.setChecked(true);
            dialog.dismiss();
        });

        builder.setNegativeButton("Decline", (dialog, which) -> {
            checkUserAgreement.setChecked(false);
            dialog.dismiss();
        });

        builder.show();
    }

    private void signUpUser() {

        String fullName = inputFullName.getText().toString().trim();
        String phoneNumber = inputPhone.getText().toString().trim();
        String email = inputEmail.getText().toString().trim();
        String password = inputPassword.getText().toString().trim();
        String confirmPassword = inputConfirmPassword.getText().toString().trim();

        if (fullName.isEmpty() || phoneNumber.isEmpty() || email.isEmpty()
                || password.isEmpty() || confirmPassword.isEmpty()) {

            Toast.makeText(this, "Please fill out all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!checkUserAgreement.isChecked()) {
            Toast.makeText(this, "You must agree to the User Agreement", Toast.LENGTH_SHORT).show();
            return;
        }

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {

                    if (!task.isSuccessful()) {
                        Toast.makeText(this,
                                "Error: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    String uid = mAuth.getCurrentUser().getUid();

                    Map<String, Object> userMap = new HashMap<>();
                    userMap.put("fullName", fullName);
                    userMap.put("phone", phoneNumber);
                    userMap.put("email", email);
                    userMap.put("profileImage", ""); // default empty



                    FirebaseFirestore.getInstance()
                            .collection("users")
                            .document(uid)
                            .set(userMap)
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Account created!", Toast.LENGTH_SHORT).show();

                                // ✅ FIXED → Go to HOME SCREEN, not profile
                                startActivity(new Intent(SignUpPageActivity.this, HomeScreenActivity.class));
                                finish();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(this,
                                            "Firestore Error: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show());
                });
    }
}
