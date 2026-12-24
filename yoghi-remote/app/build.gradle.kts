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
        versionCode = 2
        versionName = "2.0"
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
}
