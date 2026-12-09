import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.puzzlecounter"
    compileSdk {
        // 37.1: the current Compose libraries are built against it (the target stays 37)
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.hugenay.puzzlecounter"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The upload key is not part of the project: keystore.properties (git-ignored, next to settings.gradle.kts) holds
    // storeFile, storePassword, keyAlias and keyPassword. Without it the release build is simply left unsigned.
    val keystoreFile = rootProject.file("keystore.properties")
    val keystoreProperties = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use(::load) }
    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // R8 for everything (app, libraries): shrinks, optimizes and renames. The keep rules of the project are in
            // src/main/keepRules (the TensorFlow Lite classes that the Google Play services use by name).
            optimization {
                enable = true
            }
            // The app has no native code of its own, but its libraries bring some (TensorFlow Lite client, CameraX,
            // Compose graphics: 4 libraries, 16 files for the 4 ABIs). This puts the symbol table of every native library
            // that still has one into the bundle, so that the Play Console can name the functions of a native crash.
            // Today all of them are delivered stripped by their vendors (checked with readelf: only .dynsym is left, and
            // the build packages them unchanged), so there is nothing to put in and the Play Console hint "contains native
            // code, no debug symbols" stays; it is only a recommendation. The log line of
            // ":app:extractReleaseNativeSymbolTables" ("has already been stripped") is no proof by itself: without the NDK
            // (not installed on this PC) AGP can neither strip nor extract and says the same about a library that still
            // has its symbols. For the symbols of a future library version the NDK has to be installed first.
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        // The model is memory-mapped straight from the assets, which only works uncompressed.
        noCompress += "tflite"
        // The languages of the app (res/values-xx, res/resources.properties) for Android's per-app language setting.
        generateLocaleConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // collectAsStateWithLifecycle, LocalLifecycleOwner (came in through other libraries so far)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.exifinterface)
    // Per-app language (AppCompatDelegate.setApplicationLocales), also before Android 13
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // TensorFlow Lite runtime from Google Play services
    implementation(libs.play.services.tflite.java)
    implementation(libs.play.services.tflite.gpu)
    implementation(libs.play.services.tasks)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
