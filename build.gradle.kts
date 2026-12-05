plugins {
    id("com.android.application") version "9.2.1" apply false
    id("com.android.kotlin.multiplatform.library") version "9.2.1" apply false
    id("com.android.lint") version "9.2.1" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.compose") version "1.12.2" apply false
}

// The coordinates applications use (JitPack builds them from the tags of
// github.com/boolgasoft/funcboard-android-keyboard-library). An application that includes this
// folder as a build of its own (included build) gets these projects in their place.
allprojects {
    group = "com.github.boolgasoft.funcboard-android-keyboard-library"
    // JitPack builds a tag with JITPACK=true and VERSION=<the tag>: the published modules take
    // the tag as their version, so that a trial tag (0.1.0-rc1) gives consistent artifacts --
    // Kotlin Multiplatform's .module files name their variants by this version.
    version = System.getenv("VERSION")?.takeIf { System.getenv("JITPACK") == "true" } ?: "0.1.0"

    // What the published POMs say of every module: tools that list licenses (AboutLibraries,
    // for example) and Maven Central read them there.
    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            publications.withType<MavenPublication>().configureEach {
                pom {
                    name.set("Funcboard")
                    description.set("The keyboard of a desktop computer on a touch screen, in the scripts of the world.")
                    url.set("https://github.com/boolgasoft/funcboard-android-keyboard-library")
                    licenses {
                        license {
                            name.set("Apache License 2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        }
                    }
                    developers {
                        developer {
                            id.set("ElmerBauerman")
                            name.set("Elmer Bauerman")
                            organization.set("Boolgasoft")
                        }
                    }
                    scm {
                        url.set("https://github.com/boolgasoft/funcboard-android-keyboard-library")
                    }
                }
            }
        }
    }
}

// In the Gradle window under Funcboard > Tasks > all projects:
//  - buildAll: compiles everything, runs the tests and lint;
//  - packageAllDebug: puts the demo's debug APK in build/dist/, its version in its name.

// The APK name below reads the version the demo declares.
evaluationDependsOn(":funcboard-demo")
val buildAll by tasks.registering {
    group = "all projects"
    description = "Compiles every module, runs the tests and lint."
    dependsOn(
        ":funcboard:jvmTest", ":funcboard-compose:lint", ":funcboard-layouts:build",
        ":funcboard-demo:assembleDebug", ":funcboard-demo:lintDebug",
    )
}

val packageAllDebug by tasks.registering(Sync::class) {
    group = "all projects"
    description = "Puts the demo's debug APK in build/dist."
    val lVersion = project(":funcboard-demo").extensions
        .getByType<com.android.build.api.dsl.ApplicationExtension>().defaultConfig.versionName ?: "unknown"
    dependsOn(":funcboard-demo:assembleDebug")
    into(layout.buildDirectory.dir("dist"))
    from(project(":funcboard-demo").layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
        rename { "funcboard-demo-$lVersion-debug.apk" }
    }
}
