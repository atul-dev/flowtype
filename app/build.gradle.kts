plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.flowtype"
    // Compose 1.13 needs at least 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.flowtype.dictation"
        // Android 8.0. Newer features are used where the phone has them, each behind a check.
        minSdk = 26
        targetSdk = 36
        // The cloud build numbers each release, so a newer APK has a higher version.
        val build = providers.gradleProperty("buildNumber").orNull?.toIntOrNull() ?: 0
        versionCode = build + 1
        versionName = "0.1.$build"
        // Phones are ARM. x86_64 is for emulators, which test the same APK that is published.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // CI can supply one stable debug key, so that new builds install over old ones.
        val keystore = providers.environmentVariable("FLOWTYPE_DEBUG_KEYSTORE").orNull
        if (!keystore.isNullOrBlank()) {
            getByName("debug") { storeFile = file(keystore) }
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    // Vosk asks for the plain JNA jar, but Android needs the AAR with the native code.
    implementation(libs.vosk) {
        artifact { type = "aar" }
        isTransitive = false
    }
    implementation(libs.jna) {
        artifact { type = "aar" }
        isTransitive = false
    }
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
