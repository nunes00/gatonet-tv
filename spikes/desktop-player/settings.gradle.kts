// Standalone spike build: not part of the Android build. Run with
//   ./gradlew -p spikes/desktop-player run --args="<playlist url or file>"
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}
rootProject.name = "gatonet-desktop-spike"
