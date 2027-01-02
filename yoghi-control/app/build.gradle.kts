plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "it.yoghi.control"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.yoghi.control"
        minSdk = 30
        targetSdk = 36
        versionCode = 50
        versionName = "0.50"
    }
    signingConfigs {
        create("yoghi") {
            storeFile = file("yoghi-control.keystore")
            storePassword = "cQFe3LTWNXtK9ADRuLQjVoFJ"
            keyAlias = "yoghi"
            keyPassword = "cQFe3LTWNXtK9ADRuLQjVoFJ"
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("yoghi") }
        debug { signingConfig = signingConfigs.getByName("yoghi") }
    }
    buildFeatures { compose = true; aidl = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
}
