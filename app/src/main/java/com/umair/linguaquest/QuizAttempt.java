package com.umair.linguaquest;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Model class representing a completed quiz attempt saved under Firestore's "attempts" collection.
 * Implements Serializable so it can be passed safely from HistoryActivity to ResultActivity.
 */
public class QuizAttempt implements Serializable {

    private String attemptId;
    private String userId;
    private int score;
    private int totalQuestions;
    private int correctAnswers;
    private int wrongAnswers;
    private int percentage;
    private long timestamp;
    private List<String> wronglyAnsweredWords;
    private String aiFeedback;

    // Empty constructor required by Firestore
    public QuizAttempt() {
        this.wronglyAnsweredWords = new ArrayList<>();
        this.aiFeedback = "";
    }

    public QuizAttempt(String attemptId, String userId, int score, int totalQuestions,
                       int correctAnswers, int wrongAnswers, int percentage,
                       long timestamp, List<String> wronglyAnsweredWords, String aiFeedback) {
        this.attemptId = attemptId;
        this.userId = userId;
        this.score = score;
        this.totalQuestions = totalQuestions;
        this.correctAnswers = correctAnswers;
        this.wrongAnswers = wrongAnswers;
        this.percentage = percentage;
        this.timestamp = timestamp;
        this.wronglyAnsweredWords = wronglyAnsweredWords != null
                ? new ArrayList<>(wronglyAnsweredWords)
                : new ArrayList<>();
        this.aiFeedback = aiFeedback != null ? aiFeedback : "";
    }

    public String getAttemptId() {
        return attemptId;
    }

    public void setAttemptId(String attemptId) {
        this.attemptId = attemptId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public void setTotalQuestions(int totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public int getCorrectAnswers() {
        return correctAnswers;
    }

    public void setCorrectAnswers(int correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    public int getWrongAnswers() {
        return wrongAnswers;
    }

    public void setWrongAnswers(int wrongAnswers) {
        this.wrongAnswers = wrongAnswers;
    }

    public int getPercentage() {
        return percentage;
    }

    public void setPercentage(int percentage) {
        this.percentage = percentage;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public List<String> getWronglyAnsweredWords() {
        return wronglyAnsweredWords != null ? wronglyAnsweredWords : new ArrayList<>();
    }

    public void setWronglyAnsweredWords(List<String> wronglyAnsweredWords) {
        this.wronglyAnsweredWords = wronglyAnsweredWords != null
                ? new ArrayList<>(wronglyAnsweredWords)
                : new ArrayList<>();
    }

    public String getAiFeedback() {
        return aiFeedback;
    }

    public void setAiFeedback(String aiFeedback) {
        this.aiFeedback = aiFeedback;
    }
}
