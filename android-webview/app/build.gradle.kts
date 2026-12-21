plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.duyundz.testlogic.lite.webview"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.duyundz.testlogic.lite.webview"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0-lite-webview"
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
