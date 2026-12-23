import java.util.Properties

plugins {
    id("com.android.application")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val squareApplicationId: String =
    localProperties.getProperty("SQUARE_APPLICATION_ID")
        ?: System.getenv("SQUARE_APPLICATION_ID")
        ?: ""

android {
    namespace = "com.zbspos.terminal"
    compileSdk = 37 // required by Square Mobile Payments SDK 2.7.0

    defaultConfig {
        applicationId = "com.zbspos.terminal"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        // Real phones and terminals only; x86 is for emulators and nearly doubles the download.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        buildConfigField("String", "SQUARE_APPLICATION_ID", "\"$squareApplicationId\"")
    }

    buildTypes {
        release {
            // Square's SDK does not support ProGuard/R8 shrinking.
            isMinifyEnabled = false
        }
    }

    // Compress native libraries inside the APK, for a much smaller download.
    packaging {
        jniLibs.useLegacyPackaging = true
    }

    lint {
        textReport = true
        // Raised by a crash notification inside Square's SDK. This app posts no notifications.
        disable += "NotificationPermission"
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val squareSdkVersion = "2.7.0"
    implementation("com.squareup.sdk:mobile-payments-sdk:$squareSdkVersion")
    // Simulated card reader for the Square Sandbox. Never shipped in release builds.
    debugImplementation("com.squareup.sdk:mockreader-ui:$squareSdkVersion")

    implementation("androidx.activity:activity:1.10.1")

    testImplementation("junit:junit:4.13.2")
}
