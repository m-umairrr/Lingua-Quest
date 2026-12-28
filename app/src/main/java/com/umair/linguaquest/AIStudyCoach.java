package com.umair.linguaquest;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AI Study Coach powered by Firebase AI Logic with the pretrained Gemini model.
 * Performs asynchronous requests with timeout handling, network checks, and main-thread callbacks.
 * No API keys are hardcoded in source code; Firebase AI Logic handles authentication securely.
 */
public class AIStudyCoach {

    private static final String MODEL_NAME = "gemini-2.5-flash";
    private static final long TIMEOUT_MS = 30_000L; // 30 seconds timeout

    public interface AICoachCallback {
        void onSuccess(String feedbackText);
        void onFailure(String errorMessage);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ListenableFuture<GenerateContentResponse> activeFuture;
    private Runnable timeoutRunnable;

    /**
     * Sends the list of wrongly answered vocabulary words to Gemini via Firebase AI Logic.
     */
    public void generateStudyFeedback(Context context, List<String> wrongWords, AICoachCallback callback) {
        if (!FirebaseHelper.isFirebaseConfigured(context)) {
            callback.onFailure(context.getString(R.string.firebase_not_configured));
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(context)) {
            callback.onFailure(context.getString(R.string.no_internet_error));
            return;
        }

        if (wrongWords == null || wrongWords.isEmpty()) {
            callback.onFailure("No wrongly answered words were provided for review.");
            return;
        }

        cancelPendingRequest();

        try {
            // Initialize pretrained Gemini model via Firebase AI Logic (Gemini Developer API backend)
            GenerativeModel generativeModel = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                    .generativeModel(MODEL_NAME);

            // Java compatibility wrapper returning Guava ListenableFuture
            GenerativeModelFutures model = GenerativeModelFutures.from(generativeModel);

            String promptText = buildPrompt(wrongWords);
            Content prompt = new Content.Builder()
                    .addText(promptText)
                    .build();

            AtomicBoolean completed = new AtomicBoolean(false);
            activeFuture = model.generateContent(prompt);

            // Timeout guard so the UI never spins indefinitely on slow/stalled connections
            timeoutRunnable = () -> {
                if (completed.compareAndSet(false, true)) {
                    if (activeFuture != null) {
                        activeFuture.cancel(true);
                    }
                    callback.onFailure(
                            "The AI Study Coach timed out. Please check your internet connection and try again."
                    );
                }
            };
            mainHandler.postDelayed(timeoutRunnable, TIMEOUT_MS);

            Futures.addCallback(activeFuture, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse result) {
                    if (completed.compareAndSet(false, true)) {
                        clearTimeout();
                        String responseText = result != null ? result.getText() : null;
                        if (responseText != null && !responseText.trim().isEmpty()) {
                            callback.onSuccess(responseText.trim());
                        } else {
                            callback.onFailure("Gemini returned an empty response. Please try again.");
                        }
                    }
                }

                @Override
                public void onFailure(@NonNull Throwable t) {
                    if (completed.compareAndSet(false, true)) {
                        clearTimeout();
                        callback.onFailure(mapAiError(t));
                    }
                }
            }, ContextCompat.getMainExecutor(context));

        } catch (Exception e) {
            clearTimeout();
            callback.onFailure(mapAiError(e));
        }
    }

    /**
     * Builds a clear, structured prompt asking Gemini for meanings, explanations,
     * example sentences, Urdu meanings, study tips, and memory tricks.
     */
    private String buildPrompt(List<String> wrongWords) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are LinguaQuest AI Study Coach, a friendly English vocabulary tutor for students.\n");
        sb.append("A student answered the following English vocabulary words incorrectly in a quiz:\n\n");
        for (String word : wrongWords) {
            sb.append("- ").append(word).append("\n");
        }
        sb.append("\nFor EACH word above, provide cleanly formatted plain text (no markdown # symbols or ** asterisks):\n");
        sb.append("1. Correct Meaning (concise)\n");
        sb.append("2. Simple English Explanation\n");
        sb.append("3. Example Sentence\n");
        sb.append("4. Short Urdu Meaning\n");
        sb.append("5. Memory Trick / Study Tip\n\n");
        sb.append("At the end, add a short encouraging section titled 'Personalized Study Tips:' ");
        sb.append("with 2-3 practical tips for remembering difficult vocabulary words.");
        return sb.toString();
    }

    private String mapAiError(Throwable t) {
        String msg = t != null && t.getMessage() != null ? t.getMessage() : "";
        String lower = msg.toLowerCase();
        if (lower.contains("network") || lower.contains("timeout") || lower.contains("unable to resolve")) {
            return "Unable to reach AI Study Coach. Please check your internet connection and try again.";
        }
        if (lower.contains("api") && (lower.contains("disabled") || lower.contains("not enabled"))) {
            return "Firebase AI Logic is not enabled yet. Enable Gemini Developer API under Build > AI Logic in Firebase Console.";
        }
        if (lower.contains("quota") || lower.contains("rate limit") || lower.contains("429")) {
            return "AI request limit reached right now. Please wait a moment and try again.";
        }
        return "AI Study Coach could not generate feedback right now. Please try again later.\n(" +
                (msg.isEmpty() ? "Unexpected error" : msg) + ")";
    }

    private void clearTimeout() {
        if (timeoutRunnable != null) {
            mainHandler.removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
        }
    }

    /**
     * Cancels any in-flight AI request to prevent memory leaks when leaving the screen.
     */
    public void cancelPendingRequest() {
        clearTimeout();
        if (activeFuture != null && !activeFuture.isDone()) {
            activeFuture.cancel(true);
            activeFuture = null;
        }
    }
}
