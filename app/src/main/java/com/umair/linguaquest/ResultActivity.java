package com.umair.linguaquest;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;

/**
 * Result Activity displaying quiz performance, breakdown stats, wrongly answered words,
 * and Gemini AI Study Coach feedback.
 *
 * Works in two modes:
 * 1. New Attempt Mode (after QuizActivity): saves the attempt to Firestore ONCE.
 * 2. History Detail Mode (from HistoryActivity): displays saved results and saved AI feedback
 *    WITHOUT calling Gemini AI again.
 */
public class ResultActivity extends AppCompatActivity {

    public static final String EXTRA_FROM_HISTORY = "extra_from_history";
    public static final String EXTRA_ATTEMPT = "extra_attempt";
    public static final String EXTRA_TOTAL_QUESTIONS = "extra_total_questions";
    public static final String EXTRA_CORRECT = "extra_correct";
    public static final String EXTRA_WRONG = "extra_wrong";
    public static final String EXTRA_SCORE = "extra_score";
    public static final String EXTRA_WRONG_WORDS = "extra_wrong_words";

    private static final String STATE_ATTEMPT_SAVED = "state_attempt_saved";
    private static final String STATE_ATTEMPT_ID = "state_attempt_id";
    private static final String STATE_AI_FEEDBACK = "state_ai_feedback";

    private TextView tvResultHeaderTitle, tvResultPercentage, tvResultScoreRatio;
    private TextView tvPerformanceMessage, tvTotalCount, tvCorrectCount, tvWrongCount;
    private TextView tvSaveStatus, tvAiBtnText, tvAiFeedback;
    private CircularProgressIndicator scoreCircleProgress;
    private View cardReviewWords, btnGetAiFeedback, aiLoadingLayout;
    private ChipGroup chipGroupWrongWords;

    private AIStudyCoach aiStudyCoach;
    private QuizAttempt currentAttempt;
    private boolean fromHistory = false;
    private boolean attemptSaved = false;
    private boolean isAiLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_result);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        aiStudyCoach = new AIStudyCoach();
        bindViews();
        initAttemptData(savedInstanceState);
        renderResult();
        setupListeners();

        // Save new attempts to Firestore exactly once
        if (!fromHistory && !attemptSaved) {
            saveAttemptToFirestore();
        }
    }

    private void bindViews() {
        tvResultHeaderTitle = findViewById(R.id.tvResultHeaderTitle);
        tvResultPercentage = findViewById(R.id.tvResultPercentage);
        tvResultScoreRatio = findViewById(R.id.tvResultScoreRatio);
        tvPerformanceMessage = findViewById(R.id.tvPerformanceMessage);
        tvTotalCount = findViewById(R.id.tvTotalCount);
        tvCorrectCount = findViewById(R.id.tvCorrectCount);
        tvWrongCount = findViewById(R.id.tvWrongCount);
        tvSaveStatus = findViewById(R.id.tvSaveStatus);
        tvAiBtnText = findViewById(R.id.tvAiBtnText);
        tvAiFeedback = findViewById(R.id.tvAiFeedback);
        scoreCircleProgress = findViewById(R.id.scoreCircleProgress);
        cardReviewWords = findViewById(R.id.cardReviewWords);
        btnGetAiFeedback = findViewById(R.id.btnGetAiFeedback);
        aiLoadingLayout = findViewById(R.id.aiLoadingLayout);
        chipGroupWrongWords = findViewById(R.id.chipGroupWrongWords);
    }

    private void initAttemptData(Bundle savedInstanceState) {
        Intent intent = getIntent();
        fromHistory = intent.getBooleanExtra(EXTRA_FROM_HISTORY, false);

        if (fromHistory) {
            currentAttempt = (QuizAttempt) intent.getSerializableExtra(EXTRA_ATTEMPT);
            attemptSaved = true;
            tvResultHeaderTitle.setText(R.string.result_history_title);
        } else {
            int total = intent.getIntExtra(EXTRA_TOTAL_QUESTIONS, 10);
            int correct = intent.getIntExtra(EXTRA_CORRECT, 0);
            int wrong = intent.getIntExtra(EXTRA_WRONG, 0);
            int score = intent.getIntExtra(EXTRA_SCORE, correct);
            ArrayList<String> wrongWords = intent.getStringArrayListExtra(EXTRA_WRONG_WORDS);
            int percentage = total > 0 ? Math.round((correct * 100f) / total) : 0;

            FirebaseUser user = FirebaseHelper.getCurrentUser(this);
            String userId = user != null ? user.getUid() : "";

            currentAttempt = new QuizAttempt(
                    "", userId, score, total, correct, wrong, percentage,
                    System.currentTimeMillis(), wrongWords, ""
            );
            tvResultHeaderTitle.setText(R.string.result_title);
        }

        if (currentAttempt == null) {
            currentAttempt = new QuizAttempt();
        }

        // Restore saved state across rotations to prevent duplicate Firestore writes
        if (savedInstanceState != null) {
            attemptSaved = savedInstanceState.getBoolean(STATE_ATTEMPT_SAVED, attemptSaved);
            String savedId = savedInstanceState.getString(STATE_ATTEMPT_ID, "");
            if (!TextUtils.isEmpty(savedId)) {
                currentAttempt.setAttemptId(savedId);
            }
            String savedFeedback = savedInstanceState.getString(STATE_AI_FEEDBACK, "");
            if (!TextUtils.isEmpty(savedFeedback)) {
                currentAttempt.setAiFeedback(savedFeedback);
            }
        }
    }

    private void renderResult() {
        int total = currentAttempt.getTotalQuestions();
        int correct = currentAttempt.getCorrectAnswers();
        int wrong = currentAttempt.getWrongAnswers();
        int score = currentAttempt.getScore();
        int pct = currentAttempt.getPercentage();

        tvTotalCount.setText(String.valueOf(total));
        tvCorrectCount.setText(String.valueOf(correct));
        tvWrongCount.setText(String.valueOf(wrong));
        tvResultScoreRatio.setText(score + " / " + total);

        // Dynamic indicator color based on score tier
        int ringColorRes;
        if (pct >= 80) {
            ringColorRes = R.color.success_green;
        } else if (pct >= 60) {
            ringColorRes = R.color.accent_cyan;
        } else if (pct >= 40) {
            ringColorRes = R.color.warning_amber;
        } else {
            ringColorRes = R.color.error_red;
        }
        scoreCircleProgress.setIndicatorColor(ContextCompat.getColor(this, ringColorRes));
        scoreCircleProgress.setProgressCompat(pct, true);

        // Smooth animated percentage count-up
        ValueAnimator animator = ValueAnimator.ofInt(0, pct);
        animator.setDuration(850);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            int animatedValue = (int) anim.getAnimatedValue();
            tvResultPercentage.setText(animatedValue + "%");
        });
        animator.start();

        tvPerformanceMessage.setText(getPerformanceMessage(pct));

        // Display wrongly answered words as rounded chips
        chipGroupWrongWords.removeAllViews();
        if (!currentAttempt.getWronglyAnsweredWords().isEmpty()) {
            cardReviewWords.setVisibility(View.VISIBLE);
            for (String word : currentAttempt.getWronglyAnsweredWords()) {
                Chip chip = new Chip(this);
                chip.setText(word);
                chip.setClickable(false);
                chip.setCheckable(false);
                chip.setChipBackgroundColor(ColorStateList.valueOf(
                        ContextCompat.getColor(this, R.color.error_soft)
                ));
                chip.setTextColor(ContextCompat.getColor(this, R.color.error_dark));
                chip.setChipStrokeWidth(0f);
                chipGroupWrongWords.addView(chip);
            }
        } else {
            cardReviewWords.setVisibility(View.GONE);
        }

        // Display saved AI feedback directly if available (never re-calls Gemini!)
        String savedFeedback = currentAttempt.getAiFeedback();
        if (!TextUtils.isEmpty(savedFeedback)) {
            showSavedFeedback(savedFeedback);
        } else if (currentAttempt.getWronglyAnsweredWords().isEmpty()) {
            // Perfect score! No wrong words to analyze
            btnGetAiFeedback.setVisibility(View.GONE);
            tvAiFeedback.setVisibility(View.VISIBLE);
            tvAiFeedback.setText("Perfect score! You answered every vocabulary word correctly. Keep up the fantastic streak!");
        }
    }

    private String getPerformanceMessage(int percentage) {
        if (percentage >= 90) return "Grade A+  •  Outstanding Vocabulary Master!";
        if (percentage >= 80) return "Grade A  •  Excellent Job! Keep Shining!";
        if (percentage >= 60) return "Grade B  •  Great Effort! Almost There!";
        if (percentage >= 40) return "Grade C  •  Good Try! Review & Retry!";
        return "Keep Practicing! Every Word Counts!";
    }

    private void setupListeners() {
        btnGetAiFeedback.setOnClickListener(v -> requestAiFeedback());

        findViewById(R.id.btnTryAgain).setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, QuizActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            finish();
        });

        findViewById(R.id.btnViewHistory).setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, HistoryActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        findViewById(R.id.btnBackHome).setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, HomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
            finish();
        });
    }

    private void saveAttemptToFirestore() {
        if (!FirebaseHelper.isFirebaseConfigured(this)
                || TextUtils.isEmpty(currentAttempt.getUserId())) {
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            tvSaveStatus.setVisibility(View.VISIBLE);
            tvSaveStatus.setText("Offline: attempt could not be synced to Firestore.");
            return;
        }

        attemptSaved = true; // Guard immediately against duplicate saves
        tvSaveStatus.setVisibility(View.VISIBLE);
        tvSaveStatus.setText("Saving quiz result…");

        FirebaseHelper.saveQuizAttempt(currentAttempt, new FirebaseHelper.SaveAttemptCallback() {
            @Override
            public void onSuccess(String attemptId) {
                currentAttempt.setAttemptId(attemptId);
                tvSaveStatus.setText("Saved to your quiz history.");
                tvSaveStatus.setTextColor(ContextCompat.getColor(ResultActivity.this, R.color.success_dark));
            }

            @Override
            public void onFailure(String errorMessage) {
                attemptSaved = false;
                tvSaveStatus.setText("Could not save result: " + errorMessage);
                tvSaveStatus.setTextColor(ContextCompat.getColor(ResultActivity.this, R.color.error_dark));
            }
        });
    }

    private void requestAiFeedback() {
        if (isAiLoading) {
            return;
        }

        // If feedback is already saved, show it without calling Gemini again
        if (!TextUtils.isEmpty(currentAttempt.getAiFeedback())) {
            showSavedFeedback(currentAttempt.getAiFeedback());
            return;
        }

        if (currentAttempt.getWronglyAnsweredWords().isEmpty()) {
            Toast.makeText(this, "Perfect score! No words need AI coaching.", Toast.LENGTH_SHORT).show();
            return;
        }

        setAiLoading(true);

        aiStudyCoach.generateStudyFeedback(
                this,
                currentAttempt.getWronglyAnsweredWords(),
                new AIStudyCoach.AICoachCallback() {
                    @Override
                    public void onSuccess(String feedbackText) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setAiLoading(false);
                        currentAttempt.setAiFeedback(feedbackText);
                        showSavedFeedback(feedbackText);
                        persistAiFeedback(feedbackText);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setAiLoading(false);
                        tvAiFeedback.setVisibility(View.VISIBLE);
                        tvAiFeedback.setText(errorMessage);
                        Toast.makeText(ResultActivity.this, "AI feedback unavailable.", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void persistAiFeedback(String feedbackText) {
        String attemptId = currentAttempt.getAttemptId();
        if (TextUtils.isEmpty(attemptId) || !FirebaseHelper.isFirebaseConfigured(this)) {
            return;
        }

        FirebaseHelper.updateAttemptAiFeedback(attemptId, feedbackText, new FirebaseHelper.SimpleCallback() {
            @Override
            public void onSuccess() {
                tvSaveStatus.setVisibility(View.VISIBLE);
                tvSaveStatus.setText("Result & AI feedback saved to Firestore.");
                tvSaveStatus.setTextColor(ContextCompat.getColor(ResultActivity.this, R.color.success_dark));
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(ResultActivity.this,
                        "Feedback generated, but could not save to history: " + errorMessage,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSavedFeedback(String feedbackText) {
        tvAiFeedback.setVisibility(View.VISIBLE);
        tvAiFeedback.setText(feedbackText);
        btnGetAiFeedback.setVisibility(View.GONE);
    }

    private void setAiLoading(boolean loading) {
        isAiLoading = loading;
        btnGetAiFeedback.setEnabled(!loading);
        aiLoadingLayout.setVisibility(loading ? View.VISIBLE : View.GONE);
        tvAiBtnText.setText(loading ? "Generating…" : getString(R.string.btn_ai_feedback));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_ATTEMPT_SAVED, attemptSaved);
        if (currentAttempt != null) {
            outState.putString(STATE_ATTEMPT_ID, currentAttempt.getAttemptId());
            outState.putString(STATE_AI_FEEDBACK, currentAttempt.getAiFeedback());
        }
    }

    @Override
    protected void onDestroy() {
        if (aiStudyCoach != null) {
            aiStudyCoach.cancelPendingRequest();
        }
        super.onDestroy();
    }
}
