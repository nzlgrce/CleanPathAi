package com.example.cleanpathai;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginPageActivity extends AppCompatActivity {

    EditText inputEmail, inputPassword;
    Button btnLogin;
    TextView txtSignup, txtForgotPassword;

    private FirebaseAuth mAuth; // 🔥 Firebase Auth

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.login_page);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();
        
        // Check if user is already logged in
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            // User is already logged in, redirect to home screen
            startActivity(new Intent(LoginPageActivity.this, HomeScreenActivity.class));
            finish();
            return;
        }

        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        btnLogin = findViewById(R.id.btnLogin);
        txtSignup = findViewById(R.id.txtSignup);
        txtForgotPassword = findViewById(R.id.txtForgotPassword);

        // LOGIN BUTTON
        btnLogin.setOnClickListener(v -> loginUser());

        // GO TO SIGNUP PAGE
        txtSignup.setOnClickListener(v -> {
            Intent intent = new Intent(LoginPageActivity.this, SignUpPageActivity.class);
            startActivity(intent);
        });

        // FORGOT PASSWORD PAGE
        txtForgotPassword.setOnClickListener(v -> {
            Intent intent = new Intent(LoginPageActivity.this, ForgotPasswordActivity.class);
            startActivity(intent);
        });
    }

    private void loginUser() {
        String email = inputEmail.getText().toString().trim();
        String password = inputPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            inputEmail.setError("Email is required");
            return;
        }

        if (TextUtils.isEmpty(password)) {
            inputPassword.setError("Password is required");
            return;
        }

        // 🔥 Firebase Login
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Login Successful!", Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(LoginPageActivity.this, HomeScreenActivity.class));
                        finish();
                    } else {
                        Toast.makeText(this, "Invalid email or password!", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
