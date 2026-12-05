# Funcboard

[![Build](https://github.com/boolgasoft/funcboard-android-keyboard-library/actions/workflows/build.yml/badge.svg)](https://github.com/boolgasoft/funcboard-android-keyboard-library/actions/workflows/build.yml)

An on-screen keyboard for Android apps that **control a computer**: remote desktop, PC remote,
SSH terminal. It is not a phone keyboard: it **sends keys, not just text** -- Ctrl, Alt, Win,
Esc, F1 to F12, the arrows, shortcuts such as Ctrl + C -- in the scripts of the world. A
**Jetpack Compose** component (Compose Multiplatform) to put in your own application, not a
system keyboard (IME).

<p align="center">
  <img src="docs/images/keyboard-hindi.png" width="270" alt="The Hindi layout">
  <img src="docs/images/keyboard-russian-variants.png" width="270" alt="The Russian layout, with the variants of a long press">
  <img src="docs/images/keyboard-special-panel.png" width="270" alt="The special panel: Esc, Tab, Insert, Delete, arrows, F1 to F12">
</p>

- **103 layouts** and 79 symbols panels, from the layouts of Android's AOSP keyboard;
- **modifiers** as on a physical keyboard: Ctrl + C, Shift + arrows, Caps Lock, a modifier sent
  alone;
- **long press** for variants, **repeat** on held keys, **capitals** in the language of the
  layout, not of the phone;
- **dimmed keys** when your application says what it can type (optional);
- **your colours**: keys, states and popup;
- written in **Compose Multiplatform**, its engine in pure **Kotlin Multiplatform**; Android
  only for now.

## Languages and scripts

**103 keyboard layouts in 72 languages**: the Latin, Cyrillic, Greek, Armenian and Georgian
scripts; the **right-to-left** scripts (Arabic, Persian, Urdu, Kurdish, Hebrew); the **scripts of
India** (Devanagari, Bengali, Gujarati, Tamil, Telugu, Kannada, Malayalam); Thai, Lao, Khmer,
and Korean (hangul).

Capitals, variants and hints follow the language of the layout; the layout names are given in
the language you choose.

<details>
<summary>The 72 languages</summary>

Afrikaans, Albanian, Arabic, Armenian, Azerbaijani, Basque, Belarusian, Bengali, Bulgarian,
Catalan, Central Kurdish (Sorani), Church Slavonic, Croatian, Czech, Danish, Dutch, English,
Esperanto, Estonian, Finnish, French, Galician, Georgian, German, Greek, Gujarati, Hawaiian,
Hebrew, Hindi, Hungarian, Icelandic, Indonesian, Italian, Kannada, Kazakh, Khmer, Korean,
Kyrgyz, Lao, Latvian, Lithuanian, Macedonian, Malay, Malayalam, Marathi, Mongolian, Nepali,
Norwegian Bokmål, Persian, Polish, Portuguese, Romanian, Russian, Sakha (Yakut), Serbian,
Slovak, Slovenian, Spanish, Swahili, Swedish, Tagalog, Tajik, Talysh, Tamil, Telugu, Thai,
Turkish, Ukrainian, Urdu, Uzbek, Vietnamese, Zulu.

Some have several layouts: French (AZERTY, BÉPO, Ergo-L, Canadian and Swiss QWERTY/QWERTZ),
English (US, UK, India, and Shavian), Bengali, Hindi, Nepali, Serbian, Turkish…
</details>

Status: **0.x, the API may still change.** Maintained on spare time: issues and pull requests are read, but answers may take a while.

## Get it

From JitPack, which builds it from the tags of this repository:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

// build.gradle.kts of your Android app
dependencies {
    implementation("com.github.boolgasoft.funcboard-android-keyboard-library:funcboard-compose:0.1.0")
}
```

`funcboard-compose` brings `funcboard`, the engine. Building it yourself: [`BUILD.md`](BUILD.md).

## Modules

| Module | Folder | Contents |
|---|---|---|
| `:funcboard` | `sources/funcboard/` | the engine: layouts, modifiers, what a press means. Pure Kotlin Multiplatform, no user interface |
| `:funcboard-compose` | `sources/funcboard-compose/` | the keyboard on the screen, and the layout files |
| `:funcboard-layouts` | `sources/funcboard-layouts/` | the layout files alone, in a plain jar, for tools and tests on the JVM |
| `:funcboard-demo` | `samples/funcboard-demo/` | a small application using it |

## Use

```kotlin
val keyboard = remember { FuncboardState() }

LaunchedEffect(keyboard) {
    keyboard.setOnKeyboardListener(object : OnKeyboardListener {
        override fun onCharacter(codePoint: Int, modifiers: Int) { /* a character typed */ }
        override fun onSpecialKey(keyName: String, modifiers: Int) { /* "enter", "left", "f5"... */ }
        override fun onModifiersAlone(modifiers: Int) { /* Ctrl held long, alone */ }
        override fun onModeKey(keyName: String) { /* "letters", "symbols", "panel": show that panel */ }
    })
    val letters = KeyboardLoader.load(FuncboardLayouts.source, "layout-azerty-fr", null)
    keyboard.show(letters, letters.language)
}

Funcboard(keyboard, Modifier.fillMaxWidth())
```

`modifiers` holds `KeyModifiers` flags. Shift is in the character itself (a capital); on a special
key, it is in the flags.

Reading a file is a suspending call: Android's main thread stays free. The whole of it, panels
and layout choice included, is in
[`MainActivity.kt`](samples/funcboard-demo/src/main/java/boolgasoft/funcboard/demo/MainActivity.kt).

Optional, through `FuncboardState`:

- `settings`: height (a share of the screen), long press delay, vibration;
- `setAvailableCharacters`: the keys your application cannot type are dimmed;
- `setImeSwitch`: a long press on the space bar switches an input method;
- `onVibrate`, a parameter of `Funcboard`: the keyboard says when and how long, you vibrate.

An application with classic views puts it in a `ComposeView`.

### Look

`Funcboard` takes a style for each kind of key, one for the popup of variants, and three
dimensions. Without them, `FuncboardDefaults`: light keys, violet when pressed or armed, orange
when locked or long pressed. To change some of them:

```kotlin
Funcboard(keyboard, Modifier.fillMaxWidth().background(Color(0xFF010A37)),
    letters = FuncboardDefaults.letters().copy(
        background = Color(0xFFA7ABB1), content = Color(0xFF010A37)),
    functions = FuncboardDefaults.functions().copy(
        background = Color(0xFFA4CB05), content = Color(0xFF010A37)),
    contentPadding = PaddingValues(4.dp),
    cornerRadius = 8.dp)
```

Each colour goes with the colour of what is drawn on it (`background` and `content`, `pressed`
and `pressedContent`...).

| Parameter | Options | For |
|---|---|---|
| `letters` | `background`, `pressed`, `hint` | the keys that type a character; their long press opens the variants |
| `functions` | `background`, `pressed`, `hint` | the keys that do something (Shift, Ctrl, arrows, Enter, space...), and every key of a panel |
| | `armed` | a modifier armed for the next key only, the second page of a panel |
| | `locked` | a modifier held until pressed again (Caps Lock) |
| | `longPressed` | a key whose long press did something (Ctrl sent alone, Esc from Tab, another panel...), while the finger stays on it; `locked` when not given |
| `popup` | `background`, `key`, `pressed` | the popup of variants: a small keyboard, one key per variant, spaced and rounded as the keys |
| | `border` | a line around the popup (a `BorderStroke`); none by default |
| `contentPadding` | | the space between the keyboard's edges and its keys (none by default) |
| `keySpacing` | | the space between two keys and between two rows, in the popup too (4 dp) |
| `cornerRadius` | | the corners of every key, the popup's included (4 dp) |

`hint` is the small sign in the corner of a key: top right on a letter (another character it
gives), top left on a function key (Esc on Tab, the panel of a long press).

The space between and around the keys is the background you give the keyboard (its `Modifier`,
or the view around it). The keyboard offers no choice of look to the person using your
application: that choice, if you want one, belongs to your settings.

## Layouts

`LayoutCatalog.load` lists them, with their names in the language you give.
[`sources/funcboard/tools/FORMAT.md`](sources/funcboard/tools/FORMAT.md) describes the files;
`sources/funcboard/tools/layout-converter/` makes them.
Your own `LayoutSource` can read yours from anywhere. Loaded with
`KeyboardLoader.settingsOf("platformMac")`, a layout has Command in place of Ctrl.

## Run the demo

From the root of the repository (see [`BUILD.md`](BUILD.md)):

```bash
./gradlew :funcboard-demo:installDebug
```

## License

Apache License 2.0. The layouts derive from SimpleKeyboard and AOSP LatinIME (Apache 2.0), the
icons are Material Symbols (Google, Apache 2.0).
