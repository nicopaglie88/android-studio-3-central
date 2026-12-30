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
        versionCode = 27
        versionName = "3.25"
    }
    buildFeatures {
        aidl = true
    }
    signingConfigs {
        create("yoghi") {
            storeFile = file("yoghi-remote.keystore")
            storePassword = "e2KwEvaQEfzA7QepAjQN"
            keyAlias = "yoghi"
            keyPassword = "e2KwEvaQEfzA7QepAjQN"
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
