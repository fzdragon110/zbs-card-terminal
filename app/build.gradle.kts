import java.util.Properties

plugins {
    id("com.android.application")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
// Address of the ZBS server, such as https://terminal.example.com. If empty, Setup asks for it.
val serverUrl: String =
    localProperties.getProperty("SERVER_URL")
        ?: System.getenv("SERVER_URL")
        ?: ""
require(serverUrl.isEmpty() || Regex("https://[a-z0-9.-]+").matches(serverUrl)) {
    "SERVER_URL must look like https://terminal.example.com, with nothing after it"
}

android {
    namespace = "com.zbspos.terminal"
    compileSdk = 37 // required by Square Mobile Payments SDK 2.7.0

    defaultConfig {
        applicationId = "com.zbspos.terminal"
        minSdk = 28
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
        // Real phones and terminals only; x86 is for emulators.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        buildConfigField("String", "SERVER_URL", "\"$serverUrl\"")
    }

    buildTypes {
        release {
            // Square's SDK does not support ProGuard/R8 shrinking.
            isMinifyEnabled = false
        }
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
    testImplementation("org.json:json:20240303") // Android's own copy is stubbed out in unit tests
}
