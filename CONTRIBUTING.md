# Contributing to Funcboard

Funcboard is maintained on spare time: issues and pull requests are read, but answers may take
a while.

## Issues and pull requests

- **Small fixes** (a bug, a typo, the word of a special key in a language): a pull request is
  welcome directly.
- **Anything else** (a feature, an option, a change of behaviour, a refactoring): **open an
  issue first**, so that we agree on it before you spend time on the code.
- **A layout that is wrong for your language**: an issue is enough. Name the layout
  (`layout-azerty-fr`…), and say what is missing or misplaced.
- **A security problem**: not in a public issue, see [`SECURITY.md`](SECURITY.md).

## Before a pull request

- Build and check as described in [`BUILD.md`](BUILD.md): `./gradlew buildAll` must pass
  (compilation, tests, lint).
- Say in the pull request what you tried it on: the demo or your own application, the phone
  and its Android version.

## Layouts

- `layout-*.json` and `symbols-*.json` are **generated** by the converter
  (`sources/funcboard/tools/layout-converter/`): do not edit them by hand, the next conversion
  would undo it. Change the converter or its rules (`rules.json`, `adjustments/`), then
  convert again (see [`BUILD.md`](BUILD.md), "Layouts").
- `panel-*.json` are written by hand.
- The format: [`sources/funcboard/tools/FORMAT.md`](sources/funcboard/tools/FORMAT.md).
- An intended change to a layout changes its fingerprint in the tests: regenerate it, after
  checking the change is the one expected.

## Code

- **Everything in the code is in English**: comments, identifiers, messages.
- Follow the style of the code around: fields start with `m` (`mKeyboard`), local variables
  with `l` (`lColors`).
- **The keyboard knows no application**: nothing in Funcboard may depend on the application
  that uses it. What an application needs to change is an option of the API.
- **No fixed grid**: no constant such as "10 keys" or "4 rows". The keyboard draws the rows it
  is given.
- `sources/funcboard/` is **pure Kotlin Multiplatform**: no Android or JVM API in
  `src/commonMain`.

## Version

The version is set in `build.gradle.kts` (`version`), and the demo takes its own from it.
JitPack publishes the tags of the repository, under their exact name: the tag is the version,
without a "v" (`0.1.0`). It changes **only for a new release**,
when the maintainer decides: a pull request leaves it as it is.

While the version is `0.x`, the API may still change from one release to the next.
