import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.1.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
    id("org.jetbrains.compose") version "1.8.0"
}

kotlin {
    jvmToolchain(17)
    // Data + UI code shared with the Android app.
    sourceSets.main { kotlin.srcDir("../shared/src/main/kotlin") }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
    implementation("org.json:json:20240303")
}

compose.desktop {
    application {
        mainClass = "com.goldbook.mac.MainKt"
        jvmArgs += listOf("-Xmx512m", "-Dapple.awt.application.appearance=NSAppearanceNameDarkAqua")
        nativeDistributions {
            targetFormats(TargetFormat.Dmg)
            packageName = "GoldBook"
            packageVersion = "1.0.0"
            description = "GoldBook – live order book zlata z Bybitu"
            macOS {
                bundleID = "com.goldbook.mac"
                dockName = "GoldBook"
            }
        }
        buildTypes.release.proguard { isEnabled.set(false) }
    }
}
