pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // This one test-only binary repeatedly gets HTTP 429 on hosted runners.
        // No other package is resolved from the documented Google Maven Central mirror.
        exclusiveContent {
            forRepository {
                maven {
                    name = "GoogleCentralMirrorForRoadTestRuntime"
                    url = uri("https://maven-central.storage-download.googleapis.com/maven2")
                }
            }
            filter { includeVersion("org.robolectric", "nativeruntime-dist-compat", "1.0.16") }
        }
    }
}
rootProject.name = "RoadPilot"
include(":app")
