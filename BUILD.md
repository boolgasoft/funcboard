# Building Funcboard

One Gradle build for the whole repository. Everything runs from its root (where
`settings.gradle.kts` is).

| Gradle module | Folder | Contents | Platforms |
|---|---|---|---|
| `:funcboard` | `sources/funcboard/` | the engine: layouts, modifiers, what a press means; no user interface | Kotlin Multiplatform, `jvm()` target |
| `:funcboard-compose` | `sources/funcboard-compose/` | the keyboard on the screen, and the layout files (`composeResources`) | Compose Multiplatform, Android target |
| `:funcboard-layouts` | `sources/funcboard-layouts/` | the layout files alone, in a jar: for tools and tests on the JVM | Java |
| `:funcboard-demo` | `samples/funcboard-demo/` | a small application using it; not published | Android |

## Requirements

- **Android Studio Panda 4 (2025.3.4)** or later.
- Android platform **37**.
- Gradle comes with the wrapper (9.4.1, Android Gradle Plugin 9.2.1). It runs on a **JDK 21**
  (`gradle/gradle-daemon-jvm.properties`) and downloads one if none is found.
- `local.properties` (the path of the Android SDK) is not versioned: Android Studio creates it
  when it opens the project.

## Build

```bash
./gradlew buildAll          # compiles everything, runs the tests and lint
./gradlew packageAllDebug   # build/dist/funcboard-demo-<version>-debug.apk
```

In Android Studio: **Funcboard → Tasks → all projects**. The demo also installs with ▶, run
configuration `funcboard-demo`.

## Tests

```bash
./gradlew :funcboard:jvmTest
```

The keyboard of each layout is compared with what the original Java code computed
(`KeyboardReferenceTest`, one fingerprint per layout in `keyboard-reference.sha256`), and the
modifiers with their reference behaviour (`ModifierReferenceTest`). The text produced stays in
`sources/funcboard/build/`, to see what differs.

⚠️ An **intended change** to a layout file changes its fingerprint: regenerate it, after
checking the change is the one expected.

## Layouts

The file format: [`sources/funcboard/tools/FORMAT.md`](sources/funcboard/tools/FORMAT.md).
The files are **generated** by `sources/funcboard/tools/layout-converter/convert.py` (Python,
standard library only), from the layouts of SimpleKeyboard and Unexpected Keyboard, which are
not in this repository: the **`FUNCBOARD_UPSTREAM`** environment variable, required, names the
folder that holds them (`simple-keyboard-148/`, `Unexpected-Keyboard-1.30.3/`).

```bash
cd sources/funcboard/tools/layout-converter
python convert.py                       # every layout
python -m unittest discover -s tests    # the converter's test
python check_exemplars.py               # each language has its letters on the keyboard (CLDR)
```

`check_exemplars.py` reads `cldr/exemplars.json`, extracted once and for all from the Unicode
CLDR data by `fetch_cldr.py` (license: `licenses/Unicode-3.0.txt`).

## Publishing

The coordinates are `com.github.boolgasoft.funcboard-android-keyboard-library:<module>:<version>`
(`funcboard`, `funcboard-compose`, `funcboard-layouts`), set in `build.gradle.kts`: JitPack
names the group after the repository. **JitPack** builds them from the tags of the repository; the tag is the version, without a "v" (`0.1.0`). On JitPack
the published version is the tag itself (`build.gradle.kts` reads it from JitPack's `VERSION`),
so that a trial tag such as `0.1.0-rc1` gives consistent artifacts; elsewhere it is the
`version` written in `build.gradle.kts`, which a release tag must match. `jitpack.yml` gives
JitPack its JDK and the modules to publish.

To check the published form without putting anything online:

```bash
./gradlew publishToMavenLocal
```

then build the application that uses Funcboard against the local Maven repository
(`mavenLocal()`).
