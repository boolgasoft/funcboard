// A small application using Funcboard: the proof that it serves any application. It depends
// on :funcboard-compose alone. Not published on Play.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "boolgasoft.funcboard.demo"
    compileSdk = 37

    defaultConfig {
        applicationId = "boolgasoft.funcboard.demo"
        minSdk = 24
        targetSdk = 37
        // the library's version (build.gradle.kts at the root): 0.1.0 is versionCode 100; a
        // trial tag built by JitPack (0.1.0-rc1) counts as its release
        versionName = project.version.toString()
        versionCode = versionName!!.substringBefore('-').split(".").map { it.toInt() }
            .let { (lMajor, lMinor, lPatch) -> lMajor * 10000 + lMinor * 100 + lPatch }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":funcboard-compose"))
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
}
