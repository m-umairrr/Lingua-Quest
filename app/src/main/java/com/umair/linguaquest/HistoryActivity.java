package com.umair.linguaquest;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseUser;

import java.util.List;

/**
 * Quiz History Activity displaying all past quiz attempts for the signed-in user
 * using a RecyclerView. Tapping an attempt opens ResultActivity with saved AI feedback.
 */
public class HistoryActivity extends AppCompatActivity {

    private RecyclerView rvHistory;
    private View historyProgress, historyEmptyLayout, historyErrorLayout;
    private TextView tvHistoryError;
    private HistoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_history);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        setupRecyclerView();
        setupListeners();
        loadHistory();
    }

    private void bindViews() {
        rvHistory = findViewById(R.id.rvHistory);
        historyProgress = findViewById(R.id.historyProgress);
        historyEmptyLayout = findViewById(R.id.historyEmptyLayout);
        historyErrorLayout = findViewById(R.id.historyErrorLayout);
        tvHistoryError = findViewById(R.id.tvHistoryError);
    }

    private void setupRecyclerView() {
        adapter = new HistoryAdapter(attempt -> {
            Intent intent = new Intent(HistoryActivity.this, ResultActivity.class);
            intent.putExtra(ResultActivity.EXTRA_ATTEMPT, attempt);
            intent.putExtra(ResultActivity.EXTRA_FROM_HISTORY, true);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        rvHistory.setAdapter(adapter);
    }

    private void setupListeners() {
        findViewById(R.id.btnHistoryBack).setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
        findViewById(R.id.btnHistoryRefresh).setOnClickListener(v -> loadHistory());
    }

    private void loadHistory() {
        showLoading();

        FirebaseUser user = FirebaseHelper.getCurrentUser(this);
        if (user == null) {
            showError("Please sign in to view your quiz history.");
            return;
        }

        if (!FirebaseHelper.isNetworkAvailable(this)) {
            showError(getString(R.string.no_internet_error));
            return;
        }

        FirebaseHelper.fetchUserAttempts(user.getUid(), new FirebaseHelper.AttemptsCallback() {
            @Override
            public void onSuccess(List<QuizAttempt> attempts) {
                if (attempts == null || attempts.isEmpty()) {
                    showEmpty();
                } else {
                    adapter.setAttempts(attempts);
                    showList();
                }
            }

            @Override
            public void onFailure(String errorMessage) {
                showError(errorMessage);
            }
        });
    }

    private void showLoading() {
        historyProgress.setVisibility(View.VISIBLE);
        rvHistory.setVisibility(View.GONE);
        historyEmptyLayout.setVisibility(View.GONE);
        historyErrorLayout.setVisibility(View.GONE);
    }

    private void showList() {
        historyProgress.setVisibility(View.GONE);
        rvHistory.setVisibility(View.VISIBLE);
        historyEmptyLayout.setVisibility(View.GONE);
        historyErrorLayout.setVisibility(View.GONE);
    }

    private void showEmpty() {
        historyProgress.setVisibility(View.GONE);
        rvHistory.setVisibility(View.GONE);
        historyEmptyLayout.setVisibility(View.VISIBLE);
        historyErrorLayout.setVisibility(View.GONE);
    }

    private void showError(String message) {
        historyProgress.setVisibility(View.GONE);
        rvHistory.setVisibility(View.GONE);
        historyEmptyLayout.setVisibility(View.GONE);
        historyErrorLayout.setVisibility(View.VISIBLE);
        tvHistoryError.setText(message);
    }
}
