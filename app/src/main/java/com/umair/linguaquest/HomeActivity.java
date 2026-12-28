package com.umair.linguaquest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Calendar;
import java.util.List;

/**
 * Main Dashboard / Home screen displaying user greeting, quiz stats,
 * Start Quiz hero card, recent quiz history, and Logout option.
 */
public class HomeActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "linguaquest_prefs";
    private static final String KEY_CACHED_NAME = "cached_user_name";

    private TextView tvGreetingLabel, tvUserName, tvTotalQuizzes, tvBestScore, tvAvgScore;
    private TextView tvDailyWord, tvDailyMeaning, tvDailyCategory, tvDailyDifficulty;
    private ProgressBar homeProgress;
    private RecyclerView rvRecentAttempts;
    private View cardEmptyRecent, heroQuizCard, cardDailyWord;
    private HistoryAdapter recentAdapter;

    private FirebaseUser currentUser;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        currentUser = FirebaseHelper.getCurrentUser(this);
        if (currentUser == null) {
            redirectToLogin();
            return;
        }

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        bindViews();
        setupGreetingAndDailyWord();
        setupRecyclerView();
        setupListeners();
        playDashboardEntrance();

        // Show cached or Firebase display name instantly before Firestore fetch completes
        String initialName = prefs.getString(KEY_CACHED_NAME, null);
        if (initialName == null || initialName.trim().isEmpty()) {
            initialName = currentUser.getDisplayName();
        }
        if (initialName == null || initialName.trim().isEmpty()) {
            initialName = "Learner";
        }
        tvUserName.setText(initialName);
    }

    @Override
    protected void onResume() {
        super.onResume();
        currentUser = FirebaseHelper.getCurrentUser(this);
        if (currentUser == null) {
            redirectToLogin();
            return;
        }
        loadDashboardData();
    }

    private void bindViews() {
        tvGreetingLabel = findViewById(R.id.tvGreetingLabel);
        tvUserName = findViewById(R.id.tvUserName);
        tvTotalQuizzes = findViewById(R.id.tvTotalQuizzes);
        tvBestScore = findViewById(R.id.tvBestScore);
        tvAvgScore = findViewById(R.id.tvAvgScore);
        tvDailyWord = findViewById(R.id.tvDailyWord);
        tvDailyMeaning = findViewById(R.id.tvDailyMeaning);
        tvDailyCategory = findViewById(R.id.tvDailyCategory);
        tvDailyDifficulty = findViewById(R.id.tvDailyDifficulty);
        homeProgress = findViewById(R.id.homeProgress);
        rvRecentAttempts = findViewById(R.id.rvRecentAttempts);
        cardEmptyRecent = findViewById(R.id.cardEmptyRecent);
        heroQuizCard = findViewById(R.id.heroQuizCard);
        cardDailyWord = findViewById(R.id.cardDailyWord);
    }

    private void setupGreetingAndDailyWord() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) {
            tvGreetingLabel.setText("Good morning,");
        } else if (hour < 17) {
            tvGreetingLabel.setText("Good afternoon,");
        } else {
            tvGreetingLabel.setText("Good evening,");
        }

        Question daily = QuestionBank.getDailyWord();
        tvDailyWord.setText(daily.getWord());
        tvDailyMeaning.setText(daily.getMeaning());
        tvDailyCategory.setText(daily.getCategory());
        tvDailyDifficulty.setText(daily.getDifficulty());
    }

    private void playDashboardEntrance() {
        View[] views = {heroQuizCard, cardDailyWord};
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v != null) {
                v.setAlpha(0f);
                v.setTranslationY(24f);
                v.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(80L * i)
                        .setDuration(380)
                        .start();
            }
        }
    }

    private void setupRecyclerView() {
        recentAdapter = new HistoryAdapter(attempt -> {
            Intent intent = new Intent(HomeActivity.this, ResultActivity.class);
            intent.putExtra(ResultActivity.EXTRA_ATTEMPT, attempt);
            intent.putExtra(ResultActivity.EXTRA_FROM_HISTORY, true);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
        rvRecentAttempts.setLayoutManager(new LinearLayoutManager(this));
        rvRecentAttempts.setAdapter(recentAdapter);
    }

    private void setupListeners() {
        findViewById(R.id.btnStartQuiz).setOnClickListener(v -> {
            Intent intent = new Intent(HomeActivity.this, QuizActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        View.OnClickListener openHistory = v -> {
            Intent intent = new Intent(HomeActivity.this, HistoryActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        };
        findViewById(R.id.cardHistory).setOnClickListener(openHistory);
        findViewById(R.id.tvSeeAllHistory).setOnClickListener(openHistory);

        findViewById(R.id.btnLogout).setOnClickListener(v -> confirmLogout());
    }

    private void loadDashboardData() {
        if (!FirebaseHelper.isNetworkAvailable(this)) {
            Toast.makeText(this, "Offline mode: showing cached info.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Fetch latest user name from Firestore
        FirebaseHelper.fetchUserName(currentUser, new FirebaseHelper.UserNameCallback() {
            @Override
            public void onSuccess(String name) {
                tvUserName.setText(name);
                prefs.edit().putString(KEY_CACHED_NAME, name).apply();
            }

            @Override
            public void onFailure(String errorMessage) {
                // Keep existing displayed name silently
            }
        });

        // Fetch quiz attempts and compute dashboard statistics
        homeProgress.setVisibility(View.VISIBLE);
        FirebaseHelper.fetchUserAttempts(currentUser.getUid(), new FirebaseHelper.AttemptsCallback() {
            @Override
            public void onSuccess(List<QuizAttempt> attempts) {
                homeProgress.setVisibility(View.GONE);
                updateStatsAndRecentList(attempts);
            }

            @Override
            public void onFailure(String errorMessage) {
                homeProgress.setVisibility(View.GONE);
                cardEmptyRecent.setVisibility(View.VISIBLE);
                rvRecentAttempts.setVisibility(View.GONE);
            }
        });
    }

    private void updateStatsAndRecentList(List<QuizAttempt> attempts) {
        int total = attempts.size();
        tvTotalQuizzes.setText(String.valueOf(total));

        if (total == 0) {
            tvBestScore.setText("0%");
            tvAvgScore.setText("0%");
            rvRecentAttempts.setVisibility(View.GONE);
            cardEmptyRecent.setVisibility(View.VISIBLE);
            return;
        }

        int best = 0;
        int sum = 0;
        for (QuizAttempt attempt : attempts) {
            int pct = attempt.getPercentage();
            if (pct > best) {
                best = pct;
            }
            sum += pct;
        }
        int avg = Math.round((float) sum / total);

        tvBestScore.setText(best + "%");
        tvAvgScore.setText(avg + "%");

        // Show up to 3 most recent attempts on the dashboard
        List<QuizAttempt> previewList = attempts.size() > 3 ? attempts.subList(0, 3) : attempts;
        recentAdapter.setAttempts(previewList);
        rvRecentAttempts.setVisibility(View.VISIBLE);
        cardEmptyRecent.setVisibility(View.GONE);
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to log out of LinguaQuest?")
                .setPositiveButton("Logout", (dialog, which) -> performLogout())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performLogout() {
        prefs.edit().remove(KEY_CACHED_NAME).apply();

        if (FirebaseHelper.isFirebaseConfigured(this)) {
            FirebaseAuth.getInstance().signOut();
        }

        // Also clear Credential Manager state so Google account picker works cleanly next time
        try {
            CredentialManager credentialManager = CredentialManager.create(this);
            credentialManager.clearCredentialStateAsync(
                    new ClearCredentialStateRequest(),
                    null,
                    ContextCompat.getMainExecutor(this),
                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override
                        public void onResult(Void result) {
                            redirectToLogin();
                        }

                        @Override
                        public void onError(@NonNull ClearCredentialException e) {
                            redirectToLogin();
                        }
                    }
            );
        } catch (Exception e) {
            redirectToLogin();
        }
    }

    private void redirectToLogin() {
        Intent intent = new Intent(HomeActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        finish();
    }
}
