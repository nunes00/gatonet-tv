plugins {
    kotlin("jvm") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
    id("org.jetbrains.compose") version "1.10.3"
}

kotlin { jvmToolchain(21) }

// Proof of portability: the app's pure core (models + M3U parser) compiled as-is for the desktop JVM.
sourceSets.main {
    kotlin.srcDir("../../app/src/main/java")
    kotlin.include("spike/**", "app/gatonet/tv/core/model/**", "app/gatonet/tv/core/playlist/**")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("uk.co.caprica:vlcj:4.12.1")
}

compose.desktop {
    application {
        mainClass = "spike.MainKt"
        jvmArgs += listOf("-Xmx512m")
    }
}
