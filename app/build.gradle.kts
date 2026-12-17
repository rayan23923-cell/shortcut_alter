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

    // Fixed key for the CI test APK, so each new test build installs over the previous one
    // instead of failing as an "invalid package" (CI would otherwise make a new random debug
    // key every run). Public test key only: the Play release is signed with a separate key.
    signingConfigs {
        getByName("debug") {
            storeFile = file("test-signing.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            // Phones only: drops x86 native libraries from the test APK to make it smaller.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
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

    testOptions {
        // Robolectric tests inflate the real widget layouts (GlassWidgetRenderTest).
        unitTests.isIncludeAndroidResources = true
    }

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
    implementation(libs.zxing.android.embedded) { isTransitive = false }
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(libs.androidx.security.crypto)


    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform(libs.compose.bom))
}

// Show full assertion messages in CI logs (the widget render test lists every failing design).
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

/**
 * RemoteViews can't switch a widget's typeface at runtime, so every glass widget layout gets
 * one generated copy per Arabic font (res/font/cal_*.ttf and amiri_bold): the same XML with
 * every TextView/TextClock/Chronometer set to that font. GlassWidgetRenderer picks
 * "<layout>__<font>" for a widget whose font isn't the default. Generated at build time, so
 * the ~1,300 copies never live in the repo.
 */
abstract class WidgetFontVariantsTask : DefaultTask() {
    @get:InputDirectory
    abstract val layoutDir: DirectoryProperty

    @get:InputDirectory
    abstract val fontDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val out = outputDir.get().asFile.resolve("layout")
        out.deleteRecursively()
        out.mkdirs()
        val fonts = fontDir.get().asFile.listFiles().orEmpty()
            .map { it.nameWithoutExtension }
            .filter { it.startsWith("cal_") || it == "amiri_bold" }
            .sorted()
        val element = Regex("""<(TextView|TextClock|Chronometer)\b([^>]*?)(/?>)""")
        val family = Regex("""\s*android:fontFamily="[^"]*"""")
        layoutDir.get().asFile.listFiles().orEmpty()
            .filter { it.name.matches(Regex("""widget_g(lass)?_.*\.xml""")) }
            .forEach { file ->
                val xml = file.readText()
                for (font in fonts) {
                    val text = element.replace(xml) { m ->
                        val attrs = m.groupValues[2].replace(family, "").trimEnd()
                        "<${m.groupValues[1]}$attrs\n    android:fontFamily=\"@font/$font\"${if (m.groupValues[3] == "/>") " />" else ">"}"
                    }
                    out.resolve("${file.nameWithoutExtension}__$font.xml").writeText(text)
                }
            }
    }
}

val widgetFontVariants = tasks.register<WidgetFontVariantsTask>("widgetFontVariants") {
    layoutDir.set(layout.projectDirectory.dir("src/main/res/layout"))
    fontDir.set(layout.projectDirectory.dir("src/main/res/font"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(widgetFontVariants, WidgetFontVariantsTask::outputDir)
    }
}
