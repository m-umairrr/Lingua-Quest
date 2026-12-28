package com.umair.linguaquest;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Main Vocabulary Quiz Activity.
 * - Fetches questions from Firestore ONCE per quiz session
 * - Randomly selects up to 10 questions
 * - Supports on-demand English -> Urdu translation using Google ML Kit
 * - Tracks score, correct/wrong counts, and wrongly answered words in an ArrayList
 * - Preserves quiz state across screen rotations using onSaveInstanceState
 */
public class QuizActivity extends AppCompatActivity {

    private static final int QUIZ_LENGTH = 10;

    // Keys for preserving quiz state on configuration change (e.g., rotation)
    private static final String STATE_QUESTIONS = "state_questions";
    private static final String STATE_INDEX = "state_index";
    private static final String STATE_CORRECT = "state_correct";
    private static final String STATE_WRONG = "state_wrong";
    private static final String STATE_SCORE = "state_score";
    private static final String STATE_SELECTED = "state_selected";
    private static final String STATE_WRONG_WORDS = "state_wrong_words";

    // Views
    private TextView tvQuestionProgress, tvLiveScore, tvCategoryBadge, tvDifficultyBadge;
    private TextView tvWord, tvTranslateBtnText, tvUrduTranslation, tvNextBtnText;
    private TextView tvQuizErrorTitle, tvQuizErrorMessage;
    private LinearProgressIndicator quizProgressBar;
    private View quizContentScroll, quizBottomBar, quizLoadingLayout, quizErrorLayout;
    private View urduTranslationBox, btnTranslateUrdu, btnNextQuestion;
    private ProgressBar translateProgress;

    private LinearLayout[] optionCards;
    private TextView[] optionBadges;
    private TextView[] optionTexts;

    // Quiz State
    private ArrayList<Question> quizQuestions = new ArrayList<>();
    private ArrayList<String> wronglyAnsweredWords = new ArrayList<>();
    private int currentIndex = 0;
    private int correctAnswers = 0;
    private int wrongAnswers = 0;
    private int score = 0;
    private int selectedOptionIndex = -1; // -1 means no option selected yet
    private boolean isTranslating = false;
    private boolean isFinishingQuiz = false;

    // ML Kit English -> Urdu translator helper (reused across all questions)
    private TranslationHelper translationHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_quiz);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        translationHelper = new TranslationHelper();
        bindViews();
        setupListeners();
        handleBackPress();

        if (savedInstanceState != null) {
            restoreQuizState(savedInstanceState);
        } else {
            loadQuestionsFromFirestore();
        }
    }

    private void bindViews() {
        tvQuestionProgress = findViewById(R.id.tvQuestionProgress);
        tvLiveScore = findViewById(R.id.tvLiveScore);
        tvCategoryBadge = findViewById(R.id.tvCategoryBadge);
        tvDifficultyBadge = findViewById(R.id.tvDifficultyBadge);
        tvWord = findViewById(R.id.tvWord);
        tvTranslateBtnText = findViewById(R.id.tvTranslateBtnText);
        tvUrduTranslation = findViewById(R.id.tvUrduTranslation);
        tvNextBtnText = findViewById(R.id.tvNextBtnText);
        tvQuizErrorTitle = findViewById(R.id.tvQuizErrorTitle);
        tvQuizErrorMessage = findViewById(R.id.tvQuizErrorMessage);

        quizProgressBar = findViewById(R.id.quizProgressBar);
        quizContentScroll = findViewById(R.id.quizContentScroll);
        quizBottomBar = findViewById(R.id.quizBottomBar);
        quizLoadingLayout = findViewById(R.id.quizLoadingLayout);
        quizErrorLayout = findViewById(R.id.quizErrorLayout);
        urduTranslationBox = findViewById(R.id.urduTranslationBox);
        btnTranslateUrdu = findViewById(R.id.btnTranslateUrdu);
        btnNextQuestion = findViewById(R.id.btnNextQuestion);
        translateProgress = findViewById(R.id.translateProgress);

        optionCards = new LinearLayout[]{
                findViewById(R.id.optionCardA),
                findViewById(R.id.optionCardB),
                findViewById(R.id.optionCardC),
                findViewById(R.id.optionCardD)
        };
        optionBadges = new TextView[]{
                findViewById(R.id.tvBadgeA),
                findViewById(R.id.tvBadgeB),
                findViewById(R.id.tvBadgeC),
                findViewById(R.id.tvBadgeD)
        };
        optionTexts = new TextView[]{
                findViewById(R.id.tvOptionA),
                findViewById(R.id.tvOptionB),
                findViewById(R.id.tvOptionC),
                findViewById(R.id.tvOptionD)
        };
    }

    private void setupListeners() {
        findViewById(R.id.btnQuizBack).setOnClickListener(v -> showExitConfirmation());
        findViewById(R.id.btnRetryQuiz).setOnClickListener(v -> loadQuestionsFromFirestore());

        // Quiz option selection listeners
        for (int i = 0; i < optionCards.length; i++) {
            final int optionIdx = i;
            optionCards[i].setOnClickListener(v -> selectOption(optionIdx));
        }

        // Translate to Urdu button OnClickListener
        btnTranslateUrdu.setOnClickListener(v -> translateCurrentWordToUrdu());

        // Next / Finish button OnClickListener
        btnNextQuestion.setOnClickListener(v -> handleNextQuestion());
    }

    private void handleBackPress() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!quizQuestions.isEmpty() && quizContentScroll.getVisibility() == View.VISIBLE) {
                    showExitConfirmation();
                } else {
                    finish();
                    overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
                }
            }
        });
    }

    private void loadQuestionsFromFirestore() {
        showLoadingState();

        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            showErrorState("Firebase Not Configured", getString(R.string.firebase_not_configured));
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            showErrorState("No Internet Connection", getString(R.string.no_internet_error));
            return;
        }

        FirebaseHelper.fetchQuestions(new FirebaseHelper.QuestionsCallback() {
            @Override
            public void onSuccess(List<Question> fetchedQuestions) {
                if (fetchedQuestions == null || fetchedQuestions.isEmpty()) {
                    showErrorState(
                            "No Questions Found",
                            "Your Firestore 'questions' collection is currently empty. " +
                                    "Import the sample vocabulary questions from firestore/sample_questions.json into Firebase Console."
                    );
                    return;
                }

                // Shuffle and select 10 random questions (or all available if fewer than 10)
                Collections.shuffle(fetchedQuestions);
                int count = Math.min(QUIZ_LENGTH, fetchedQuestions.size());
                quizQuestions = new ArrayList<>(fetchedQuestions.subList(0, count));

                currentIndex = 0;
                correctAnswers = 0;
                wrongAnswers = 0;
                score = 0;
                selectedOptionIndex = -1;
                wronglyAnsweredWords.clear();
                isFinishingQuiz = false;

                showQuizState();
                displayCurrentQuestion();
            }

            @Override
            public void onFailure(String errorMessage) {
                showErrorState("Could Not Load Questions", errorMessage);
            }
        });
    }

    private void displayCurrentQuestion() {
        if (currentIndex < 0 || currentIndex >= quizQuestions.size()) {
            return;
        }

        Question q = quizQuestions.get(currentIndex);
        int total = quizQuestions.size();

        tvQuestionProgress.setText(getString(R.string.question_progress_format, currentIndex + 1, total));
        quizProgressBar.setMax(total);
        quizProgressBar.setProgressCompat(currentIndex + 1, true);
        tvLiveScore.setText(score + " pts");

        tvWord.setText(q.getWord());

        String category = !TextUtils.isEmpty(q.getCategory()) ? q.getCategory() : "General";
        tvCategoryBadge.setText(category);

        String difficulty = !TextUtils.isEmpty(q.getDifficulty()) ? q.getDifficulty() : "Medium";
        applyDifficultyBadge(difficulty);

        List<String> options = q.getOptions();
        for (int i = 0; i < 4; i++) {
            optionTexts[i].setText(options.get(i));
        }

        // Hide Urdu translation box for the new question until user requests it
        urduTranslationBox.setVisibility(View.GONE);
        tvUrduTranslation.setText("");
        setTranslatingUi(false);

        // Update Next / Finish label on last question
        if (currentIndex == total - 1) {
            tvNextBtnText.setText(R.string.btn_finish_quiz);
        } else {
            tvNextBtnText.setText(R.string.btn_next);
        }

        updateOptionSelectionVisuals();
    }

    private void applyDifficultyBadge(String difficulty) {
        tvDifficultyBadge.setText(difficulty);
        String lower = difficulty.toLowerCase();
        if (lower.contains("easy")) {
            tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_green);
            tvDifficultyBadge.setTextColor(ContextCompat.getColor(this, R.color.success_dark));
        } else if (lower.contains("hard")) {
            tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_red);
            tvDifficultyBadge.setTextColor(ContextCompat.getColor(this, R.color.error_dark));
        } else {
            tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_amber);
            tvDifficultyBadge.setTextColor(ContextCompat.getColor(this, R.color.warning_dark));
        }
    }

    private void selectOption(int index) {
        selectedOptionIndex = index;
        updateOptionSelectionVisuals();
    }

    private void updateOptionSelectionVisuals() {
        for (int i = 0; i < 4; i++) {
            boolean isSelected = (i == selectedOptionIndex);
            optionCards[i].setBackgroundResource(
                    isSelected ? R.drawable.bg_option_selected : R.drawable.bg_option_default
            );
            optionBadges[i].setBackgroundResource(
                    isSelected ? R.drawable.bg_circle_selected : R.drawable.bg_circle_soft
            );
            optionBadges[i].setTextColor(ContextCompat.getColor(
                    this, isSelected ? R.color.white : R.color.primary_indigo
            ));
            optionTexts[i].setTextColor(ContextCompat.getColor(
                    this, isSelected ? R.color.text_indigo_dark : R.color.text_navy
            ));
        }
    }

    private void handleNextQuestion() {
        if (isFinishingQuiz || quizQuestions.isEmpty()) {
            return;
        }

        // Prevent proceeding without selecting an answer
        if (selectedOptionIndex == -1) {
            Toast.makeText(this, "Please select an answer before continuing.", Toast.LENGTH_SHORT).show();
            return;
        }

        Question currentQuestion = quizQuestions.get(currentIndex);
        String selectedText = currentQuestion.getOptions().get(selectedOptionIndex).trim();
        String correctText = currentQuestion.getCorrectAnswer() != null
                ? currentQuestion.getCorrectAnswer().trim()
                : "";

        if (isAnswerCorrect(selectedOptionIndex, selectedText, correctText)) {
            correctAnswers++;
            score++;
        } else {
            wrongAnswers++;
            if (!TextUtils.isEmpty(currentQuestion.getWord())) {
                wronglyAnsweredWords.add(currentQuestion.getWord());
            }
        }

        selectedOptionIndex = -1;

        if (currentIndex < quizQuestions.size() - 1) {
            currentIndex++;
            displayCurrentQuestion();
        } else {
            isFinishingQuiz = true;
            openResultActivity();
        }
    }

    /**
     * Checks answer robustly whether Firestore stored the option text (e.g. "Plentiful")
     * or an option letter ("A", "B", "C", "D").
     */
    private boolean isAnswerCorrect(int index, String selectedText, String correctText) {
        if (selectedText.equalsIgnoreCase(correctText)) {
            return true;
        }
        String[] letters = {"A", "B", "C", "D"};
        return correctText.equalsIgnoreCase(letters[index]);
    }

    private void translateCurrentWordToUrdu() {
        if (isTranslating || quizQuestions.isEmpty()) {
            return;
        }

        Question q = quizQuestions.get(currentIndex);
        String wordToTranslate = q.getWord();

        setTranslatingUi(true);

        translationHelper.translateToUrdu(this, wordToTranslate, new TranslationHelper.TranslationCallback() {
            @Override
            public void onSuccess(String translatedText) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setTranslatingUi(false);
                tvUrduTranslation.setText(translatedText);
                urduTranslationBox.setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(String errorMessage) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setTranslatingUi(false);
                Toast.makeText(QuizActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setTranslatingUi(boolean loading) {
        isTranslating = loading;
        btnTranslateUrdu.setEnabled(!loading);
        translateProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        tvTranslateBtnText.setText(loading ? R.string.translating_status : R.string.btn_translate_urdu);
    }

    private void openResultActivity() {
        Intent intent = new Intent(QuizActivity.this, ResultActivity.class);
        intent.putExtra(ResultActivity.EXTRA_FROM_HISTORY, false);
        intent.putExtra(ResultActivity.EXTRA_TOTAL_QUESTIONS, quizQuestions.size());
        intent.putExtra(ResultActivity.EXTRA_CORRECT, correctAnswers);
        intent.putExtra(ResultActivity.EXTRA_WRONG, wrongAnswers);
        intent.putExtra(ResultActivity.EXTRA_SCORE, score);
        intent.putStringArrayListExtra(ResultActivity.EXTRA_WRONG_WORDS, wronglyAnsweredWords);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }

    private void showExitConfirmation() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Leave Quiz?")
                .setMessage("Your current quiz progress will be lost if you exit now.")
                .setPositiveButton("Exit", (dialog, which) -> {
                    finish();
                    overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
                })
                .setNegativeButton("Keep Playing", null)
                .show();
    }

    private void showLoadingState() {
        quizLoadingLayout.setVisibility(View.VISIBLE);
        quizContentScroll.setVisibility(View.GONE);
        quizBottomBar.setVisibility(View.GONE);
        quizErrorLayout.setVisibility(View.GONE);
    }

    private void showQuizState() {
        quizLoadingLayout.setVisibility(View.GONE);
        quizContentScroll.setVisibility(View.VISIBLE);
        quizBottomBar.setVisibility(View.VISIBLE);
        quizErrorLayout.setVisibility(View.GONE);
    }

    private void showErrorState(String title, String message) {
        quizLoadingLayout.setVisibility(View.GONE);
        quizContentScroll.setVisibility(View.GONE);
        quizBottomBar.setVisibility(View.GONE);
        quizErrorLayout.setVisibility(View.VISIBLE);
        tvQuizErrorTitle.setText(title);
        tvQuizErrorMessage.setText(message);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(STATE_QUESTIONS, quizQuestions);
        outState.putInt(STATE_INDEX, currentIndex);
        outState.putInt(STATE_CORRECT, correctAnswers);
        outState.putInt(STATE_WRONG, wrongAnswers);
        outState.putInt(STATE_SCORE, score);
        outState.putInt(STATE_SELECTED, selectedOptionIndex);
        outState.putStringArrayList(STATE_WRONG_WORDS, wronglyAnsweredWords);
    }

    @SuppressWarnings("unchecked")
    private void restoreQuizState(Bundle savedInstanceState) {
        ArrayList<Question> savedQuestions =
                (ArrayList<Question>) savedInstanceState.getSerializable(STATE_QUESTIONS);
        if (savedQuestions == null || savedQuestions.isEmpty()) {
            loadQuestionsFromFirestore();
            return;
        }
        quizQuestions = savedQuestions;
        currentIndex = savedInstanceState.getInt(STATE_INDEX, 0);
        correctAnswers = savedInstanceState.getInt(STATE_CORRECT, 0);
        wrongAnswers = savedInstanceState.getInt(STATE_WRONG, 0);
        score = savedInstanceState.getInt(STATE_SCORE, 0);
        selectedOptionIndex = savedInstanceState.getInt(STATE_SELECTED, -1);
        ArrayList<String> savedWrongWords = savedInstanceState.getStringArrayList(STATE_WRONG_WORDS);
        wronglyAnsweredWords = savedWrongWords != null ? savedWrongWords : new ArrayList<>();

        showQuizState();
        displayCurrentQuestion();
    }

    @Override
    protected void onDestroy() {
        if (translationHelper != null) {
            translationHelper.close();
        }
        super.onDestroy();
    }
}
