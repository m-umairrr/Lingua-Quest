package com.umair.linguaquest;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * Login Activity supporting:
 * 1. Real Firebase Email & Password authentication
 * 2. Real Google Sign-In via Android Credential Manager + Firebase Auth
 * 3. Forgot Password reset email via Firebase Auth
 * 4. Navigation to RegisterActivity
 */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private View btnLogin, btnGoogleSignIn;
    private TextView tvLoginBtnText, tvGoogleBtnText, tvConfigWarning;
    private ProgressBar loginProgress, googleProgress;

    private CredentialManager credentialManager;
    private boolean isRequestInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        credentialManager = CredentialManager.create(this);

        // Warn gently if google-services.json has not been added yet
        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            tvConfigWarning.setVisibility(View.VISIBLE);
        }

        setupListeners();
    }

    private void bindViews() {
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);
        tvLoginBtnText = findViewById(R.id.tvLoginBtnText);
        tvGoogleBtnText = findViewById(R.id.tvGoogleBtnText);
        tvConfigWarning = findViewById(R.id.tvConfigWarning);
        loginProgress = findViewById(R.id.loginProgress);
        googleProgress = findViewById(R.id.googleProgress);
    }

    private void setupListeners() {
        // Email & Password Login OnClickListener
        btnLogin.setOnClickListener(v -> attemptEmailLogin());

        // Google Sign-In OnClickListener
        btnGoogleSignIn.setOnClickListener(v -> startGoogleSignIn());

        // Forgot Password OnClickListener
        findViewById(R.id.tvForgotPassword).setOnClickListener(v -> showForgotPasswordDialog());

        // Create Account navigation OnClickListener
        findViewById(R.id.tvRegister).setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
    }

    private void attemptEmailLogin() {
        if (isRequestInProgress) {
            return;
        }

        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            showErrorDialog("Firebase Not Configured", getString(R.string.firebase_not_configured));
            return;
        }

        String email = getText(etEmail);
        String password = getText(etPassword);

        tilEmail.setError(null);
        tilPassword.setError(null);

        boolean valid = true;
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Please enter your email address.");
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Please enter a valid email address.");
            valid = false;
        }

        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Please enter your password.");
            valid = false;
        }

        if (!valid) {
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            Toast.makeText(this, R.string.no_internet_error, Toast.LENGTH_LONG).show();
            return;
        }

        setEmailLoading(true);

        FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    setEmailLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(LoginActivity.this, "Welcome back to LinguaQuest!", Toast.LENGTH_SHORT).show();
                        navigateToHome();
                    } else {
                        String message = FirebaseHelper.getReadableErrorMessage(task.getException());
                        showErrorDialog("Sign In Failed", message);
                    }
                });
    }

    /**
     * Initiates Google Sign-In using the modern Android Credential Manager API.
     */
    private void startGoogleSignIn() {
        if (isRequestInProgress) {
            return;
        }

        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            showErrorDialog("Firebase Not Configured", getString(R.string.firebase_not_configured));
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            Toast.makeText(this, R.string.no_internet_error, Toast.LENGTH_LONG).show();
            return;
        }

        // Lookup default_web_client_id safely (auto-generated when google-services.json is present)
        int clientIdRes = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (clientIdRes == 0) {
            showErrorDialog(
                    "Google Sign-In Setup Needed",
                    "Web Client ID is missing. Add your SHA-1 fingerprint in Firebase Console, " +
                            "enable Google Sign-In, re-download google-services.json, and rebuild."
            );
            return;
        }

        String webClientId = getString(clientIdRes);
        if (TextUtils.isEmpty(webClientId)) {
            showErrorDialog("Google Sign-In Error", "Invalid Web Client ID in google-services.json.");
            return;
        }

        setGoogleLoading(true);

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                null,
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        handleGoogleCredential(response.getCredential());
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        setGoogleLoading(false);
                        if (e instanceof GetCredentialCancellationException) {
                            Toast.makeText(LoginActivity.this, "Google Sign-In cancelled.", Toast.LENGTH_SHORT).show();
                        } else if (e instanceof NoCredentialException) {
                            showErrorDialog(
                                    "No Google Account Found",
                                    "Please add a Google account on this device or sign in using email and password."
                            );
                        } else {
                            showErrorDialog(
                                    "Google Sign-In Failed",
                                    e.getMessage() != null ? e.getMessage() : "Unable to complete Google Sign-In."
                            );
                        }
                    }
                }
        );
    }

    private void handleGoogleCredential(Credential credential) {
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleToken =
                        GoogleIdTokenCredential.createFrom(credential.getData());
                signInWithFirebaseGoogleToken(googleToken.getIdToken());
            } catch (GoogleIdTokenParsingException e) {
                setGoogleLoading(false);
                showErrorDialog("Google Sign-In Error", "Received an invalid Google ID token.");
            }
        } else {
            setGoogleLoading(false);
            showErrorDialog("Google Sign-In Error", "Unexpected credential type returned.");
        }
    }

    private void signInWithFirebaseGoogleToken(String idToken) {
        AuthCredential authCredential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseAuth.getInstance()
                .signInWithCredential(authCredential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                        // Ensure user profile exists in Firestore "users" collection
                        FirebaseHelper.ensureUserProfileExists(user, new FirebaseHelper.SimpleCallback() {
                            @Override
                            public void onSuccess() {
                                setGoogleLoading(false);
                                Toast.makeText(LoginActivity.this, "Signed in with Google!", Toast.LENGTH_SHORT).show();
                                navigateToHome();
                            }

                            @Override
                            public void onFailure(String errorMessage) {
                                // Still allow user in even if profile save encounters a temporary issue
                                setGoogleLoading(false);
                                navigateToHome();
                            }
                        });
                    } else {
                        setGoogleLoading(false);
                        showErrorDialog("Authentication Failed",
                                FirebaseHelper.getReadableErrorMessage(task.getException()));
                    }
                });
    }

    private void showForgotPasswordDialog() {
        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            showErrorDialog("Firebase Not Configured", getString(R.string.firebase_not_configured));
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_forgot_password, null);
        TextInputLayout tilResetEmail = dialogView.findViewById(R.id.tilResetEmail);
        TextInputEditText etResetEmail = dialogView.findViewById(R.id.etResetEmail);

        // Pre-fill email if already typed on the login form
        String currentEmail = getText(etEmail);
        if (!TextUtils.isEmpty(currentEmail)) {
            etResetEmail.setText(currentEmail);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Reset Password")
                .setView(dialogView)
                .setPositiveButton("Send Link", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String email = getText(etResetEmail);
            if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilResetEmail.setError("Please enter a valid registered email.");
                return;
            }
            if (!FirebaseHelper.isNetworkAvailable(this)) {
                Toast.makeText(this, R.string.no_internet_error, Toast.LENGTH_LONG).show();
                return;
            }

            tilResetEmail.setError(null);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

            FirebaseAuth.getInstance()
                    .sendPasswordResetEmail(email)
                    .addOnSuccessListener(unused -> {
                        dialog.dismiss();
                        new MaterialAlertDialogBuilder(LoginActivity.this)
                                .setTitle("Email Sent")
                                .setMessage("A password reset link has been sent to " + email + ". Please check your inbox and spam folder.")
                                .setPositiveButton("OK", null)
                                .show();
                    })
                    .addOnFailureListener(e -> {
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        tilResetEmail.setError(FirebaseHelper.getReadableErrorMessage(e));
                    });
        }));

        dialog.show();
    }

    private void setEmailLoading(boolean loading) {
        isRequestInProgress = loading;
        btnLogin.setEnabled(!loading);
        btnGoogleSignIn.setEnabled(!loading);
        tvLoginBtnText.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void setGoogleLoading(boolean loading) {
        isRequestInProgress = loading;
        btnLogin.setEnabled(!loading);
        btnGoogleSignIn.setEnabled(!loading);
        tvGoogleBtnText.setText(loading ? "Signing in…" : getString(R.string.btn_google_signin));
        googleProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void navigateToHome() {
        Intent intent = new Intent(LoginActivity.this, HomeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }

    private void showErrorDialog(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private String getText(TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
