package com.umair.linguaquest;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseUser;

/**
 * Branded Splash Screen displayed for ~2 seconds on app launch.
 * Checks Firebase Authentication state and routes to HomeActivity or LoginActivity.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION_MS = 2000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean navigated = false;

    private final Runnable navigateRunnable = this::navigateToNextScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        playEntranceAnimation();

        // Wait ~2 seconds before checking auth state and navigating
        handler.postDelayed(navigateRunnable, SPLASH_DURATION_MS);
    }

    private void playEntranceAnimation() {
        View logoFrame = findViewById(R.id.logoFrame);
        View tvAppName = findViewById(R.id.tvAppName);
        View tvTagline = findViewById(R.id.tvTagline);

        logoFrame.setScaleX(0.6f);
        logoFrame.setScaleY(0.6f);
        logoFrame.setAlpha(0f);
        tvAppName.setAlpha(0f);
        tvAppName.setTranslationY(24f);
        tvTagline.setAlpha(0f);
        tvTagline.setTranslationY(24f);

        logoFrame.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(700)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();

        tvAppName.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(220)
                .setDuration(500)
                .start();

        tvTagline.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(380)
                .setDuration(500)
                .start();
    }

    private void navigateToNextScreen() {
        if (navigated || isFinishing()) {
            return;
        }
        navigated = true;

        // If the user is already authenticated in Firebase, go straight to HomeActivity
        FirebaseUser currentUser = FirebaseHelper.getCurrentUser(this);
        Intent intent;
        if (currentUser != null) {
            intent = new Intent(SplashActivity.this, HomeActivity.class);
        } else {
            intent = new Intent(SplashActivity.this, LoginActivity.class);
        }

        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(navigateRunnable);
        super.onDestroy();
    }
}
