plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose") version "1.6.11"
    kotlin("plugin.serialization")
}

kotlin {
    jvm("desktop") {
        compilations.all {
            kotlinOptions { jvmTarget = "17" }
        }
    }

    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.kmp.netmonitor.desktop.MainKt"

        jvmArgs += "-Dskiko.renderApi=SOFTWARE"

        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
            )
            packageName = "NetMonitorDesktop"
            packageVersion = "1.0.0"

            windows {
                menuGroup = "NetMonitor"
                upgradeUuid = "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
            }
        }
    }
}
