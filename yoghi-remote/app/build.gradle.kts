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
        versionCode = 1
        versionName = "1.0"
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
}
