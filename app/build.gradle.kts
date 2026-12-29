import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The four specialUse foreground services (shake, floating bubble, headset button, sound
// effects for all apps) live in src/specialFgs. Debug builds always have them; the Play
// release leaves them out unless built with -Pwamid.specialFgs=true. See docs/PLAY_RELEASE.md.
val releaseSpecialFgs = (findProperty("wamid.specialFgs") as String?)?.toBoolean() ?: false

// Upload key for the Play release, never committed (the repository is public). Read from
// Gradle properties or the environment; with none set, the release stays unsigned.
fun signingValue(name: String): String? =
    (findProperty("wamid.upload.$name") as String?) ?: System.getenv("WAMID_UPLOAD_" + name.uppercase())
val uploadStoreFile = signingValue("storeFile")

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
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = file(uploadStoreFile)
                storePassword = signingValue("storePassword")
                keyAlias = signingValue("keyAlias")
                keyPassword = signingValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "SPECIAL_FGS", "true")
            // Phones only: drops x86 native libraries from the test APK to make it smaller.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
        release {
            buildConfigField("boolean", "SPECIAL_FGS", releaseSpecialFgs.toString())
            if (uploadStoreFile != null) signingConfig = signingConfigs.getByName("upload")
            isMinifyEnabled = true
            // Drops resources nothing references (library leftovers); smaller bundle. Widget layouts looked up by name are kept by res/raw/keep_resources.xml.
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The test APK for phones: the same shrunk (R8) code as the Play release, so problems
        // that only show up after shrinking are caught before upload, but signed with the
        // public test key and with every feature on. arm64 only (every phone from the last
        // ~8 years) and compressed native libraries: about a quarter of the debug APK's size.
        create("beta") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("boolean", "SPECIAL_FGS", "true")
            matchingFallbacks += listOf("release")
            ndk { abiFilters += listOf("arm64-v8a") }
            // Compressed native libraries: set per variant in androidComponents below.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("debug").manifest.srcFile("src/specialFgs/AndroidManifest.xml")
        getByName("beta").manifest.srcFile("src/specialFgs/AndroidManifest.xml")
        if (releaseSpecialFgs) getByName("release").manifest.srcFile("src/specialFgs/AndroidManifest.xml")
    }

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
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.camerax.mlkit)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.translate)
    // The wake word's neural ear: Google's speech_embedding run on the phone (app/wake/TfliteSpeechEmbedder).
    implementation(libs.litert)
    implementation(libs.mlkit.language.id)
    // Google on-device speech (Gemini Nano devices): offline Arabic fallback.
    implementation("com.google.mlkit:genai-speech-recognition:1.0.0-beta1")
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
 * Arabic fonts in widgets. A launcher inflates widget layouts with a restricted context,
 * and TextView ignores font resources there, so `android:fontFamily="@font/…"` never
 * reaches the home screen. Instead, every glass widget layout gets one generated copy per
 * font in which each TextView that has an id becomes a same-sized ImageView; the renderer
 * (FontRemoteViews) draws that view's text in the chosen font into a bitmap. Live clocks
 * (TextClock/Chronometer) stay text. res/raw/widget_text_meta.json lists, per layout,
 * each converted view's size, weight, line count, default colour and static text.
 * Generated at build time, so the ~1,300 copies never live in the repo.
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
        val raw = outputDir.get().asFile.resolve("raw")
        out.deleteRecursively()
        raw.deleteRecursively()
        out.mkdirs()
        raw.mkdirs()
        val fonts = fontDir.get().asFile.listFiles().orEmpty()
            .map { it.nameWithoutExtension }
            .filter { it.startsWith("cal_") || it == "amiri_bold" || it == "readex_pro" }
            .sorted()
        val element = Regex("""<TextView\b([^>]*?)/>""")
        val attr = Regex("""android:([A-Za-z_]+)="([^"]*)"""")
        fun esc(v: String) = v.replace("\\", "\\\\").replace("\"", "\\\"")
        val meta = StringBuilder("{")
        layoutDir.get().asFile.listFiles().orEmpty()
            .filter { it.name.matches(Regex("""widget_g(lass)?_.*\.xml""")) }
            .sortedBy { it.name }
            .forEach { file ->
                val xml = file.readText()
                val entries = mutableListOf<String>()
                val converted = element.replace(xml) { m ->
                    val a = attr.findAll(m.groupValues[1]).associate { it.groupValues[1] to it.groupValues[2] }
                    val id = a["id"]?.substringAfter("/") ?: return@replace m.value
                    val size = a["textSize"]?.removeSuffix("sp")?.toFloatOrNull()
                        ?: a["autoSizeMaxTextSize"]?.removeSuffix("sp")?.toFloatOrNull() ?: 14f
                    val family = a["fontFamily"].orEmpty()
                    val weight = when {
                        a["textStyle"]?.contains("bold") == true || family.endsWith("black") -> 700
                        family.endsWith("medium") -> 500
                        family.endsWith("light") || family.endsWith("thin") -> 300
                        else -> 400
                    }
                    val color = a["textColor"]?.substringAfter("@color/").orEmpty()
                    entries += "{\"id\":\"$id\",\"sp\":$size,\"w\":$weight,\"lines\":${a["maxLines"] ?: "1"}," +
                        "\"color\":\"${esc(color)}\",\"text\":\"${esc(a["text"].orEmpty())}\"}"
                    val keep = a.filterKeys { it.startsWith("layout_") || it == "id" || it == "visibility" }
                    fun Map<String, String>.xml() = this.entries.joinToString("") { "\n        android:${it.key}=\"${it.value}\"" }
                    // adjustViewBounds: a drawing squeezed by a small widget narrows with its height.
                    // (Only with a free width: a fixed one would stretch the height to match.)
                    fun image(free: Boolean) = "\n        android:scaleType=\"centerInside\"" + (if (free) "\n        android:adjustViewBounds=\"true\"" else "") +
                        "\n        android:importantForAccessibility=\"yes\" />"
                    val gravity = a["gravity"].orEmpty()
                    val stretched = a["layout_width"] == "0dp" || a["layout_width"] == "match_parent"
                    if (stretched && (a["maxLines"] ?: "1") == "1" && "center" !in gravity.replace("center_vertical", "")) {
                        // A label wider than its text keeps to its own side, as the text itself would.
                        // (ImageView has no scale type that follows the reading direction.)
                        val side = if ("end" in gravity) "end" else "start"
                        val inner = keep.filterKeys { !it.startsWith("layout_") }
                        "<FrameLayout${keep.filterKeys { it.startsWith("layout_") }.xml()}>\n        <ImageView${inner.xml()}" +
                            "\n        android:layout_width=\"wrap_content\"\n        android:layout_height=\"wrap_content\"" +
                            "\n        android:layout_gravity=\"center_vertical|$side\"${image(true)}\n        </FrameLayout>"
                    } else {
                        "<ImageView${keep.xml()}${image(a["layout_width"] == "wrap_content")}"
                    }
                }
                if (meta.length > 1) meta.append(",")
                meta.append("\"${file.nameWithoutExtension}\":[${entries.joinToString(",")}]")
                for (font in fonts) out.resolve("${file.nameWithoutExtension}__$font.xml").writeText(converted)
            }
        meta.append("}")
        raw.resolve("widget_text_meta.json").writeText(meta.toString())
    }
}

val widgetFontVariants = tasks.register<WidgetFontVariantsTask>("widgetFontVariants") {
    layoutDir.set(layout.projectDirectory.dir("src/main/res/layout"))
    fontDir.set(layout.projectDirectory.dir("src/main/res/font"))
}

androidComponents {
    onVariants(selector().withBuildType("beta")) { variant ->
        // A sideloaded test APK is downloaded over a phone connection: store its native
        // libraries compressed (about 55% smaller). The Play bundle keeps the default.
        variant.packaging.jniLibs.useLegacyPackaging.set(true)
    }
    onVariants { variant ->
        // Wamid Island's accessibility layer: every build except the Play release.
        val islandTop = variant.buildType != "release"
        variant.buildConfigFields?.put("ISLAND_TOP", com.android.build.api.variant.BuildConfigField("boolean", islandTop.toString(), "island top layer"))
        if (islandTop) variant.sources.manifests.addStaticManifestFile("src/islandTop/AndroidManifest.xml")
        variant.sources.res?.addGeneratedSourceDirectory(widgetFontVariants, WidgetFontVariantsTask::outputDir)
    }
}
