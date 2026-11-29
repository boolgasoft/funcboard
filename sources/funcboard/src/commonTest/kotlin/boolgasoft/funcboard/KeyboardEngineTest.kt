package boolgasoft.funcboard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The engine taken out of the Android view, played as scenarios written from the
 * Java code it came from.
 */
class KeyboardEngineTest {

    /** What the engine told the host, one line per call. */
    private class Recorder : OnKeyboardListener {
        val calls = ArrayList<String>()
        override fun onCharacter(codePoint: Int, modifiers: Int) {
            calls.add("char ${textOf(codePoint)} $modifiers")
        }
        override fun onSpecialKey(keyName: String, modifiers: Int) {
            calls.add("special $keyName $modifiers")
        }
        override fun onModifiersAlone(modifiers: Int) {
            calls.add("alone $modifiers")
        }
        override fun onModeKey(keyName: String) {
            calls.add("mode $keyName")
        }
    }

    private fun char(c: String, more: List<KeyDef>? = null, shifted: KeyDef? = null) =
        KeyDef(c, null, more, null, null, null, null, false, shifted)

    private fun special(name: String, repeat: Boolean = false, more: List<KeyDef>? = null,
                        nav: String? = null) =
        KeyDef(null, name, more, null, nav, null, null, repeat, null)

    private fun keyboard(kind: String = "layout", language: String = "fr") =
        KeyboardDef(kind, "test", "Test", listOf(listOf(char("a"))), 0f, null, language)

    private val mRecorder = Recorder()

    private fun engine(kind: String = "layout", language: String = "fr"): KeyboardEngine {
        val lEngine = KeyboardEngine()
        lEngine.setOnKeyboardListener(mRecorder)
        lEngine.setKeyboard(keyboard(kind, language))
        return lEngine
    }

    @Test
    fun aCharacterAlone() {
        val lEngine = engine()
        lEngine.press(char("a"), 1_000_000)
        assertEquals(listOf("char a 0"), mRecorder.calls)
    }

    @Test
    fun shiftOnceThenLocked() {
        val lEngine = engine()
        lEngine.press(special("shift"), 1_000_000)
        lEngine.press(char("a"), 1_001_000)
        lEngine.press(char("a"), 1_002_000)
        // two presses 300 ms apart: locked, capitals until the next press
        lEngine.press(special("shift"), 1_003_000)
        lEngine.press(special("shift"), 1_003_300)
        lEngine.press(char("b"), 1_004_000)
        lEngine.press(char("c"), 1_005_000)
        assertEquals(listOf("char A 0", "char a 0", "char B 0", "char C 0"), mRecorder.calls)
        assertEquals(ModifierState.Latch.LOCKED, lEngine.modifiers.shift())
    }

    @Test
    fun shiftOnASpecialKeyOnlyWhenArmedOnce() {
        val lEngine = engine()
        lEngine.press(special("shift"), 1_000_000)
        lEngine.press(special("tab"), 1_001_000)
        lEngine.modifiers.lockShift()
        lEngine.press(special("tab"), 1_002_000)
        assertEquals(listOf("special tab ${KeyModifiers.SHIFT}", "special tab 0"), mRecorder.calls)
    }

    @Test
    fun ctrlGoesWithOneCharacterOnly() {
        val lEngine = engine()
        lEngine.press(special("ctrl"), 1_000_000)
        lEngine.press(char("c"), 1_001_000)
        lEngine.press(char("c"), 1_002_000)
        // a key of several characters drops the modifiers, but consumes them
        lEngine.press(special("ctrl"), 1_003_000)
        lEngine.press(char("क्ष"), 1_004_000)
        lEngine.press(char("x"), 1_005_000)
        assertEquals(listOf("char c ${KeyModifiers.CTRL}", "char c 0",
            "char क 0", "char ् 0", "char ष 0", "char x 0"), mRecorder.calls)
    }

    @Test
    fun aRepeatingKeyKeepsItsModifiersForTheWholeBurst() {
        val lEngine = engine()
        val lRight = special("right", repeat = true)
        lEngine.press(special("ctrl"), 1_000_000)
        lEngine.emit(lRight)
        lEngine.emit(lRight)
        lEngine.emit(lRight)
        assertTrue(lEngine.modifiers.ctrl())
        lEngine.repeatEnd()
        assertFalse(lEngine.modifiers.ctrl())
        lEngine.emit(lRight)
        lEngine.repeatEnd()
        val lCtrl = KeyModifiers.CTRL
        assertEquals(listOf("special right $lCtrl", "special right $lCtrl", "special right $lCtrl",
            "special right 0"), mRecorder.calls)
    }

    @Test
    fun longPressOnModifiers() {
        val lEngine = engine()
        assertSame(KeyboardEngine.LongPress.Handled, lEngine.longPress(special("shift")))
        assertEquals(ModifierState.Latch.LOCKED, lEngine.modifiers.shift())
        lEngine.press(special("ctrl"), 1_000_000)
        assertSame(KeyboardEngine.LongPress.Handled, lEngine.longPress(special("alt")))
        assertFalse(lEngine.modifiers.ctrl())
        lEngine.longPress(special("meta"))
        assertEquals(listOf("alone ${KeyModifiers.CTRL or KeyModifiers.ALT}",
            "alone ${KeyModifiers.META}"), mRecorder.calls)
        // the Shift lock survives
        assertEquals(ModifierState.Latch.LOCKED, lEngine.modifiers.shift())
    }

    @Test
    fun longPressOnTheSpaceSwitchesTheInputMethod() {
        val lEngine = engine()
        val lSpace = special("space")
        assertSame(KeyboardEngine.LongPress.NotHandled, lEngine.longPress(lSpace))
        lEngine.setImeSwitch(true)
        assertSame(KeyboardEngine.LongPress.Handled, lEngine.longPress(lSpace))
        // not on the special panel
        lEngine.setKeyboard(keyboard("panel"))
        assertSame(KeyboardEngine.LongPress.NotHandled, lEngine.longPress(lSpace))
        assertEquals(listOf("special ${KeyboardEngine.IME_SWITCH} 0"), mRecorder.calls)
    }

    @Test
    fun navigationKeys() {
        val lEngine = engine()
        lEngine.press(special("symbols", nav = "Ω"), 1_000_000)
        lEngine.longPress(special("symbols", nav = "Ω"))
        lEngine.setKeyboard(keyboard("symbols"))
        lEngine.longPress(special("letters", nav = "Fn"))
        lEngine.setKeyboard(keyboard("panel"))
        lEngine.longPress(special("letters", nav = "Ω"))
        assertEquals(listOf("mode symbols", "mode panel", "mode panel", "mode symbols"),
            mRecorder.calls)
    }

    @Test
    fun variantsFollowShift() {
        val lEngine = engine(language = "tr")
        val lE = char("e", more = listOf(char("é"), char("è")))
        val lVariants = lEngine.longPress(lE)
        assertIs<KeyboardEngine.LongPress.ShowVariants>(lVariants)
        assertNull(lVariants.variantsCase)
        // with Shift: the same list, shown in capitals of the layout's language
        lEngine.press(special("shift"), 1_000_000)
        val lShifted = lEngine.longPress(lE)
        assertIs<KeyboardEngine.LongPress.ShowVariants>(lShifted)
        assertEquals("tr", lShifted.variantsCase)
        // a key declaring its Shift: the variants of that key, in no other case
        val lO = char("o", more = listOf(char("ò")), shifted = char("ओ", more = listOf(char("औ"))))
        val lDeclared = lEngine.longPress(lO)
        assertIs<KeyboardEngine.LongPress.ShowVariants>(lDeclared)
        assertNull(lDeclared.variantsCase)
        assertEquals("औ", lDeclared.keys.single().character)
        // no variants at all
        assertSame(KeyboardEngine.LongPress.NotHandled, lEngine.longPress(char("z")))
    }

    @Test
    fun aSingleSpecialVariantIsTypedDirectly() {
        val lEngine = engine()
        lEngine.press(special("ctrl"), 1_000_000)
        assertSame(KeyboardEngine.LongPress.Handled,
            lEngine.longPress(special("tab", more = listOf(special("esc")))))
        assertEquals(listOf("special esc ${KeyModifiers.CTRL}"), mRecorder.calls)
    }

    @Test
    fun capitalsFollowTheLayoutLanguage() {
        val lEngine = engine(language = "tr")
        lEngine.press(special("shift"), 1_000_000)
        lEngine.press(char("i"), 1_001_000)
        assertEquals(listOf("char İ 0"), mRecorder.calls)
    }

    @Test
    fun theSymbolsPanelHasNoCapitals() {
        val lEngine = engine(kind = "symbols")
        lEngine.press(special("page"), 1_000_000)
        lEngine.press(char("π"), 1_001_000)
        assertEquals(listOf("char π 0"), mRecorder.calls)
        assertEquals(ModifierState.Latch.LOCKED, lEngine.modifiers.shift())
        lEngine.press(special("page"), 1_002_000)
        assertEquals(ModifierState.Latch.OFF, lEngine.modifiers.shift())
    }

    @Test
    fun aKeyboardSwitchReleasesShiftButNotCtrl() {
        val lEngine = engine()
        lEngine.modifiers.lockShift()
        lEngine.press(special("ctrl"), 1_000_000)
        lEngine.setKeyboard(keyboard("panel"))
        assertEquals(ModifierState.Latch.OFF, lEngine.modifiers.shift())
        assertTrue(lEngine.modifiers.ctrl())
    }

    @Test
    fun modeKeys() {
        val lEngine = engine()
        lEngine.press(special("panel"), 1_000_000)
        lEngine.press(special("symbols"), 1_000_000)
        lEngine.press(special("letters"), 1_000_000)
        assertEquals(listOf("mode panel", "mode symbols", "mode letters"), mRecorder.calls)
    }

    @Test
    fun availability() {
        val lEngine = engine()
        val lA = char("a")
        assertTrue(lEngine.isAvailable(char("b"), false), "unknown: everything")
        lEngine.setAvailableCharacters(setOf('a'.code))
        assertTrue(lEngine.isAvailable(lA, false))
        assertFalse(lEngine.isAvailable(lA, true), "A is not typable")
        assertFalse(lEngine.isAvailable(char("b"), false))
        assertTrue(lEngine.isAvailable(special("tab"), false), "special keys always")
        // Ctrl armed: a latin letter is a shortcut, typable anyway; not another letter
        lEngine.press(special("ctrl"), 1_000_000)
        assertTrue(lEngine.isAvailable(char("b"), false))
        assertTrue(lEngine.isAvailable(lA, true))
        assertFalse(lEngine.isAvailable(char("é"), false))
        // every character of a key sending several
        lEngine.setAvailableCharacters(setOf('a'.code, 'b'.code))
        assertTrue(lEngine.isAvailable(char("ab"), false))
        assertFalse(lEngine.isAvailable(char("ac"), false))
    }

    @Test
    fun remainingPanel() {
        val lEngine = engine()
        assertEquals("panel", lEngine.remainingPanel("symbols"))
        assertEquals("symbols", lEngine.remainingPanel("panel"))
        lEngine.setKeyboard(keyboard("symbols"))
        assertEquals("panel", lEngine.remainingPanel("letters"))
        lEngine.setKeyboard(null)
        assertEquals("symbols", lEngine.remainingPanel("panel"))
    }
}
