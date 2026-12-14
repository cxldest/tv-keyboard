plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.tvkeyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.tvkeyboard"
        minSdk = 28
        targetSdk = 34 // Android 14 / Android TV OS 14
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

// No third-party dependencies on purpose: the keyboard only uses framework classes.
