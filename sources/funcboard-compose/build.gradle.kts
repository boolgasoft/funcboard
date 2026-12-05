// The keyboard's interface and its layouts, on top of :funcboard: knows no
// application. Compose Multiplatform with its code in commonMain: what does not exist on iPhone is
// refused by the compiler from now on. Android target only for now (iOS needs macOS).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    // the plugin above makes no lint task of its own (AGP 9.2)
    id("com.android.lint")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    // published as com.github.boolgasoft.funcboard-android-keyboard-library:funcboard-compose
    // (JitPack builds it from the tags)
    `maven-publish`
}

kotlin {
    android {
        namespace = "boolgasoft.funcboard.compose"
        compileSdk = 37
        minSdk = 24
        // the layouts and the symbols panels are Compose resources (composeResources), packaged
        // through Android's resource processing, off by default with this plugin
        androidResources {
            enable = true
        }
        // the tests run on the computer (none yet): without them, the commonTest source set the
        // Compose resources prepare belongs to no compilation, and Gradle warns at every sync
        withHostTest {}
        // applies to Kotlin and Java alike
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":funcboard"))
            api("org.jetbrains.compose.runtime:runtime:1.12.2")
            api("org.jetbrains.compose.ui:ui:1.12.2")
            implementation("org.jetbrains.compose.foundation:foundation:1.12.2")
            implementation("org.jetbrains.compose.components:components-resources:1.12.2")
        }
    }
}

compose.resources {
    packageOfResClass = "boolgasoft.funcboard.compose.resources"
}
