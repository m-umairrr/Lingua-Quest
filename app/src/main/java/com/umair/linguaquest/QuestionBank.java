package com.umair.linguaquest;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Curated bank of 30 English vocabulary questions (10 Easy, 10 Medium, 10 Hard).
 * Powers:
 * 1. The Daily Word Spotlight card on HomeActivity.
 * 2. One-tap Firestore seeding into the "questions" collection when it is empty.
 */
public class QuestionBank {

    public static List<Question> getAllQuestions() {
        List<Question> list = new ArrayList<>();

        // --- Easy (10) ---
        list.add(new Question("q01", "Abundant", "Existing or available in large quantities; plentiful.",
                "Rare", "Plentiful", "Empty", "Weak", "Plentiful", "General", "Easy"));
        list.add(new Question("q02", "Complicated", "Consisting of many interconnected parts; difficult to understand.",
                "Simple", "Clear", "Difficult", "Short", "Difficult", "Daily Life", "Easy"));
        list.add(new Question("q03", "Diligent", "Showing steady, careful, and persistent effort.",
                "Hardworking", "Careless", "Sleepy", "Selfish", "Hardworking", "Academic", "Easy"));
        list.add(new Question("q04", "Fragile", "Easily broken, damaged, or destroyed.",
                "Strong", "Delicate", "Heavy", "Solid", "Delicate", "General", "Easy"));
        list.add(new Question("q05", "Generous", "Willing to give more than is expected or necessary.",
                "Greedy", "Kind and giving", "Angry", "Silent", "Kind and giving", "Daily Life", "Easy"));
        list.add(new Question("q06", "Reluctant", "Unwilling and hesitant to do something.",
                "Eager", "Hesitant", "Excited", "Certain", "Hesitant", "General", "Easy"));
        list.add(new Question("q07", "Brief", "Of short duration or concise expression.",
                "Endless", "Loud", "Short", "Wide", "Short", "Academic", "Easy"));
        list.add(new Question("q08", "Genuine", "Truly what something is said to be; authentic.",
                "Fake", "Authentic", "Hidden", "Broken", "Authentic", "Daily Life", "Easy"));
        list.add(new Question("q09", "Cautious", "Careful to avoid potential problems or dangers.",
                "Reckless", "Careful", "Rushed", "Bold", "Careful", "Daily Life", "Easy"));
        list.add(new Question("q10", "Vivid", "Producing powerful feelings or strong, clear images in the mind.",
                "Dull", "Blurry", "Bright and clear", "Faint", "Bright and clear", "Literature", "Easy"));

        // --- Medium (10) ---
        list.add(new Question("q11", "Resilient", "Able to recover quickly from difficulties or setbacks.",
                "Adaptable and strong", "Easily defeated", "Indifferent", "Boastful", "Adaptable and strong", "Psychology", "Medium"));
        list.add(new Question("q12", "Ambiguous", "Open to more than one interpretation; unclear.",
                "Precise", "Unclear", "Guaranteed", "Ordinary", "Unclear", "Academic", "Medium"));
        list.add(new Question("q13", "Eloquent", "Fluent, persuasive, and expressive in speaking or writing.",
                "Awkward", "Articulate", "Quiet", "Confused", "Articulate", "Literature", "Medium"));
        list.add(new Question("q14", "Pragmatic", "Dealing with things sensibly and realistically.",
                "Practical", "Imaginary", "Stubborn", "Reckless", "Practical", "Academic", "Medium"));
        list.add(new Question("q15", "Innovative", "Featuring new methods; advanced and original.",
                "Outdated", "Creative and new", "Boring", "Repetitive", "Creative and new", "Technology", "Medium"));
        list.add(new Question("q16", "Inevitable", "Certain to happen; impossible to avoid.",
                "Unavoidable", "Unlikely", "Temporary", "Optional", "Unavoidable", "General", "Medium"));
        list.add(new Question("q17", "Scrutinize", "To examine or inspect closely and thoroughly.",
                "Ignore", "Examine closely", "Approve quickly", "Forget", "Examine closely", "Academic", "Medium"));
        list.add(new Question("q18", "Versatile", "Able to adapt or be adapted to many different functions.",
                "Limited", "Multi-talented", "Rigid", "Unreliable", "Multi-talented", "Daily Life", "Medium"));
        list.add(new Question("q19", "Meticulous", "Showing great attention to detail; very careful and precise.",
                "Careless", "Extremely careful", "Hasty", "Noisy", "Extremely careful", "Academic", "Medium"));
        list.add(new Question("q20", "Empathy", "The ability to understand and share the feelings of another.",
                "Indifference", "Understanding others' feelings", "Anger", "Competition", "Understanding others' feelings", "Psychology", "Medium"));

        // --- Hard (10) ---
        list.add(new Question("q21", "Ephemeral", "Lasting for a very short time.",
                "Permanent", "Short-lived", "Ancient", "Massive", "Short-lived", "Literature", "Hard"));
        list.add(new Question("q22", "Ubiquitous", "Present, appearing, or found everywhere.",
                "Scarce", "Everywhere", "Invisible", "Distant", "Everywhere", "Technology", "Hard"));
        list.add(new Question("q23", "Mitigate", "To make something less severe, serious, or painful.",
                "Worsen", "Lessen", "Create", "Ignore", "Lessen", "Science", "Hard"));
        list.add(new Question("q24", "Candid", "Truthful and straightforward; frank.",
                "Secretive", "Honest and frank", "Deceptive", "Polite only", "Honest and frank", "General", "Hard"));
        list.add(new Question("q25", "Alleviate", "To make suffering, deficiency, or a problem less severe.",
                "Relieve", "Increase", "Delay", "Complicate", "Relieve", "Science", "Hard"));
        list.add(new Question("q26", "Benevolent", "Well-meaning and kindly.",
                "Cruel", "Compassionate", "Anxious", "Stubborn", "Compassionate", "Literature", "Hard"));
        list.add(new Question("q27", "Aesthetic", "Concerned with beauty or the appreciation of beauty.",
                "Visually pleasing", "Functional only", "Mathematically exact", "Hazardous", "Visually pleasing", "Art & Design", "Hard"));
        list.add(new Question("q28", "Tenacious", "Holding firmly to something; persistent and determined.",
                "Quitting easily", "Persistent", "Forgetful", "Passive", "Persistent", "Psychology", "Hard"));
        list.add(new Question("q29", "Lucid", "Expressed clearly and easy to understand.",
                "Confusing", "Clear and coherent", "Hidden", "Silent", "Clear and coherent", "Academic", "Hard"));
        list.add(new Question("q30", "Paradigm", "A typical example, pattern, or model of something.",
                "Mistake", "Model or pattern", "Contradiction", "Obstacle", "Model or pattern", "Science", "Hard"));

        return list;
    }

    /**
     * Returns one deterministic "Word of the Day" based on the current calendar day.
     */
    public static Question getDailyWord() {
        List<Question> all = getAllQuestions();
        int dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return all.get(dayOfYear % all.size());
    }

    /**
     * Uploads all 30 questions to Firestore's "questions" collection in a single atomic WriteBatch.
     */
    public static void seedToFirestore(FirebaseHelper.SimpleCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();

        for (Question q : getAllQuestions()) {
            DocumentReference ref = db.collection(FirebaseHelper.COLLECTION_QUESTIONS)
                    .document(q.getQuestionId());
            batch.set(ref, q);
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onSuccess();
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onFailure(FirebaseHelper.getReadableErrorMessage(e));
                    }
                });
    }
}
