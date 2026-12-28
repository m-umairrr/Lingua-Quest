package com.umair.linguaquest;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView Adapter displaying previous quiz attempts in HomeActivity and HistoryActivity.
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.AttemptViewHolder> {

    public interface OnAttemptClickListener {
        void onAttemptClick(QuizAttempt attempt);
    }

    private final List<QuizAttempt> attempts = new ArrayList<>();
    private final OnAttemptClickListener listener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());

    public HistoryAdapter(OnAttemptClickListener listener) {
        this.listener = listener;
    }

    public void setAttempts(List<QuizAttempt> newAttempts) {
        attempts.clear();
        if (newAttempts != null) {
            attempts.addAll(newAttempts);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AttemptViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_quiz_attempt, parent, false);
        return new AttemptViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AttemptViewHolder holder, int position) {
        QuizAttempt attempt = attempts.get(position);
        holder.bind(attempt, dateFormat, listener);
    }

    @Override
    public int getItemCount() {
        return attempts.size();
    }

    static class AttemptViewHolder extends RecyclerView.ViewHolder {

        private final FrameLayout badgeContainer;
        private final TextView tvPercentage;
        private final TextView tvScore;
        private final TextView tvDate;
        private final TextView tvCorrect;
        private final TextView tvWrong;
        private final TextView tvAiBadge;

        AttemptViewHolder(@NonNull View itemView) {
            super(itemView);
            badgeContainer = itemView.findViewById(R.id.percentageBadgeContainer);
            tvPercentage = itemView.findViewById(R.id.tvItemPercentage);
            tvScore = itemView.findViewById(R.id.tvItemScore);
            tvDate = itemView.findViewById(R.id.tvItemDate);
            tvCorrect = itemView.findViewById(R.id.tvItemCorrect);
            tvWrong = itemView.findViewById(R.id.tvItemWrong);
            tvAiBadge = itemView.findViewById(R.id.tvItemAiBadge);
        }

        void bind(QuizAttempt attempt, SimpleDateFormat dateFormat, OnAttemptClickListener listener) {
            int pct = attempt.getPercentage();
            tvPercentage.setText(pct + "%");
            tvScore.setText("Score: " + attempt.getScore() + "/" + attempt.getTotalQuestions());
            tvCorrect.setText("Correct: " + attempt.getCorrectAnswers());
            tvWrong.setText("Wrong: " + attempt.getWrongAnswers());

            if (attempt.getTimestamp() > 0) {
                tvDate.setText(dateFormat.format(new Date(attempt.getTimestamp())));
            } else {
                tvDate.setText("Recent attempt");
            }

            // Show color-coded badge based on performance
            if (pct >= 80) {
                badgeContainer.setBackgroundResource(R.drawable.bg_badge_green);
                tvPercentage.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.success_dark));
            } else if (pct >= 50) {
                badgeContainer.setBackgroundResource(R.drawable.bg_badge_amber);
                tvPercentage.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.warning_dark));
            } else {
                badgeContainer.setBackgroundResource(R.drawable.bg_badge_red);
                tvPercentage.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.error_dark));
            }

            // Show AI Saved chip when feedback is stored in Firestore
            boolean hasFeedback = attempt.getAiFeedback() != null && !attempt.getAiFeedback().trim().isEmpty();
            tvAiBadge.setVisibility(hasFeedback ? View.VISIBLE : View.GONE);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAttemptClick(attempt);
                }
            });
        }
    }
}
