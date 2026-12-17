import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.shortcutalter.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.shortcutalter.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    buildFeatures { compose = true }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)
    implementation(libs.zxing.core)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(libs.androidx.security.crypto)

    // Offline speech recognition (Vosk, see app/.../speech/) — the JNA `@aar` artifact
    // is spelled out with its exact coordinate string (matching alphacep's own official
    // demo app) rather than through the version catalog, because the `@aar` packaging
    // suffix is a Gradle short-hand notation the catalog's plain `module = "g:a"` form
    // can't express; vosk-android needs its native bindings resolved as an AAR, not the
    // plain (non-Android) jna jar Gradle would otherwise pick.
    implementation(libs.vosk.android)
    implementation("net.java.dev.jna:jna:5.18.1@aar")

    // Second offline speech engine (Whisper, see app/.../speech/WhisperSpeechSession.kt) —
    // a prebuilt whisper.cpp AAR, arm64-v8a only. Unlike Vosk it has one multilingual model
    // per size rather than one model per language, so its own catalog/manager are separate
    // types from VoskModelCatalog/VoskModelManager rather than reusing them.
    implementation(libs.whisper.android)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
}
