import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
}

// Optional release signing: drop a JKS at ./release.keystore and copy
// keystore.properties.template -> keystore.properties with real values.
// When absent, the release build falls back to the debug signing config so
// `assembleRelease` still emits an installable (debug-signed) APK.
val keystorePropsFile = rootProject.file("keystore.properties")
val releaseKeystoreFile = rootProject.file("release.keystore")
val releaseSigningAvailable = keystorePropsFile.exists() && releaseKeystoreFile.exists()
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use(::load)
}

android {
    namespace = "com.aarya.tvlauncher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.aarya.tvlauncher"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        // OpenAI key for live-caption translation — set openai.api.key in
        // local.properties (gitignored, never committed).
        val localProps = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.exists()) f.inputStream().use(::load)
        }
        buildConfigField(
            "String", "OPENAI_API_KEY",
            "\"${localProps.getProperty("openai.api.key", "")}\"",
        )
        // Xtream Codes (IPTV) credentials for the "New Movies" row.
        buildConfigField(
            "String", "IPTV_SERVER",
            "\"${localProps.getProperty("iptv.server", "")}\"",
        )
        buildConfigField(
            "String", "IPTV_USER",
            "\"${localProps.getProperty("iptv.user", "")}\"",
        )
        buildConfigField(
            "String", "IPTV_PASS",
            "\"${localProps.getProperty("iptv.pass", "")}\"",
        )
    }

    signingConfigs {
        if (releaseSigningAvailable) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (releaseSigningAvailable) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.tv:tv-material:1.0.0")
}
