package com.umair.linguaquest;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

/**
 * Registration Activity that creates a new Firebase Authentication account
 * and saves the user's profile (uid, name, email, createdAt) inside Cloud Firestore.
 */
public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirmPassword;
    private TextInputEditText etName, etEmail, etPassword, etConfirmPassword;
    private View btnRegister;
    private TextView tvRegisterBtnText;
    private ProgressBar registerProgress;

    private boolean isRegistering = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        setupListeners();
    }

    private void bindViews() {
        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);
        tvRegisterBtnText = findViewById(R.id.tvRegisterBtnText);
        registerProgress = findViewById(R.id.registerProgress);
    }

    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finishWithTransition());
        findViewById(R.id.tvGoToLogin).setOnClickListener(v -> finishWithTransition());
        btnRegister.setOnClickListener(v -> attemptRegistration());
    }

    private void attemptRegistration() {
        if (isRegistering) {
            return;
        }

        if (!FirebaseHelper.isFirebaseConfigured(this)) {
            showErrorDialog("Firebase Not Configured", getString(R.string.firebase_not_configured));
            return;
        }

        String name = getText(etName);
        String email = getText(etEmail);
        String password = getText(etPassword);
        String confirmPassword = getText(etConfirmPassword);

        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);

        boolean valid = true;
        if (TextUtils.isEmpty(name) || name.length() < 2) {
            tilName.setError("Please enter your full name.");
            valid = false;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Please enter a valid email address.");
            valid = false;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters.");
            valid = false;
        }
        if (!password.equals(confirmPassword)) {
            tilConfirmPassword.setError("Passwords do not match.");
            valid = false;
        }

        if (!valid) {
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            Toast.makeText(this, R.string.no_internet_error, Toast.LENGTH_LONG).show();
            return;
        }

        setLoading(true);

        FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                        if (user == null) {
                            setLoading(false);
                            showErrorDialog("Registration Error", "Account created but user session could not be loaded.");
                            return;
                        }

                        // Update FirebaseAuth displayName for immediate greeting fallback
                        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                                .setDisplayName(name)
                                .build();
                        user.updateProfile(profileUpdate);

                        // Save user profile in Firestore "users" collection
                        FirebaseHelper.saveUserProfile(user.getUid(), name, email, new FirebaseHelper.SimpleCallback() {
                            @Override
                            public void onSuccess() {
                                setLoading(false);
                                Toast.makeText(RegisterActivity.this,
                                        "Account created! Welcome, " + name + "!", Toast.LENGTH_SHORT).show();
                                navigateToHome();
                            }

                            @Override
                            public void onFailure(String errorMessage) {
                                setLoading(false);
                                Toast.makeText(RegisterActivity.this,
                                        "Account created! (Profile sync retry later: " + errorMessage + ")",
                                        Toast.LENGTH_LONG).show();
                                navigateToHome();
                            }
                        });
                    } else {
                        setLoading(false);
                        showErrorDialog("Registration Failed",
                                FirebaseHelper.getReadableErrorMessage(task.getException()));
                    }
                });
    }

    private void setLoading(boolean loading) {
        isRegistering = loading;
        btnRegister.setEnabled(!loading);
        tvRegisterBtnText.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        registerProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void navigateToHome() {
        Intent intent = new Intent(RegisterActivity.this, HomeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }

    private void finishWithTransition() {
        finish();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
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
