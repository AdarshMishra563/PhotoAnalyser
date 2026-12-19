import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Where the analyzer backend is, and its key: from local.properties (never committed).
// Over USB, `adb reverse tcp:10000 tcp:10000` makes the laptop's backend reachable at 127.0.0.1.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val analyzerBaseUrl = (localProps.getProperty("analyzerBaseUrl") ?: "http://127.0.0.1:10000").trim().trimEnd('/')
val analyzerKey = (localProps.getProperty("analyzerKey") ?: "").trim()
// Testing only: a fixed stand-in AI answer when the AI is unavailable (network/TestFallback.kt).
val aiTestFallback = localProps.getProperty("aiTestFallback")?.trim() == "true"

android {
    namespace = "com.datepe.photoanalyzer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.datepe.photoanalyzer"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
        buildConfigField("String", "ANALYZER_BASE_URL", "\"$analyzerBaseUrl\"")
        buildConfigField("String", "ANALYZER_KEY", "\"$analyzerKey\"")
        buildConfigField("boolean", "AI_TEST_FALLBACK", aiTestFallback.toString())
        // Real phones only (arm); the x86 copies of ML Kit's engine are for emulators and double the size.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            // R8: removes unused code (much smaller APK) and optimises Compose, so animations run smoother.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // A demo build: signed with the debug key so it installs straight from Gradle.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
            freeCompilerArgs.addAll(
                "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
                "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
                "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            )
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.androidx.exifinterface)
    // On-device face detection (bundled model, works offline). Detection only: no recognition.
    implementation(libs.mlkit.face)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
