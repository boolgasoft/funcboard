// The keyboard: layouts, loading, engine -- knows no application, so that any can use
// it. Code in commonMain only: what does not exist on
// iPhone is refused by the compiler from now on. No iOS target yet (it needs macOS).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    // published as com.github.boolgasoft.funcboard-android-keyboard-library:funcboard
    // (JitPack builds it from the tags)
    `maven-publish`
}

kotlin {
    compilerOptions {
        // Unicode is an expect object (java.lang.Character on the JVM): accepted as is
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    jvm {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
        }
    }

    sourceSets {
        commonMain.dependencies {
            // the layout files are read as a JSON tree: no generated serializers, no plugin
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmTest.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
        }
    }
}

// The tests read the layout files by their path: they must run again when a file changes.
tasks.withType<Test>().configureEach {
    inputs.dir(file("../funcboard-compose/src/commonMain/composeResources/files/layouts")).withPathSensitivity(PathSensitivity.RELATIVE)
}
