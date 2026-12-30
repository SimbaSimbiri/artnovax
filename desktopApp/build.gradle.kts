import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.simbiri.artnovax.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "ArtNovaX"
            packageVersion = libs.versions.app.versionName.get()
            vendor = "ArtNovaX Mental Health Foundation"

            windows {
                menu = true
                perUserInstall = true

                // Keeps updates recognized as the same application.
                upgradeUuid = "6f0f3a0e-3f0b-4f5e-9a53-0b7c1c6d2a41"
            }
        }
    }
}
