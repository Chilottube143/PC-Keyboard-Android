plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.pckeyboard.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pckeyboard.app"
        // GMA Next-Gen SDK requires Android API 24 or higher.
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            // Google's official App Open test unit. Never use live ads while debugging.
            buildConfigField("String", "APP_OPEN_AD_UNIT_ID", "\"/21775744923/example/app-open\"")
        }
        release {
            // The publisher's live App Open unit is used only in release builds.
            buildConfigField("String", "APP_OPEN_AD_UNIT_ID", "\"ca-app-pub-6309598243644896/8578388549\"")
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

dependencies {
    implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
}
