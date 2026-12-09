import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing (public builds). keystore.properties lives in the project root and is gitignored:
//   storeFile=~/.gatonet/gatonet-release.jks
//   keyAlias=gatonet
// The password never goes in a file: it comes from GATONET_KEYSTORE_PASSWORD (e.g. read from the macOS
// Keychain, see the gatonet-deploy-gp520 skill). Without keystore.properties, release falls back to the
// local debug key (fine for sideload tests, never for a public release).
val releaseKeystore: Properties? = rootProject.file("keystore.properties").takeIf { it.isFile }
    ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
val releaseKeystorePassword: String? = providers.environmentVariable("GATONET_KEYSTORE_PASSWORD").orNull

android {
    namespace = "app.gatonet.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.gatonet.tv"
        minSdk = 23
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore.getProperty("storeFile").replaceFirst("~", System.getProperty("user.home")))
                keyAlias = releaseKeystore.getProperty("keyAlias")
                // PKCS12 keystores (keytool's default) use one password for the store and the key.
                storePassword = releaseKeystorePassword
                keyPassword = releaseKeystorePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (releaseKeystore != null) {
                if (releaseKeystorePassword == null) {
                    logger.warn("keystore.properties found but GATONET_KEYSTORE_PASSWORD is not set: release signing will fail")
                }
                signingConfigs.getByName("release")
            } else {
                logger.warn("No keystore.properties: the release APK is signed with the DEBUG key (sideload tests only)")
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true // BuildConfig.VERSION_NAME in the settings signature
    }

    androidResources {
        // Lists the app's languages (en default + pt) for the per-app language picker on Android 13+.
        // The default locale is declared in src/main/res/resources.properties.
        generateLocaleConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.ui)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    // org.json and XmlPullParser are stubs in the unit-test android.jar: real impls for JVM tests.
    testImplementation(libs.org.json)
    testImplementation(libs.kxml2)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
