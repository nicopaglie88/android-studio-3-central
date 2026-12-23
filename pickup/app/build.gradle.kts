plugins {
    id("com.android.application")
}
android {
    namespace = "it.sonda.pickup"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.sonda.pickup"
        minSdk = 28
        targetSdk = 36
        versionCode = 12
        versionName = "2.10"
    }
    signingConfigs {
        create("sonda") {
            storeFile = file("sonda.keystore")
            storePassword = "sonda2026"
            keyAlias = "sonda"
            keyPassword = "sonda2026"
        }
    }
    buildTypes {
        release { isMinifyEnabled = false }
        debug { signingConfig = signingConfigs.getByName("sonda") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("androidx.health.connect:connect-client:1.1.0-alpha12")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.google.android.gms:play-services-location:21.3.0")
}
