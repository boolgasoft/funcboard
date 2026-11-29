"""
Key test: the full chain (frozen upstream, Funcboard rules, adjustments)
must reproduce the hand-written azerty-fr (tests/expected/layout-azerty-fr.json).

Run from sources/funcboard/tools/layout-converter, with FUNCBOARD_UPSTREAM set (see convert.py):
    python -m unittest discover -s tests -v
"""

import json
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))

import convert  # noqa: E402


def _normalize_key(key):
    """What matters for rendering: without the comments, width 1 implicit."""
    out = {k: v for k, v in key.items() if not k.startswith("_")}
    if "more" in out:
        out["more"] = [m if isinstance(m, str) else _normalize_key(m) for m in out["more"]]
    return out


def _keys(row):
    """Every key of a row; a conditional row (variants) gives the keys of all of them."""
    if "keys" in row:
        return row["keys"]
    return [k for variant in row["variants"] for k in variant["keys"]]


def _normalize(document):
    """One entry per row, and one per variant of a conditional row."""
    out = []
    for row in document["rows"]:
        if "keys" in row:
            out.append({"id": row["id"], "keys": [_normalize_key(k) for k in _keys(row)]})
            continue
        for variant in row["variants"]:
            condition = "default" if variant.get("default") else "+".join(variant["when"])
            out.append({"id": row["id"] + "|" + condition,
                        "keys": [_normalize_key(k) for k in variant["keys"]]})
    return out


def _differences(expected, actual):
    lines = []
    for e_row, a_row in zip(expected, actual):
        if e_row == a_row:
            continue
        lines.append("row %s:" % e_row["id"])
        e_keys, a_keys = e_row["keys"], a_row["keys"]
        for idx in range(max(len(e_keys), len(a_keys))):
            e_key = e_keys[idx] if idx < len(e_keys) else None
            a_key = a_keys[idx] if idx < len(a_keys) else None
            if e_key != a_key:
                lines.append("  expected: %s" % json.dumps(e_key, ensure_ascii=False))
                lines.append("  actual:   %s" % json.dumps(a_key, ensure_ascii=False))
    if len(expected) != len(actual):
        lines.append("number of rows: expected %d, actual %d" % (len(expected), len(actual)))
    return "\n".join(lines)


class ConverterTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.texts = convert.TextsTable(convert.SK_TEXTS)
        cls.rules = convert.load_rules()

    def _convert(self, layout_id):
        layout = next(l for l in convert.LAYOUTS if l["id"] == layout_id)
        warnings = []
        document = convert.convert(layout, self.texts, self.rules, warnings)
        return document, warnings

    def test_azerty_fr_matches_hand_written_reference(self):
        with open(os.path.join(HERE, "expected", "layout-azerty-fr.json"), encoding="utf-8") as f:
            expected = _normalize(json.load(f))
        document, _ = self._convert("azerty-fr")
        # Round trip through the real serialization: the written file is what counts.
        actual = _normalize(json.loads(convert.dump(document)))
        self.assertTrue(expected == actual, "\n" + _differences(expected, actual))

    def test_every_layout_converts_without_any_width(self):
        # Widths are decided by the app's engine, never by the data: no generated
        # key may carry "w".
        for layout in convert.LAYOUTS:
            with self.subTest(layout=layout["id"]):
                document, warnings = self._convert(layout["id"])
                self.assertEqual([], warnings)
                written = json.loads(convert.dump(document))
                keys = [k for row in written["rows"] for k in _keys(row)]
                self.assertEqual([], [k for k in keys if "w" in k])

    def test_currency_on_e_follows_country(self):
        expected = {"azerty-fr": "€", "qwertz-de": "€", "qwerty-en_GB": "£", "qwerty-en_US": "$"}
        for layout_id, currency in expected.items():
            with self.subTest(layout=layout_id):
                document, _ = self._convert(layout_id)
                e_key = next(k for row in document["rows"] for k in _keys(row)
                             if k.get("c") == "e")
                self.assertEqual(currency, e_key["hint"])
                self.assertIn(currency, e_key["more"])

    def test_punctuation_key_sits_just_before_backspace(self):
        # The character is the LOCAL period (keyspec_period): '.' in Latin, danda in Hindi.
        for layout in convert.LAYOUTS:
            with self.subTest(layout=layout["id"]):
                document, _ = self._convert(layout["id"])
                table = self.texts.table_for(layout["skLocale"])
                period = self.texts.get("keyspec_period", table)
                row = next(r for r in document["rows"]
                           if any(k.get("key") == "backspace" for k in _keys(r)))
                chars = [k.get("c") or k.get("key") for k in _keys(row)]
                self.assertEqual(period, chars[chars.index("backspace") - 1])

    def test_shift_layer_only_where_it_is_not_plain_uppercase(self):
        def shifted_keys(layout_id):
            document, _ = self._convert(layout_id)
            written = json.loads(convert.dump(document))
            return [k for row in written["rows"] for k in _keys(row) if "shift" in k]
        # Latin: Shift = uppercase, nothing to write.
        for layout_id in ("azerty-fr", "qwerty-en_US", "qwertz-de"):
            with self.subTest(layout=layout_id):
                self.assertEqual([], shifted_keys(layout_id))
        # Hindi: the Shift layer carries other letters (o -> long O).
        hindi = shifted_keys("hindi-hi")
        self.assertGreater(len(hindi), 20)
        pairs = {k["c"]: (k["shift"] if isinstance(k["shift"], str) else k["shift"]["c"])
                 for k in hindi}
        self.assertEqual("ओ", pairs.get("ो"))

    def test_punctuation_hint_never_duplicates_an_upstream_hint(self):
        expected = {"azerty-fr": "?", "qwerty-en_US": ",", "qwerty-en_GB": ",", "qwertz-de": ","}
        for layout_id, hint in expected.items():
            with self.subTest(layout=layout_id):
                document, _ = self._convert(layout_id)
                keys = [k for row in document["rows"] for k in _keys(row)]
                period = next(k for k in keys if k.get("c") == ".")
                self.assertEqual(hint, period["hint"])
                others = [k.get("hint") for k in keys if k is not period]
                self.assertNotIn(period["hint"], others)

    def test_symbols_panel(self):
        def symbols(loc):
            warnings = []
            doc = json.loads(convert.dump(convert.convert_symbols(
                loc, self.texts, self.rules, warnings)))
            self.assertEqual([], warnings)
            return doc
        fr = symbols("fr")
        self.assertEqual(5, len(fr["rows"]))
        page1 = [k.get("c") for row in fr["rows"] for k in _keys(row)]
        page2 = [(k["shift"] if isinstance(k.get("shift"), str) else k.get("shift", {}).get("c"))
                 for row in fr["rows"] for k in _keys(row)]
        for char in "@#€%&-+()*\"':;!?,_/.":
            self.assertIn(char, page1)
        for char in "~`|{}[]<>=^\\":
            self.assertIn(char, page1 + page2)
        self.assertIn("page", [k.get("key") for k in fr["rows"][2]["keys"]])
        # Localized: right-to-left digits and parentheses in Arabic.
        ar = symbols("ar")
        self.assertEqual("١", ar["rows"][0]["keys"][0]["c"])
        self.assertEqual(")", ar["rows"][1]["keys"][7]["c"])

    def test_meta_follows_the_platform(self):
        # Letters: Command in place of Ctrl on a Mac, nothing else changes. Symbols:
        # Meta everywhere, labelled by platform.
        def bottom(document):
            row = json.loads(convert.dump(document))["rows"][-1]
            return {("mac" if v.get("when") == ["platformMac"] else "pc"):
                    [(k.get("key"), k.get("label")) for k in v["keys"]]
                    for v in row["variants"]}
        letters = bottom(self._convert("azerty-fr")[0])
        self.assertIn(("ctrl", "Ctrl"), letters["pc"])
        self.assertNotIn("meta", [k for k, _ in letters["pc"]])
        self.assertEqual([k if k != "ctrl" else "meta" for k, _ in letters["pc"]],
                         [k for k, _ in letters["mac"]])
        self.assertIn(("meta", "⌘"), letters["mac"])
        symbols = bottom(convert.convert_symbols("fr", self.texts, self.rules, []))
        self.assertIn(("meta", "⊞"), symbols["pc"])
        self.assertIn(("meta", "⌘"), symbols["mac"])
        self.assertIn(("ctrl", "Ctrl"), symbols["mac"])

    def test_digit_hints_come_from_the_upstream_shifted_row(self):
        def digit_hints(layout_id):
            document, _ = self._convert(layout_id)
            digits = document["rows"][0]["keys"]
            return "".join(k.get("hint", "?") for k in digits), digits
        self.assertEqual("!@#€%^&*()", digit_hints("azerty-fr")[0])
        self.assertEqual("!@#£%^&*()", digit_hints("qwerty-en_GB")[0])
        self.assertEqual("!@#₹%^&*()", digit_hints("hindi-hi")[0])   # Devanagari digits
        hints, digits = digit_hints("arabic-ar")
        self.assertTrue(hints.endswith(")("))                      # right to left
        # The long press keeps the universal list after the hint's symbol.
        self.assertEqual(["@", "~"], digit_hints("azerty-fr")[1][1]["more"][:2])

    def test_texts_fall_back_to_default(self):
        fr = self.texts.table_for("fr")
        # morekeys_n is null in French: fallback to TEXTS_DEFAULT, which is empty.
        self.assertEqual("", self.texts.get("morekeys_n", fr))
        # en_US has no table of its own: fallback to the language.
        self.assertIs(self.texts.table_for("en"), self.texts.table_for("en_US"))


class ParsingTest(unittest.TestCase):

    def test_split_respects_escaped_commas(self):
        self.assertEqual(["\\,", "?", "!"], convert.split_key_specs("\\,,?,!"))

    def test_additional_more_keys_replace_markers_or_go_first(self):
        self.assertEqual(["a", "X", "b"],
                         convert.insert_additional_more_keys(["a", "%", "b"], ["X"]))
        self.assertEqual(["X", "a", "b"],
                         convert.insert_additional_more_keys(["a", "b"], ["X"]))

    def test_label_and_output(self):
        self.assertEqual(("x", "lbl"), convert.parse_key_spec("lbl|x"))
        self.assertEqual((",", ","), convert.parse_key_spec("\\,"))


if __name__ == "__main__":
    unittest.main()
