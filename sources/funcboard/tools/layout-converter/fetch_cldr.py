"""
One-shot extraction of the CLDR exemplar characters used by check_exemplars.py.

For every locale of layouts-index.json, downloads the "characters" data of a pinned
CLDR release (cldr-json, resolved data) and keeps the main exemplar set: the letters
the language actually uses. The result, cldr/exemplars.json, is versioned: the check
then runs offline, and stays stable until someone decides to refresh it.

Run from sources/funcboard/tools/layout-converter:
    python fetch_cldr.py
"""

import json
import os
import sys
import urllib.error
import urllib.request

CLDR_VERSION = "48.2.3"
BASE_URL = ("https://raw.githubusercontent.com/unicode-org/cldr-json/%s/cldr-json/"
            "cldr-misc-full/main/%s/characters.json")

HERE = os.path.dirname(os.path.abspath(__file__))
LAYOUTS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "funcboard-compose", "src",
                                        "commonMain", "composeResources", "files", "layouts"))
OUTPUT = os.path.join(HERE, "cldr", "exemplars.json")

# Locales whose SimpleKeyboard code does not name the right CLDR locale.
# sr_ZZ is AOSP's Serbian in Latin script; plain "sr" is Cyrillic in CLDR. Tagalog is
# "fil" (Filipino) in CLDR. Talysh (tly) has no CLDR data at all.
CLDR_IDS = {
    "sr_ZZ": "sr-Latn",
    "tl": "fil",
}


def candidates(locale):
    """CLDR ids to try, most specific first: the region may have no data of its own."""
    if locale in CLDR_IDS:
        return [CLDR_IDS[locale]]
    cldr_id = locale.replace("_", "-")
    language = cldr_id.split("-")[0]
    return [cldr_id] if cldr_id == language else [cldr_id, language]


def fetch(cldr_id):
    try:
        with urllib.request.urlopen(BASE_URL % (CLDR_VERSION, cldr_id), timeout=30) as response:
            data = json.load(response)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise
    return data["main"][cldr_id]["characters"]["exemplarCharacters"]


def main():
    with open(os.path.join(LAYOUTS, "layouts-index.json"), encoding="utf-8") as index:
        locales = sorted({entry["locale"] for entry in json.load(index)})

    result = {}
    missing = []
    for locale in locales:
        for cldr_id in candidates(locale):
            exemplars = fetch(cldr_id)
            if exemplars is not None:
                result[locale] = {"cldr": cldr_id, "main": exemplars}
                print("%-8s <- %s" % (locale, cldr_id))
                break
        else:
            missing.append(locale)
            print("%-8s    not in CLDR" % locale)

    os.makedirs(os.path.dirname(OUTPUT), exist_ok=True)
    with open(OUTPUT, "w", encoding="utf-8", newline="\n") as out:
        json.dump({
            "source": "Unicode CLDR %s, cldr-json cldr-misc-full, exemplarCharacters"
                      % CLDR_VERSION,
            "license": "Unicode-3.0",
            "missing": missing,
            "locales": result,
        }, out, ensure_ascii=False, indent=1)
        out.write("\n")
    print("\n%d locales written to %s, %d not in CLDR" % (len(result), OUTPUT, len(missing)))


if __name__ == "__main__":
    sys.exit(main())
