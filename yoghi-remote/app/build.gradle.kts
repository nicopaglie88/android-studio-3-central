plugins {
    id("com.android.application")
}
android {
    namespace = "it.yoghi.remote"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.yoghi.remote"
        minSdk = 30
        targetSdk = 36
        versionCode = 28
        versionName = "3.26"
    }
    buildFeatures {
        aidl = true
    }
    signingConfigs {
        // Remote 3.25 (sicurezza, 2026-12-30): NESSUN segreto nel repo.
        // Keystore e password arrivano dall'ambiente: in CI dai
        // secrets di GitHub Actions, in locale dalle variabili
        // REMOTE_KEYSTORE_FILE / REMOTE_KEYSTORE_PASSWORD.
        // Senza ambiente la firma non e' configurata e la build
        // fallisce chiusa, mai con una chiave di ripiego.
        create("yoghi") {
            storeFile = System.getenv("REMOTE_KEYSTORE_FILE")?.let { file(it) }
            storePassword = System.getenv("REMOTE_KEYSTORE_PASSWORD")
            // Alias da ambiente (rotazione chiave 2026-12-30: la chiave
            // nuova ha un alias suo); default = alias storico.
            keyAlias = System.getenv("REMOTE_KEY_ALIAS") ?: "yoghi"
            keyPassword = System.getenv("REMOTE_KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("yoghi") }
        debug { signingConfig = signingConfigs.getByName("yoghi") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    // Remote 2.0: watchdog periodico che riavvia il PollService se ucciso.
    implementation("androidx.work:work-runtime:2.10.0")
    // Remote 3.8: client WebSocket del canale diretto col relay.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
