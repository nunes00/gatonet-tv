// Screens shared by the Android TV app and the desktop app (Compose Multiplatform).
// Android keeps the TV components (tv-material3) through androidMain; desktopMain gets its own.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    androidLibrary {
        namespace = "app.gatonet.tv.ui.shared"
        compileSdk = 36
        minSdk = 23
        // Packs the Compose Resources (strings) into the Android library.
        androidResources { enable = true }
    }
    jvm("desktop")

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    targets.all {
        compilations.all {
            compileTaskProvider.configure {
                (compilerOptions as? org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions)
                    ?.jvmTarget?.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            api(compose.runtime) // Color, TextStyle, Modifier in the public API
            implementation(compose.foundation)
            api(compose.ui)
            api(compose.components.resources) // stringResource(Res.string.…) for the app too
            api(libs.jetbrains.lifecycle.viewmodel.compose) // MainViewModel; the app builds its factory
            implementation(libs.jetbrains.lifecycle.runtime.compose)
            implementation(libs.coil.compose) // channel logos
            implementation(libs.jetbrains.material.icons.core) // Icons.Filled.*
        }
        androidMain.dependencies {
            implementation(libs.androidx.tv.material)
            implementation(libs.androidx.activity.compose) // BackHandler
        }
        // Desktop UI tests (mouse input) run headless on the JVM, no device needed.
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.junit)
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

compose.resources {
    publicResClass = true // the Android app's screens read Res.string too while they move here
    packageOfResClass = "app.gatonet.tv.ui.shared.resources"
}
