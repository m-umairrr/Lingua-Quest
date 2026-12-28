package com.umair.linguaquest;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.text.TextUtils;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Centralized helper class for Firebase Authentication and Cloud Firestore operations.
 * Keeps Activities clean, readable, and easy to explain during a university viva.
 */
public class FirebaseHelper {

    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_QUESTIONS = "questions";
    public static final String COLLECTION_ATTEMPTS = "attempts";

    // Callback interfaces for asynchronous Firestore calls
    public interface SimpleCallback {
        void onSuccess();
        void onFailure(String errorMessage);
    }

    public interface UserNameCallback {
        void onSuccess(String name);
        void onFailure(String errorMessage);
    }

    public interface QuestionsCallback {
        void onSuccess(List<Question> questions);
        void onFailure(String errorMessage);
    }

    public interface AttemptsCallback {
        void onSuccess(List<QuizAttempt> attempts);
        void onFailure(String errorMessage);
    }

    public interface SaveAttemptCallback {
        void onSuccess(String attemptId);
        void onFailure(String errorMessage);
    }

    /**
     * Checks whether Firebase was initialized (true once google-services.json is configured).
     */
    public static boolean isFirebaseConfigured(Context context) {
        try {
            return !FirebaseApp.getApps(context.getApplicationContext()).isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Returns the current authenticated FirebaseUser, or null if not logged in / unconfigured.
     */
    public static FirebaseUser getCurrentUser(Context context) {
        if (!isFirebaseConfigured(context)) {
            return null;
        }
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    /**
     * Checks if the device currently has an active internet connection.
     */
    public static boolean isNetworkAvailable(Context context) {
        ConnectivityManager cm =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network network = cm.getActiveNetwork();
            if (network == null) {
                return false;
            }
            NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
            return capabilities != null && (
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            );
        } else {
            android.net.NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        }
    }

    /**
     * Creates or updates the user's profile document inside Firestore's "users" collection.
     */
    public static void saveUserProfile(String uid, String name, String email, SimpleCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("uid", uid);
        userMap.put("name", name != null && !name.trim().isEmpty() ? name.trim() : "Learner");
        userMap.put("email", email != null ? email.trim() : "");
        userMap.put("createdAt", System.currentTimeMillis());

        db.collection(COLLECTION_USERS)
                .document(uid)
                .set(userMap)
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onSuccess();
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onFailure(getReadableErrorMessage(e));
                    }
                });
    }

    /**
     * Ensures a user profile exists after Google Sign-In without overwriting existing createdAt.
     */
    public static void ensureUserProfileExists(FirebaseUser user, SimpleCallback callback) {
        if (user == null) {
            if (callback != null) callback.onFailure("No authenticated user found.");
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(COLLECTION_USERS)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        if (callback != null) callback.onSuccess();
                    } else {
                        String displayName = user.getDisplayName();
                        if (TextUtils.isEmpty(displayName)) {
                            displayName = "Learner";
                        }
                        saveUserProfile(user.getUid(), displayName, user.getEmail(), callback);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(getReadableErrorMessage(e));
                });
    }

    /**
     * Fetches the signed-in user's name from Firestore, falling back to FirebaseAuth displayName.
     */
    public static void fetchUserName(FirebaseUser user, UserNameCallback callback) {
        if (user == null) {
            callback.onFailure("User not signed in.");
            return;
        }
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    String name = snapshot.getString("name");
                    if (TextUtils.isEmpty(name)) {
                        name = user.getDisplayName();
                    }
                    if (TextUtils.isEmpty(name)) {
                        name = "Learner";
                    }
                    callback.onSuccess(name);
                })
                .addOnFailureListener(e -> {
                    String fallback = user.getDisplayName();
                    if (!TextUtils.isEmpty(fallback)) {
                        callback.onSuccess(fallback);
                    } else {
                        callback.onFailure(getReadableErrorMessage(e));
                    }
                });
    }

    /**
     * Retrieves all vocabulary questions from Firestore's "questions" collection once.
     */
    public static void fetchQuestions(QuestionsCallback callback) {
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_QUESTIONS)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Question> questions = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Question question = doc.toObject(Question.class);
                        if (question != null && !TextUtils.isEmpty(question.getWord())) {
                            if (TextUtils.isEmpty(question.getQuestionId())) {
                                question.setQuestionId(doc.getId());
                            }
                            questions.add(question);
                        }
                    }
                    callback.onSuccess(questions);
                })
                .addOnFailureListener(e -> callback.onFailure(getReadableErrorMessage(e)));
    }

    /**
     * Saves a completed quiz attempt to Firestore's "attempts" collection.
     */
    public static void saveQuizAttempt(QuizAttempt attempt, SaveAttemptCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String attemptId = !TextUtils.isEmpty(attempt.getAttemptId())
                ? attempt.getAttemptId()
                : db.collection(COLLECTION_ATTEMPTS).document().getId();

        attempt.setAttemptId(attemptId);

        db.collection(COLLECTION_ATTEMPTS)
                .document(attemptId)
                .set(attempt)
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onSuccess(attemptId);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onFailure(getReadableErrorMessage(e));
                    }
                });
    }

    /**
     * Saves generated Gemini AI Study Coach feedback into an existing attempt document.
     */
    public static void updateAttemptAiFeedback(String attemptId, String feedback, SimpleCallback callback) {
        if (TextUtils.isEmpty(attemptId)) {
            if (callback != null) callback.onFailure("Attempt ID is missing.");
            return;
        }
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_ATTEMPTS)
                .document(attemptId)
                .update("aiFeedback", feedback)
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(getReadableErrorMessage(e));
                });
    }

    /**
     * Fetches all quiz attempts belonging ONLY to the authenticated user.
     * Sorts newest-first locally to avoid requiring a composite Firestore index on setup.
     */
    public static void fetchUserAttempts(String userId, AttemptsCallback callback) {
        if (TextUtils.isEmpty(userId)) {
            callback.onFailure("User ID is missing.");
            return;
        }
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_ATTEMPTS)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<QuizAttempt> attempts = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        QuizAttempt attempt = doc.toObject(QuizAttempt.class);
                        if (attempt != null) {
                            if (TextUtils.isEmpty(attempt.getAttemptId())) {
                                attempt.setAttemptId(doc.getId());
                            }
                            attempts.add(attempt);
                        }
                    }
                    // Sort descending by timestamp (newest quiz first)
                    Collections.sort(attempts, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
                    callback.onSuccess(attempts);
                })
                .addOnFailureListener(e -> callback.onFailure(getReadableErrorMessage(e)));
    }

    /**
     * Converts technical Firebase exceptions into friendly user-facing messages.
     */
    public static String getReadableErrorMessage(Exception e) {
        if (e == null) {
            return "Something went wrong. Please try again.";
        }
        if (e instanceof FirebaseAuthInvalidUserException) {
            return "No account found with this email address.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Invalid email or password. Please check and try again.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists.";
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "Password is too weak. Please use at least 6 characters.";
        }
        String msg = e.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return "An unexpected error occurred. Please try again.";
        }
        if (msg.toLowerCase().contains("network") || msg.toLowerCase().contains("unable to resolve host")) {
            return "Network error. Please check your internet connection.";
        }
        if (msg.toLowerCase().contains("permission_denied") || msg.toLowerCase().contains("permission-denied")) {
            return "Access denied by Firestore security rules. Please verify rules in Firebase Console.";
        }
        return msg;
    }
}
