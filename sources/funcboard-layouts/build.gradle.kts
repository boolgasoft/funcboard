// The layout files alone, in a plain jar: the same files as :funcboard-compose's, for what runs
// on the JVM without Android -- tools, and the tests of an application that checks its own
// logic against the real layouts. They are read as resources: layouts/<id>.json,
// layouts/layouts-index.json.
plugins {
    `java-library`
    // published as com.github.boolgasoft.funcboard-android-keyboard-library:funcboard-layouts
    // (JitPack builds it from the tags)
    `maven-publish`
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}

sourceSets {
    main {
        resources {
            srcDir("../funcboard-compose/src/commonMain/composeResources/files")
            include("layouts/**")
        }
    }
}
