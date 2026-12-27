plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val roadCarWeather = providers.gradleProperty("roadWeatherCarDev").orNull == "true"
val roadLiveWeather = roadCarWeather || providers.gradleProperty("roadLiveWeatherDev").orNull == "true"
if (roadLiveWeather) {
    require(!providers.gradleProperty("roadPreviewAssetsDir").isPresent)
    require(!providers.gradleProperty("roadPreviewManifestDir").isPresent)
}
android {
    namespace = "it.roadpilot"
    compileSdk = 37
    defaultConfig {
        applicationId = "it.roadpilot.cloudroutingdev"
        minSdk = 28
        targetSdk = 36
        versionCode = 12
        versionName = "0.1.0-cloud-routing-dev"
        buildConfigField("boolean", "ROAD_LIVE_WEATHER_DEV", roadLiveWeather.toString())
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // A standalone importer APK can carry the trusted manifest without the maps.
    providers.gradleProperty("roadPreviewManifestDir").orNull?.let { path ->
        require(!providers.gradleProperty("roadPreviewAssetsDir").isPresent)
        val approved = file(path).canonicalFile
        val manifest = File(approved, "road-preview-manifest.json")
        require(approved.list()?.toSet() == setOf(manifest.name))
        require(manifest.isFile && manifest.length() in 1L..32_768L)
        sourceSets.getByName("debug").assets.srcDir(approved)
    }
    // Only an explicit local DEV build can package a reviewed host fixture.
    providers.gradleProperty("roadPreviewAssetsDir").orNull?.let { path ->
        val approved = file(path).canonicalFile
        require(File(approved, "road-preview-manifest.json").isFile)
        require(File(approved, "road-preview-data").isDirectory)
        sourceSets.getByName("debug").assets.srcDir(approved)
    }
    buildTypes.getByName("debug") {
        if (roadLiveWeather) applicationIdSuffix = if (roadCarWeather) ".weathercarqa" else ".weathertest"
    }
    sourceSets.getByName("debug").manifest.srcFile(
        when {
            roadCarWeather -> "src/weatherCarDev/AndroidManifest.xml"
            roadLiveWeather -> "src/weatherDev/AndroidManifest.xml"
            else -> "src/offlineDev/AndroidManifest.xml"
        }
    )
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
androidComponents.beforeVariants(androidComponents.selector().withBuildType("release")) { it.enable = false }
dependencies {
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.car.app:app-testing:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    implementation(files("libs/brouter-1.7.10-ro.jar"))
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.12.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
