package com.example.cleanpathai;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SplashScreenActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.splash_screen_activity);

        ImageView logo = findViewById(R.id.logoImage);
        ImageView glowBackground = findViewById(R.id.glowBackground);
        TextView appName = findViewById(R.id.appName);
        TextView tagline = findViewById(R.id.tagline);
        ProgressBar loadingIndicator = findViewById(R.id.loadingIndicator);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Start animations
        startAnimations(logo, glowBackground, appName, tagline, loadingIndicator);

        // Delay and check login status
        new Handler().postDelayed(() -> {
            // Check if user is already logged in
            FirebaseUser currentUser = mAuth.getCurrentUser();
            
            Intent intent;
            if (currentUser != null) {
                // User is already logged in, go to home screen
                intent = new Intent(SplashScreenActivity.this, HomeScreenActivity.class);
            } else {
                // User is not logged in, go to login screen
                intent = new Intent(SplashScreenActivity.this, LoginPageActivity.class);
            }
            
            startActivity(intent);
            finish();
        }, 3000);
    }

    private void startAnimations(ImageView logo, ImageView glow, TextView appName, TextView tagline, ProgressBar loading) {
        // Set initial alpha to 0
        logo.setAlpha(0f);
        glow.setAlpha(0f);
        appName.setAlpha(0f);
        tagline.setAlpha(0f);
        loading.setAlpha(0f);

        // Logo fade in and scale animation
        ObjectAnimator logoFadeIn = ObjectAnimator.ofFloat(logo, "alpha", 0f, 1f);
        ObjectAnimator logoScaleX = ObjectAnimator.ofFloat(logo, "scaleX", 0.8f, 1f);
        ObjectAnimator logoScaleY = ObjectAnimator.ofFloat(logo, "scaleY", 0.8f, 1f);
        
        AnimatorSet logoAnim = new AnimatorSet();
        logoAnim.playTogether(logoFadeIn, logoScaleX, logoScaleY);
        logoAnim.setDuration(800);
        logoAnim.setInterpolator(new DecelerateInterpolator());
        logoAnim.start();

        // Glow fade in animation
        ObjectAnimator glowFadeIn = ObjectAnimator.ofFloat(glow, "alpha", 0f, 0.6f);
        glowFadeIn.setDuration(1000);
        glowFadeIn.setStartDelay(200);
        glowFadeIn.start();

        // App name fade in and slide up
        ObjectAnimator nameFadeIn = ObjectAnimator.ofFloat(appName, "alpha", 0f, 1f);
        ObjectAnimator nameTranslateY = ObjectAnimator.ofFloat(appName, "translationY", 30f, 0f);
        
        AnimatorSet nameAnim = new AnimatorSet();
        nameAnim.playTogether(nameFadeIn, nameTranslateY);
        nameAnim.setDuration(600);
        nameAnim.setStartDelay(400);
        nameAnim.setInterpolator(new DecelerateInterpolator());
        nameAnim.start();

        // Tagline fade in
        ObjectAnimator taglineFadeIn = ObjectAnimator.ofFloat(tagline, "alpha", 0f, 1f);
        taglineFadeIn.setDuration(600);
        taglineFadeIn.setStartDelay(600);
        taglineFadeIn.start();

        // Loading indicator fade in
        ObjectAnimator loadingFadeIn = ObjectAnimator.ofFloat(loading, "alpha", 0f, 1f);
        loadingFadeIn.setDuration(500);
        loadingFadeIn.setStartDelay(800);
        loadingFadeIn.start();
    }
}
