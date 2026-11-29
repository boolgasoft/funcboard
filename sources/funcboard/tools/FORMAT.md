# Funcboard layout format

Format **1**. JSON files in `sources/funcboard-compose/src/commonMain/composeResources/files/layouts/`.

Two kinds of files, **one grammar** — the engine renders both without telling them
apart:

| File | `kind` | Depends on the locale | Origin |
|---|---|---|---|
| `layout-*.json` | `layout` | yes | made by the converter (`sources/funcboard/tools/layout-converter/`) |
| `panel-*.json` | `panel` | no | written by hand |
| `symbols-*.json` | `symbols` | yes | made by the converter, one per locale |

> **The rule**: **layers** change characters on the same grid; a **panel** is another
> grid, made of keys. A panel is the same for an AZERTY user and a QWERTY user, so it
> does not come from the upstream data.

---

## Structure of a file

```jsonc
{
  "format": 1,
  "kind": "layout",
  "id": "azerty-fr",
  "label": "AZERTY",
  "locale": "fr",
  "layoutName": "AZERTY",
  "primary": true,
  "symbols": "symbols-fr",
  "provenance": { ... },
  "rows": [ ... ]
}
```

- `id`: `<layout>-<locale>` (`azerty-fr`, `qwerty-en_US`, `hindi-hi`); the file is
  named `layout-<id>.json`.
- `locale`: the locale **as SimpleKeyboard declares it** (`fr`, `en_US`, `sr_ZZ`). The
  country is only there where the upstream tells two variants apart.
- `layoutName`: the name of the layout ("AZERTY", "BÉPO"), shown after the language
  when the locale has several.
- `primary`: the main layout of its locale (the first one upstream); it is the one the
  "follow the device's language" setting picks.
- `symbols`: the symbols panel of the locale.

The converter also writes **`layouts-index.json`**: the list of the layouts (`id`,
`locale`, `layoutName`, `primary`), which the application reads for its picker without
opening each file. The labels ("Français — AZERTY") are built by the application from
the name of the language, in the language of the interface.

### `provenance`

Mandatory. Tells where the data comes from and under which license, once the
repository is public.

```jsonc
"provenance": {
  "source": "AOSP LatinIME via SimpleKeyboard 148",
  "license": "Apache-2.0",
  "files": ["res/xml/rowkeys_azerty1.xml", "..."],
  "note": "..."
}
```

---

## Rows

`rows` is an ordered list, from top to bottom. Each row has either `keys` or
`variants`.

```jsonc
{ "id": "r2", "keys": [ ... ] }
```

### Conditional rows

`when` shows the row only if the token is active:

```jsonc
{ "id": "cmd", "when": "platformMac", "keys": [ ... ] }
```

### Rows with variants

Takes the upstream `<switch>/<case>/<default>` structure. The engine keeps the **first
variant whose conditions are all true**, and `default` otherwise — hence from the most
specific to the least specific.

```jsonc
{
  "id": "bottom",
  "variants": [
    { "when": ["platformMac"], "keys": [ ... ] },
    { "default": true,         "keys": [ ... ] }
  ]
}
```

**Only one token exists: `platformMac`**, active when the application asks for it, in the
settings it loads a file with (for example, an application driving a Mac). Two rows use it,
generated from `rules.json`:

- the bottom row of the **letters**: `⌘` (`meta`) instead of `Ctrl` on a Mac — the only
  row whose keys depend on the platform;
- the bottom row of the **symbols**: `meta` on every platform, labelled `⌘` on a Mac,
  `⊞` elsewhere.

The two upstream preferences, `showNumberRow` and `showExtraChars`, are **not** Funcboard
settings: the digits row and the extra characters are **always shown**. The extraction
thus freezes the "both true" branch of each `<switch>`, and the layouts have no variant
for them any more.

When the upstream has no digits row, the converter adds one (`ADDED_DIGIT_ROWS`):
Persian and Urdu, in Persian digits `۱۲۳`, with the ASCII digit on a long press.
**Exceptions**: Thai, Lao and Armenian phonetic have none, on purpose — their top row
carries letters, as on their physical keyboards; their digits are under Shift and on the
symbols panel.

---

## Keys

A key carries **either** `c` (a character) **or** `key` (a special key). Never both.

| Field | Meaning |
|---|---|
| `c` | the character typed, as a **string** |
| `key` | the name of a special key (see below) |
| `more` | variants shown on a **long press** |
| `hint` | small character shown as a hint: what the long press gives on the spot (the variants popup, or the key it types). **Top right** on a character key, **top left** on a special key (`Esc` on Tab), with the other long presses of special keys (`nav`, input method switch on the space bar). Without `hint`, a key that has variants shows a small `…`: its long press stays discoverable |
| `nav` | sign shown **top left**: the long press **changes panel** — to the remaining panel (neither the current one nor the short press's). A text (`Ψ` to the symbols, `Fn` to the special panel) or the name of an icon (`res/drawable/ic_key_<name>.xml`) |
| `icon` | icon drawn instead of the label (`res/drawable/ic_key_<name>.xml`). Optional: special keys get theirs from their name (`KeyLabels`); the label stays the description for the screen reader |
| `label` | label shown, if different from `c` |
| `repeat` | `true` if holding the key repeats it |
| `shift` | the key **with Shift**, when it is not a plain capital (see below) |

### The key with Shift

By default, Shift turns the character into a capital: nothing to write. But in a script
without capitals (Devanagari, Bengali, Georgian, Thai, Lao, Urdu…), Shift gives **other
letters** — in Hindi, `ो` becomes `ओ`. The `shift` field says so, with the same syntax
as a variant:

```jsonc
{ "c": "ो", "shift": "ओ" }                              // short form
{ "c": "ौ", "shift": { "c": "औ", "more": ["…"] } }       // with its own variants
```

With Shift, the key shows and types the declared key, and its long press offers **its**
variants. The converter only writes `shift` where the upstream Shift layer differs from
a plain capital.

Exception to the capitals: **everyday Georgian** (mkhedruli) stays as it is. Since
Unicode 11, its "capital" is the mtavruli alphabet, kept for titles.

### Icons and words of the special keys

Special keys are not shown with Unicode characters (drawn by the phone's font: mixed
styles, off-centre glyphs) but with **Material Symbols Rounded icons** (Google,
Apache 2.0), weight 300, at the size of the letters. They are tied to the **name** of
the key (`shift`, `enter`, `left`…), in the engine: no layout has to declare them.

Keys showing words (`Esc`, `Ins`, `Del`, `Ctrl`) are written **in English** in the data;
the engine translates them **according to the language of the layout**, where physical
keyboards do: French (`Echap`, `Inser`, `Suppr`), German (`Einfg`, `Entf`, `Strg`),
Spanish (`Supr`), Italian (`Canc`).

### No width in the data

A file says **which** keys exist, never **what size** they are: size is a matter of
rendering, and part of it depends on a user setting. The loader **refuses** a `w`
field.

The engine decides (`KeyWidths.kt`, `funcboard` module), from the role of the key. The
unit is the width of a character key:

| key | width |
|---|---|
| character, and any special key not listed | 1 |
| `enter` | 2 |
| `shift`, `backspace` | **fills** the free room of its row, settable minimum (1.3 by default) |
| `space` | **fills** the free room of its row, minimum 3 |

The computation is done **row by row**: a row imposes nothing on the others. The
reference is the widest row **without** a filling key (10 for the usual layouts):

- a row with filling keys that fits in the reference: those keys take the rest (AZERTY:
  Shift and backspace at 1.5);
- a row wider than the reference, minimums included, **shrinks alone** (QWERTY:
  1.3 + 8 + 1.3 = 10.6 brought back to 10, its letters are 0.94);
- a shorter row without a filling key (2nd QWERTY row) keeps the unit and is
  **centred**, without being stretched.

Character keys may thus differ slightly from one row to another: that is wanted.

In a **panel**, every key is worth 1: it is a regular grid.

### Why `c` is a string and not an integer

The engine takes its **code points**, not `char`s: a 16-bit `char` would cut everything
outside the basic multilingual plane. The string thus allows characters outside the BMP,
while staying readable in a `diff` — which matters for generated, versioned data.

A string may also carry **several characters**: Devanagari conjunct (`क्ष` =
ka + virama + ssa), vowel + chandrabindu (`अँ`), Arabic lam-alef (`لا`). The engine sends
them all, in order. Ctrl and Alt only apply to a key of a single character.

### The insertion point of the variants

Upstream, `moreKeys` contains a `%` marking where the extra characters go. Example for
`a` in French: `à,â,%,æ,á,…`.

**Here, the `%` is already resolved**: each row variant contains the final list. The
converter must do this resolution, not leave it to run time.

### Special keys

| `key` | Protocol sentinel |
|---|---|
| `shift`, `page`, `panel`, `symbols`, `letters` | — (state local to the keyboard) |
| `backspace` | `BACKSPACE` (-1) |
| `tab` | `TAB` (-2) |
| `enter` | `ENTER` (-3) |
| `left`, `right`, `up`, `down` | `LEFT` … `DOWN` (-4 to -7) |
| `esc` | `ESC` (-8) |
| `insert`, `delete` | `INSERT` (-9), `DELETE` (-10) |
| `home`, `end`, `pageUp`, `pageDown` | -11 to -14 |
| `f1` … `f12` | -20 to -31 |
| `ctrl`, `alt`, `meta` | — (modifiers: the keyboard's `KeyModifiers` flags, which the host turns into its own) |

`shift`, `page`, `panel`, `symbols` and `letters` never reach the server: they change
what the keyboard shows. **One name and one label per destination**:

- `panel` (`•••`): to the special panel; **long press**: the symbols panel;
- `symbols` (`#+=`): to the symbols panel;
- `letters` (`⌨`): to the letters, bottom left of both panels;
- `page` (`1/2`): the page toggle of the symbols panel. It **stays on** until the next
  press, and takes the width of Shift.

`ctrl`, `alt` and `meta` are not keys either — they arm a flag that goes with the
**next** key. **Long press** on one of them: it leaves **alone**, with those already
armed (code 0 of `KeyboardCommand`) — Alt for the menu bar, `⊞` for the Start menu,
Super for the GNOME activities.

### The symbols panel

One `symbols-<locale>.json` file per locale, of `kind` `symbols`, made by the converter
from the SimpleKeyboard symbols layer. A layout names its own with a root field
`"symbols": "symbols-fr"`.

Page 2 is carried by the `shift` field of each key. On this panel, Shift **never**
capitalises (`π` stays `π`): it only turns the page. Widths follow the rules of a
layout, not the uniform grid of a panel.

---

## Planned but not used yet

- **Orientation and size variants** (`land`, `sw600dp`): the upstream provides them and
  they are kept at extraction, but v1 only handles portrait.
- **Layers** beyond the base and the symbols (typography, Greek/mathematics).
