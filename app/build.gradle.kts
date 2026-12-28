plugins {
    alias(libs.plugins.android.application)
}

// Apply the Google Services plugin automatically when google-services.json is present.
// This lets the project compile cleanly before Firebase config is added.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn(
        "LinguaQuest: app/google-services.json not found. " +
            "Add your Firebase google-services.json to enable Authentication, Firestore, and AI Logic."
    )
}

android {
    namespace = "com.umair.linguaquest"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.umair.linguaquest"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Core AndroidX & Material Design
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.recyclerview)

    // Firebase BoM & services (versions managed by BoM)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.ai)

    // Google Sign-In via Android Credential Manager
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)

    // Google ML Kit On-Device Translation (English -> Urdu)
    implementation(libs.mlkit.translate)

    // Guava ListenableFuture support for Firebase AI Logic in Java
    implementation(libs.guava)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
