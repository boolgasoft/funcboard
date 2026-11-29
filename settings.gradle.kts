pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Funcboard"

// The modules live under sources/ and samples/:
//  - funcboard: the engine -- layouts, modifiers, what a press means (Kotlin Multiplatform);
//  - funcboard-compose: the keyboard on the screen, and the layout files (Compose
//    Multiplatform);
//  - funcboard-layouts: the layout files alone, in a plain jar, for tools and tests on the JVM;
//  - funcboard-demo: a small application using it.
include(":funcboard")
project(":funcboard").projectDir = file("sources/funcboard")
include(":funcboard-compose")
project(":funcboard-compose").projectDir = file("sources/funcboard-compose")
include(":funcboard-layouts")
project(":funcboard-layouts").projectDir = file("sources/funcboard-layouts")
include(":funcboard-demo")
project(":funcboard-demo").projectDir = file("samples/funcboard-demo")
