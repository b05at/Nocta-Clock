plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version kommt aus der CI (GitHub Actions); lokal Fallback.
val ncVersionName: String = System.getenv("VERSION_NAME") ?: "0.1.0"
val ncVersionCode: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

android {
    namespace = "at.b05.nocta"
    compileSdk = 35

    defaultConfig {
        applicationId = "at.b05.nocta"
        minSdk = 26          // Android 8 – Echo Show 5 mit LineageOS 18 = Android 11
        targetSdk = 34
        versionCode = ncVersionCode
        versionName = ncVersionName
        buildConfigField("String", "UPDATE_REPO", "\"b05at/nocta-clock\"")
    }

    signingConfigs {
        create("release") {
            // Eigener Schlüssel über GitHub-Secrets möglich, sonst der feste Repo-Schlüssel.
            // Immer derselbe Schlüssel, sonst funktionieren In-App-Updates nicht.
            val ks = System.getenv("NOCTA_KEYSTORE_FILE")
            storeFile = if (ks != null) file(ks) else rootProject.file("keystore/nocta.jks")
            storePassword = System.getenv("NOCTA_KEYSTORE_PASSWORD") ?: "noctanocta"
            keyAlias = System.getenv("NOCTA_KEY_ALIAS") ?: "nocta"
            keyPassword = System.getenv("NOCTA_KEY_PASSWORD") ?: "noctanocta"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
