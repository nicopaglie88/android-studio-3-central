plugins {
    id("com.android.application")
}
android {
    namespace = "it.sonda.fitbit3vie"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.sonda.fitbit3vie"
        minSdk = 28
        targetSdk = 36
        versionCode = 11
        versionName = "1.10"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("androidx.health.connect:connect-client:1.1.0-alpha12")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
