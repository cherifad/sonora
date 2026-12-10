plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The Wear companion: it shows what the phone is playing and drives it. No playback of its own,
// so no audio permissions and no foreground service — the phone keeps the music.
android {
    namespace = "com.adlen.sonora.wear"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.adlen.sonora.wear"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui.graphics)
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    // Material 3 for Wear: the round-screen layout, the position indicator, the chips.
    implementation("androidx.wear.compose:compose-material3:1.7.1")
    implementation("androidx.wear.compose:compose-foundation:1.7.1")

    // The Data Layer: state and commands between the phone and the watch.
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
}
