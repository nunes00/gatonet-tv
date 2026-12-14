// GatoNet TV for Windows, macOS and Linux: the shared screens (:ui) and logic (:core) in a
// Compose Desktop window, with libVLC (vlcj) as the player.
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing) // Dispatchers.Main = the Swing EDT (ViewModel scope)
    implementation(libs.vlcj)
    implementation(libs.coil.compose) // SingletonImageLoader (the screens use AsyncImage)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp) // HlsFallback, and the container's shared client
    // On Android these come with the platform; :core only compiles against them.
    implementation(libs.org.json)
    implementation(libs.kxml2)

    testImplementation(libs.junit)
}

// Installer metadata version. jpackage wants MAJOR ≥ 1 (macOS) and Windows upgrades need it to keep
// growing, while the app is 0.x: MAJOR + 1 keeps both (0.2.0 → 1.2.0, a future 1.0.0 → 2.0.0).
// The app itself shows gatonet.version.
fun installerVersion(version: String): String {
    val (major, minor, patch) = version.split('.').map { it.toInt() }
    return "${major + 1}.$minor.$patch"
}

compose.desktop {
    application {
        mainClass = "app.gatonet.tv.desktop.MainKt"
        val version = providers.gradleProperty("gatonet.version").get() // gradle.properties, shared with Android
        jvmArgs += listOf("-Xmx512m", "-Dgatonet.version=$version")
        nativeDistributions {
            // One installer per OS and architecture, each built on that OS (CI: .github/workflows/release.yml).
            // AppImage = jpackage's app folder; the release workflow turns it into a .AppImage file.
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.AppImage)
            packageName = "GatoNet TV"
            packageVersion = installerVersion(version)
            description = "IPTV player"
            vendor = "GatoNet"
            copyright = "GatoNet TV. libVLC: VideoLAN (LGPL-2.1+); see vlc-licenses."
            // libVLC + plugins, prepared per OS/arch by desktop/vlc/prepare_vlc.sh (empty = system VLC).
            appResourcesRootDir.set(layout.buildDirectory.dir("vlc-resources"))
            // The JDK modules the trimmed runtime needs: what `./gradlew :desktop:suggestRuntimeModules` lists.
            modules("java.instrument", "jdk.unsupported")
            macOS {
                bundleID = "app.gatonet.tv"
                dockName = "GatoNet TV"
                iconFile.set(project.file("icons/gatonet.icns"))
            }
            windows {
                iconFile.set(project.file("icons/gatonet.ico"))
                menuGroup = "GatoNet TV"
                shortcut = true
                dirChooser = true
                perUserInstall = true // no administrator needed
                // Fixed forever: lets a new MSI upgrade the installed one.
                upgradeUuid = "ecaf4127-ea7a-43e8-840b-98144e234906"
            }
            linux {
                iconFile.set(project.file("icons/gatonet.png"))
                packageName = "gatonet-tv"
                menuGroup = "AudioVideo"
                shortcut = true
            }
        }
    }
}
