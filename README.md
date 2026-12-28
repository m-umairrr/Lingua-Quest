# LinguaQuest – AI-Powered Vocabulary Quiz App

LinguaQuest is a modern Android vocabulary quiz application written in **Java** with **XML layouts**, built for a BSCS Mobile Application Development assignment. It demonstrates real **Firebase Authentication**, **Google Sign-In (Credential Manager)**, **Cloud Firestore**, **Google ML Kit On-Device Translation (English → Urdu)**, and **Firebase AI Logic (Gemini)**.

> **Package Name / Application ID:** `com.umair.linguaquest`

---

## 1. Key Features

- **Splash Screen (`SplashActivity`)**: Animated logo, tagline *"Learn Words. Master Language."*, 2-second loading animation, and automatic auth check.
- **Email/Password Authentication (`LoginActivity`, `RegisterActivity`)**: Real Firebase Authentication with input validation, show/hide password toggle, duplicate-click guard, and Forgot Password reset email dialog.
- **Google Sign-In**: Modern Android Credential Manager (`GetGoogleIdOption`) integrated with Firebase Auth (`GoogleAuthProvider`).
- **Dashboard (`HomeActivity`)**: Personalized greeting (cached with `SharedPreferences` + synced from Firestore), Total Quizzes, Best Score, Average Score, Start Quiz hero card, Recent Attempts preview, and Logout confirmation.
- **Main Quiz (`QuizActivity`)**: Fetches Firestore questions once, shuffles and selects 10 random questions, displays one question at a time with progress bar, live score pill, category/difficulty badges, 4 selectable option cards, blocks skipping without selection, tracks wrongly answered words in an `ArrayList<String>`, and preserves state on rotation.
- **Translate to Urdu (`TranslationHelper`)**: Real Google ML Kit pretrained English→Urdu model downloaded on demand and reused for every subsequent question with loading indicator and offline error handling.
- **Result Screen (`ResultActivity`)**: Circular score progress ring, Total/Correct/Wrong breakdown, wrongly answered word chips, single-save Firestore protection (`attemptSaved`), and action buttons.
- **AI Study Coach (`AIStudyCoach`)**: Real pretrained **Gemini (`gemini-2.5-flash`)** model via **Firebase AI Logic** (`GenerativeModelFutures`). Asynchronous `ListenableFuture` with 30-second timeout, network check, error mapping, and saves feedback to Firestore so history views never re-call AI.
- **Quiz History (`HistoryActivity`, `HistoryAdapter`)**: `RecyclerView` listing only the signed-in user's attempts newest-first. Tapping any attempt opens its saved result and saved AI feedback.

---

## 2. Project Structure

```text
app/src/main/java/com/umair/linguaquest/
├── SplashActivity.java       # Launch screen & auth router
├── LoginActivity.java        # Email/password, Google Sign-In, Forgot Password
├── RegisterActivity.java     # Account creation + Firestore profile save
├── HomeActivity.java         # Dashboard, stats, recent attempts, logout
├── QuizActivity.java         # 10-question Firestore quiz + Urdu translation
├── ResultActivity.java       # Score card, Firestore save, Gemini AI Coach
├── HistoryActivity.java      # RecyclerView of past quiz attempts
├── HistoryAdapter.java       # Adapter & ViewHolder for quiz attempt cards
├── AIStudyCoach.java         # Firebase AI Logic (Gemini) async helper
├── TranslationHelper.java    # Google ML Kit English -> Urdu helper
├── FirebaseHelper.java       # Centralized Auth & Firestore operations
├── Question.java             # Vocabulary question POJO model
└── QuizAttempt.java          # Completed attempt POJO model (Serializable)

firestore/
├── firestore.rules           # Production-safe Firestore security rules
└── sample_questions.json     # 25 English vocabulary questions (Easy/Medium/Hard)
```

---

## 3. Firebase Project Setup (Required Before Running Online Features)

1. Go to [Firebase Console](https://console.firebase.google.com/) and create a project named **LinguaQuest**.
2. Click **Add app → Android**:
   - **Package name:** `com.umair.linguaquest`
   - **App nickname:** `LinguaQuest`
   - **Debug signing certificate SHA-1** (required for Google Sign-In):
     Run in Android Studio Terminal:
     ```bash
     ./gradlew signingReport
     ```
     Copy the `SHA1` under `Variant: debug`.
3. Download **`google-services.json`** and place it inside:
   ```text
   LinguaQuest/app/google-services.json
   ```
   *(The project's `app/build.gradle.kts` automatically detects and applies `com.google.gms.google-services` once this file is placed there. No API keys are hardcoded in Java.)*
4. Sync Gradle (**File → Sync Project with Gradle Files**) and rebuild.

### Enable Authentication
- In Firebase Console → **Build → Authentication → Get started**:
  - Enable **Email/Password**.
  - Enable **Google** (select a support email, save, then **re-download `google-services.json`** so `default_web_client_id` is generated automatically!).

### Configure Cloud Firestore
- In Firebase Console → **Build → Firestore Database → Create database** (start in test mode or immediately paste the rules below).
- Open the **Rules** tab and paste the contents of `firestore/firestore.rules`, then click **Publish**.

### Collections Schema
- **`users/{uid}`**: `uid`, `name`, `email`, `createdAt`
- **`questions/{questionId}`**: `questionId`, `word`, `meaning`, `optionA`, `optionB`, `optionC`, `optionD`, `correctAnswer`, `category`, `difficulty`
- **`attempts/{attemptId}`**: `attemptId`, `userId`, `score`, `totalQuestions`, `correctAnswers`, `wrongAnswers`, `percentage`, `timestamp`, `wronglyAnsweredWords`, `aiFeedback`

### Import 25 Sample Questions
Open `firestore/sample_questions.json` and add the documents to the **`questions`** collection in Firestore:
- **Option A (Fastest via Console):** Manually add 10–25 documents in the `questions` collection using the exact field names shown in `sample_questions.json`.
- **Option B (Node.js Admin script):** Use the Firebase Admin SDK locally with your service account JSON to bulk-insert every entry from `firestore/sample_questions.json` using `questionId` as the document ID.

### Enable Firebase AI Logic (Gemini Study Coach)
1. In Firebase Console → **Build → AI Logic → Get started**.
2. Choose **Gemini Developer API** (free tier works for student demos).
3. Follow the prompt to enable the API in your project.
4. No API key needs to be copied into Java source files — `FirebaseAI.getInstance(GenerativeBackend.googleAI())` communicates securely through your Firebase configuration!

> **Note on Google ML Kit Translation:** No Firebase setup or API key is required. On the first tap of **"Translate to Urdu"**, the app downloads the pretrained English→Urdu model once and caches it on the device for future translations.

---

## 4. Viva Explanation Cheat Sheet

| Component | How It Works (Simple Explanation) |
|---|---|
| **Firebase Auth** | Handles real account signup, login, session persistence (`getCurrentUser()`), and password reset emails securely on Google servers. |
| **Credential Manager Google Sign-In** | Requests a Google ID token via `GetGoogleIdOption`, then exchanges it with Firebase via `GoogleAuthProvider.getCredential()`. |
| **Cloud Firestore** | NoSQL cloud database with 3 collections (`users`, `questions`, `attempts`). Security rules enforce that users only read/write their own data. |
| **Data Structures** | Uses `ArrayList<Question>` for the shuffled 10-question quiz, `ArrayList<String>` for wrongly answered words, `int` counters for score, and `HashMap` when writing user profiles. |
| **ML Kit Translation** | Uses Google's pretrained English→Urdu neural model via `Translation.getClient(options)`. Reuses one `Translator` instance in `QuizActivity` and closes it in `onDestroy()`. |
| **Firebase AI Logic (Gemini)** | Uses `GenerativeModelFutures` (the Java wrapper around `gemini-2.5-flash`) returning a Guava `ListenableFuture`. Runs off the UI thread with a 30s timeout and delivers results on the main thread via `ContextCompat.getMainExecutor()`. |
| **RecyclerView** | Efficiently renders scrolling quiz attempt cards using `HistoryAdapter` and `AttemptViewHolder` (view recycling prevents lag on long histories). |
| **SharedPreferences** | Caches the signed-in user's name locally so `HomeActivity` displays it immediately before Firestore responds. |
| **Listeners & Callbacks** | Uses `OnClickListener`, `OnBackPressedCallback`, Firebase `addOnCompleteListener`/`addOnSuccessListener`/`addOnFailureListener`, and Guava `FutureCallback` for AI responses. |
