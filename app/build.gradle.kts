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
        versionCode = 3
        versionName = "1.2.0"
    }

    // Optional persistent debug signing. Configure these GitHub Actions secrets:
    // PC_KEYSTORE_BASE64, PC_KEYSTORE_PASSWORD, PC_KEY_ALIAS, PC_KEY_PASSWORD.
    // Without them, local/debug builds continue using Android's default debug key.
    val stableStorePath = System.getenv("PC_KEYSTORE_PATH")
    val stableStorePassword = System.getenv("PC_KEYSTORE_PASSWORD")
    val stableKeyAlias = System.getenv("PC_KEY_ALIAS")
    val stableKeyPassword = System.getenv("PC_KEY_PASSWORD")
    val hasStableDebugSigning = !stableStorePath.isNullOrBlank() &&
        !stableStorePassword.isNullOrBlank() &&
        !stableKeyAlias.isNullOrBlank() &&
        !stableKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasStableDebugSigning) {
            create("stableDebug") {
                storeFile = file(stableStorePath!!)
                storePassword = stableStorePassword
                keyAlias = stableKeyAlias
                keyPassword = stableKeyPassword
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            // Use the same private key on every CI build when configured.
            if (hasStableDebugSigning) {
                signingConfig = signingConfigs.getByName("stableDebug")
            }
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
