// Platform-free GatoNet code (models, M3U/XMLTV parsing, EPG logic, network, caches, settings),
// shared by the Android TV app and the desktop app. Plain Kotlin/JVM: every target is a JVM.
// Rule: nothing here may import android.* — platform pieces are injected (XML parser, DataStore, files).
plugins {
    alias(libs.plugins.kotlin.jvm)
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
    api(libs.kotlinx.coroutines.core)
    api(libs.okhttp)
    api(libs.androidx.datastore.preferences.core)

    // Android ships org.json and XmlPullParser in the platform: compile against them only, so the APK
    // doesn't bundle duplicate platform classes. The desktop app adds them at runtime.
    compileOnly(libs.org.json)
    compileOnly(libs.kxml2)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test) // virtual time for PlaybackSession's timers
    testImplementation(libs.org.json)
    testImplementation(libs.kxml2)
}
