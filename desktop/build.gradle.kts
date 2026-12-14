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

compose.desktop {
    application {
        mainClass = "app.gatonet.tv.desktop.MainKt"
        val version = providers.gradleProperty("gatonet.version").get() // gradle.properties, shared with Android
        jvmArgs += listOf("-Xmx512m", "-Dgatonet.version=$version")
        nativeDistributions {
            // Formats and the embedded libVLC are step 5 (packaging); these let `run` work today.
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.AppImage)
            packageName = "GatoNet TV"
            // Installers need MAJOR ≥ 1 on macOS: settled with the packaging (step 5).
            packageVersion = "1.0.0"
        }
    }
}
