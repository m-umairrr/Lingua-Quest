package com.umair.linguaquest;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;

/**
 * Model class representing a single vocabulary quiz question stored in Firestore.
 * Firestore requires a public empty constructor and matching getters/setters.
 */
public class Question implements Serializable {

    private String questionId;
    private String word;
    private String meaning;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private String correctAnswer;
    private String category;
    private String difficulty;

    // Empty constructor required for Firestore deserialization
    public Question() {
    }

    public Question(String questionId, String word, String meaning,
                    String optionA, String optionB, String optionC, String optionD,
                    String correctAnswer, String category, String difficulty) {
        this.questionId = questionId;
        this.word = word;
        this.meaning = meaning;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctAnswer = correctAnswer;
        this.category = category;
        this.difficulty = difficulty;
    }

    /**
     * Returns all four options as a list for easy binding in QuizActivity.
     */
    public List<String> getOptions() {
        return Arrays.asList(
                optionA != null ? optionA : "",
                optionB != null ? optionB : "",
                optionC != null ? optionC : "",
                optionD != null ? optionD : ""
        );
    }

    public String getQuestionId() {
        return questionId;
    }

    public void setQuestionId(String questionId) {
        this.questionId = questionId;
    }

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }

    public String getMeaning() {
        return meaning;
    }

    public void setMeaning(String meaning) {
        this.meaning = meaning;
    }

    public String getOptionA() {
        return optionA;
    }

    public void setOptionA(String optionA) {
        this.optionA = optionA;
    }

    public String getOptionB() {
        return optionB;
    }

    public void setOptionB(String optionB) {
        this.optionB = optionB;
    }

    public String getOptionC() {
        return optionC;
    }

    public void setOptionC(String optionC) {
        this.optionC = optionC;
    }

    public String getOptionD() {
        return optionD;
    }

    public void setOptionD(String optionD) {
        this.optionD = optionD;
    }

    public String getCorrectAnswer() {
        return correctAnswer;
    }

    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }
}
