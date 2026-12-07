// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
// The module deliberately holds no UI and no playback code: the Subsonic client keeps playing,
// and a request made here lands in the same library later.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.adlen.sonora.droppedneedle"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation(libs.okhttp)
    implementation(libs.security.crypto)

    testImplementation("junit:junit:4.13.2")
    // The real org.json on the JVM (the Android stub throws in unit tests).
    testImplementation("org.json:json:20240303")
}
