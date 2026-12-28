package com.umair.linguaquest;

import android.content.Context;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

/**
 * Helper class wrapping Google ML Kit On-Device Translation (English -> Urdu).
 * Reuses a single Translator instance and caches the downloaded model on the device.
 */
public class TranslationHelper {

    public interface TranslationCallback {
        void onSuccess(String translatedText);
        void onFailure(String errorMessage);
    }

    private final Translator englishUrduTranslator;
    private boolean isModelReady = false;

    public TranslationHelper() {
        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.URDU)
                .build();
        this.englishUrduTranslator = Translation.getClient(options);
    }

    /**
     * Translates English text into Urdu.
     * Downloads the pretrained ML Kit model only once if it is not yet cached on device.
     */
    public void translateToUrdu(Context context, String text, TranslationCallback callback) {
        if (text == null || text.trim().isEmpty()) {
            callback.onFailure("No text available to translate.");
            return;
        }

        if (isModelReady) {
            runTranslation(text, callback);
            return;
        }

        // Allow download over Wi-Fi or mobile data so students can test anywhere
        DownloadConditions conditions = new DownloadConditions.Builder().build();

        englishUrduTranslator.downloadModelIfNeeded(conditions)
                .addOnSuccessListener(unused -> {
                    isModelReady = true;
                    runTranslation(text, callback);
                })
                .addOnFailureListener(e -> {
                    if (!FirebaseHelper.isNetworkAvailable(context)) {
                        callback.onFailure(
                                "Urdu translation model is not downloaded yet. Connect to the internet once to download it."
                        );
                    } else {
                        callback.onFailure(
                                "Could not download Urdu translation model. Please try again. (" +
                                        (e.getMessage() != null ? e.getMessage() : "Unknown error") + ")"
                        );
                    }
                });
    }

    private void runTranslation(String text, TranslationCallback callback) {
        englishUrduTranslator.translate(text)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onFailure(
                        "Translation failed: " + (e.getMessage() != null ? e.getMessage() : "Please try again.")
                ));
    }

    /**
     * Releases native ML Kit resources when the Activity is destroyed.
     */
    public void close() {
        englishUrduTranslator.close();
    }
}
