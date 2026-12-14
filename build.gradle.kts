plugins {
    // AGP 9+ provides built-in Kotlin support, so org.jetbrains.kotlin.android
    // is no longer applied. Only the Compose compiler plugin is declared.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // Plain Kotlin/JVM for :core, the platform-free code shared by the Android app and the desktop app.
    alias(libs.plugins.kotlin.jvm) apply false
}
