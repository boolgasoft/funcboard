"""
Checks that every letter a language uses can be typed on its layouts.

For each layout of layouts-index.json, the letters of its locale come from CLDR
(cldr/exemplars.json, see fetch_cldr.py). A letter is reachable when it is on a key,
in a long-press variant, on the Shift layer, or on the locale's symbols panel. Capital
letters are checked too, computed the way the client computes them
(KeyDef.toUpperCase(), in the language of the layout).

Letters a layout deliberately does not offer are listed, with the reason, in
exemplar_exceptions.json. An exception that is no longer needed is reported, so the
list does not go stale.

This is a developer safeguard, not a user-facing flag: it catches letters lost by
the converter. Run it after regenerating the layouts, from sources/funcboard/tools/layout-converter:
    python check_exemplars.py
Exit code 1 when a letter is missing or an exception is stale.
"""

import json
import os
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
LAYOUTS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "funcboard-compose", "src",
                                        "commonMain", "composeResources", "files", "layouts"))
EXEMPLARS = os.path.join(HERE, "cldr", "exemplars.json")
EXCEPTIONS = os.path.join(HERE, "exemplar_exceptions.json")

# Locales not checked, with the reason.
SKIPPED = {
    "ko": "CLDR lists the 11,172 Hangul syllables; the layout types jamo, and the "
          "PC's IME composes the syllables",
}

# Languages whose dotted i has a dotted capital: i -> İ (and ı -> I, which upper()
# already does). Python's upper() ignores the language; Java's toUpperCase(Locale),
# which the client calls with the language of the layout, does not.
DOTTED_I_LANGUAGES = {"tr", "az"}

# Capitals of several characters, checked and kept: what Unicode gives, and what the
# client sends. ß -> SS is German spelling in capitals (STRASSE), and SS can be typed
# on any PC, where ẞ often cannot.
ACCEPTED_MULTI_CHAR_CAPITALS = {"ß", "ŉ", "ΐ", "ΰ", "և"}


def parse_unicode_set(text):
    """The items of a CLDR exemplar set: single characters and {multi-character} strings.

    Only the subset CLDR uses for main exemplar sets: no ranges, no escapes. Anything
    else is refused rather than misread.
    """
    if not (text.startswith("[") and text.endswith("]")):
        raise ValueError("not a set: " + text[:40])
    items = []
    body = text[1:-1]
    index = 0
    while index < len(body):
        char = body[index]
        if char.isspace():
            index += 1
        elif char == "{":
            end = body.index("}", index)
            items.append(body[index + 1:end])
            index = end + 1
        elif char in "\\-[]":
            raise ValueError("unsupported set syntax %r in %s" % (char, text[:40]))
        else:
            items.append(char)
            index += 1
    return items


def is_georgian_mkhedruli(text):
    """Same rule as KeyDef.isGeorgianMkhedruli(): no capitals in everyday Georgian."""
    return any("ა" <= char <= "ჿ" for char in text)


def upper_in(text, language):
    """Java's toUpperCase(Locale) for the cases that differ from Python's upper()."""
    if language in DOTTED_I_LANGUAGES:
        text = text.replace("i", "İ")
    return text.upper()


def client_upper(text, language):
    """What KeyDef.toUpperCase() makes of a character with no declared Shift key."""
    if is_georgian_mkhedruli(text):
        return text
    return upper_in(text, language)


def language_upper(char, language):
    """The capital a speaker expects, or None when the letter has no single capital."""
    upper = upper_in(char, language)
    if upper == char or len(upper) != 1 or is_georgian_mkhedruli(char):
        return None
    return upper


def _as_key(entry):
    """A variant or Shift entry is either a string or a key object."""
    return {"c": entry} if isinstance(entry, str) else entry


def _keys(document):
    """Every key of a document; a conditional row gives the keys of all its variants."""
    for row in document["rows"]:
        for variant in ([row] if "keys" in row else row["variants"]):
            yield from variant["keys"]


def reachable_strings(layout, symbols, language):
    """Every string the user can send with this layout and its symbols panel."""
    strings = set()

    def add_plain(key):
        key = _as_key(key)
        if "c" in key:
            strings.add(key["c"])
        for variant in key.get("more", []):
            add_plain(variant)
        if "shift" in key:
            add_plain(key["shift"])

    for key in _keys(layout):
        add_plain(key)
        # Shift on a letter key with no declared Shift key: the keyboard capitalises the
        # character and its variants.
        if "c" in key and "shift" not in key:
            strings.add(client_upper(key["c"], language))
            for variant in key.get("more", []):
                variant = _as_key(variant)
                if "shift" in variant:
                    add_plain(variant["shift"])
                elif "c" in variant:
                    strings.add(client_upper(variant["c"], language))

    # Symbols panel: Shift only turns the page, the "shift" entries are its page 2.
    if symbols is not None:
        for key in _keys(symbols):
            add_plain(key)
    return strings


def is_reachable(text, strings, codepoints):
    """Typed as one key, or character by character (precomposed, then decomposed)."""
    text = unicodedata.normalize("NFC", text)
    if text in strings:
        return True
    if all(char in codepoints for char in text):
        return True
    return all(char in codepoints for char in unicodedata.normalize("NFD", text))


def multi_char_capitals(layout, language):
    """Single characters the client capitalises into several, not yet accepted."""
    found = set()
    for key in _keys(layout):
        if "c" not in key or "shift" in key:
            continue
        for text in [key["c"]] + [_as_key(v).get("c") for v in key.get("more", [])
                                  if "shift" not in _as_key(v)]:
            if text and len(text) == 1 and text not in ACCEPTED_MULTI_CHAR_CAPITALS                     and len(client_upper(text, language)) > 1:
                found.add("%s -> %s" % (text, client_upper(text, language)))
    return sorted(found)


def check_layout(layout, symbols, exemplars, language):
    strings = {unicodedata.normalize("NFC", s)
               for s in reachable_strings(layout, symbols, language)}
    codepoints = {char for s in strings for char in s}

    missing_lower = []
    missing_upper = []
    for item in exemplars:
        if not is_reachable(item, strings, codepoints):
            missing_lower.append(item)
        for char in unicodedata.normalize("NFC", item):
            upper = language_upper(char, language)
            if upper and not is_reachable(upper, strings, codepoints) \
                    and upper not in missing_upper:
                missing_upper.append(upper)
    return missing_lower, missing_upper, strings, codepoints


def load(name):
    with open(os.path.join(LAYOUTS, name + ".json"), encoding="utf-8") as source:
        return json.load(source)


def main():
    with open(os.path.join(LAYOUTS, "layouts-index.json"), encoding="utf-8") as index:
        entries = json.load(index)
    with open(EXEMPLARS, encoding="utf-8") as source:
        cldr = json.load(source)
    with open(EXCEPTIONS, encoding="utf-8") as source:
        exceptions = {k: v for k, v in json.load(source).items() if not k.startswith("_")}

    failures = 0
    for entry in sorted(entries, key=lambda e: e["id"]):
        layout_id, locale = entry["id"], entry["locale"]
        if locale in SKIPPED:
            print("SKIP  %-34s %s" % (layout_id, SKIPPED[locale]))
            continue
        if locale not in cldr["locales"]:
            print("SKIP  %-34s no CLDR data for %s" % (layout_id, locale))
            continue

        layout = load(layout_id)
        symbols = load(layout["symbols"]) if "symbols" in layout else None
        exemplars = parse_unicode_set(cldr["locales"][locale]["main"])
        language = locale.split("_")[0]
        missing_lower, missing_upper, strings, codepoints = check_layout(
            layout, symbols, exemplars, language)

        excepted = exceptions.get(layout_id, {})
        missing_lower = [c for c in missing_lower if c not in excepted]
        missing_upper = [c for c in missing_upper if c not in excepted]
        stale = [c for c in excepted if is_reachable(c, strings, codepoints)]

        status = "OK  " if not (missing_lower or missing_upper or stale) else "FAIL"
        line = "%s  %-34s %3d letters" % (status, layout_id, len(exemplars))
        if excepted:
            line += ", %d excepted" % len(excepted)
        if missing_lower:
            line += "  missing: " + " ".join(missing_lower)
        if missing_upper:
            line += "  missing capitals: " + " ".join(missing_upper)
        if stale:
            line += "  stale exceptions (now reachable): " + " ".join(stale)
        print(line)
        for warning in multi_char_capitals(layout, language):
            print("      %-34s Shift gives several characters: %s" % ("", warning))
        if status == "FAIL":
            failures += 1

    unknown = sorted(set(exceptions) - {e["id"] for e in entries})
    for layout_id in unknown:
        print("FAIL  %-34s exceptions for a layout that does not exist" % layout_id)
    failures += len(unknown)

    print("\n%d failure(s), source: %s" % (failures, cldr["source"]))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
