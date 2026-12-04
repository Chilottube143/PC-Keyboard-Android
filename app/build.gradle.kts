plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.pckeyboard.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pckeyboard.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.3.0"
    }

    // One persistent signing identity is shared by debug and release APKs.
    // Configure PC_KEYSTORE_BASE64, PC_KEYSTORE_PASSWORD, PC_KEY_ALIAS and PC_KEY_PASSWORD.
    val stableStorePath = System.getenv("PC_KEYSTORE_PATH")
    val stableStorePassword = System.getenv("PC_KEYSTORE_PASSWORD")
    val stableKeyAlias = System.getenv("PC_KEY_ALIAS")
    val stableKeyPassword = System.getenv("PC_KEY_PASSWORD")
    val hasStableSigning = !stableStorePath.isNullOrBlank() &&
        !stableStorePassword.isNullOrBlank() &&
        !stableKeyAlias.isNullOrBlank() &&
        !stableKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasStableSigning) {
            create("stable") {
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
            if (hasStableSigning) {
                signingConfig = signingConfigs.getByName("stable")
            }
            buildConfigField("String", "APP_OPEN_AD_UNIT_ID", "\"/21775744923/example/app-open\"")
        }
        release {
            if (hasStableSigning) {
                signingConfig = signingConfigs.getByName("stable")
            }
            isMinifyEnabled = false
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
