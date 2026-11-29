package boolgasoft.funcboard

import kotlin.jvm.JvmField
import kotlin.jvm.JvmStatic

/**
 * A key, as a layout file describes it.
 *
 * A key carries EITHER a character ([character]) OR a special key ([special]), never both.
 * See sources/funcboard/tools/FORMAT.md.
 */
class KeyDef(
    /** The character typed, or null for a special key. */
    @JvmField val character: String?,
    /** The name of the special key, or null for a character. */
    @JvmField val special: String?,
    more: List<KeyDef>?,
    /** Small character shown as a hint, or null. */
    @JvmField val hint: String?,
    /**
     * Sign drawn in the top LEFT corner when the long press changes panel (towards the
     * symbols), or null. The top right corner (hint) is for what the long press gives on
     * the spot: the variants popup, or the key it types.
     */
    @JvmField val nav: String?,
    /**
     * Name of a drawn icon (FUNCBOARD_ICONS in :funcboard-compose) shown instead of the
     * label, or null. Unicode pictograms are drawn by the phone's font: mixed styles, uneven
     * weights, off-centre glyphs. The label stays as a fallback.
     */
    @JvmField val icon: String?,
    /** Label shown, if different from the character. */
    @JvmField val label: String?,
    /** True if holding the key repeats it. */
    @JvmField val repeat: Boolean,
    /**
     * The key as it becomes with Shift, or null for a plain capital.
     *
     * In a script without capitals (Devanagari, Georgian, Thai...), Shift does not change
     * the case: it gives ANOTHER letter (in Hindi, o becomes long O). The file then says so,
     * with its own variants and hint.
     */
    @JvmField val shifted: KeyDef?,
) {

    /**
     * Variants offered on a long press. Never null, maybe empty.
     *
     * They are keys of their own, not mere characters: the long press on Tab offers Esc,
     * which is a key. In the file, a variant is thus written short ("a") or long
     * ({"key": "esc"}).
     */
    @JvmField
    val more: List<KeyDef> = more ?: emptyList()

    constructor(character: String?, special: String?, more: List<KeyDef>?, hint: String?,
                label: String?, repeat: Boolean, shifted: KeyDef?)
            : this(character, special, more, hint, null, null, label, repeat, shifted)

    val isSpecial: Boolean
        get() = special != null

    fun hasMore(): Boolean = more.isNotEmpty()

    /** What to write on the key. */
    fun displayLabel(): String? {
        if (label != null) {
            // The upstream writes some marks on a space (Thai " ั"): same circle.
            if (label.length > 1 && Unicode.isWhitespace(label[0].code)) {
                val lRest = label.substring(1)
                val lCircled = onDottedCircle(lRest)
                if (lCircled != lRest) {
                    return lCircled
                }
            }
            return label
        }
        if (character != null) {
            return onDottedCircle(character)
        }
        return special
    }

    /**
     * All the code points of the character, in order.
     *
     * Code points and not chars: a char is 16 bits and would cut everything outside the
     * basic multilingual plane.
     *
     * A key may type several characters: Devanagari conjuncts (ksha = ka + virama + ssa),
     * vowel + chandrabindu, Arabic lam-alef... They must all be sent, otherwise only the
     * first one arrives. Empty for a special key.
     */
    fun codePoints(): IntArray {
        if (character.isNullOrEmpty()) {
            return IntArray(0)
        }
        return codePointsOf(character)
    }

    /**
     * The key with Shift, depending on the keyboard: the one the file declares if there is
     * one; else the capital if the keyboard makes capitals (letters), the key itself
     * otherwise (symbols panel, where Shift only turns the page: pi stays pi).
     *
     * @param case the language of the capitals (KeyboardDef.shiftCase()), "" for the root
     *             rules, or null when Shift does not capitalise
     */
    fun withShift(case: String?): KeyDef {
        if (shifted != null) {
            return shifted
        }
        return if (case != null) toUpperCase(case) else this
    }

    /**
     * The key with Shift: the one the file declares if there is one, else the same key,
     * its character in capitals. Returns this if there is nothing to do.
     *
     * The capital depends on the language of the LAYOUT, not of the phone: on a Turkish
     * layout, i gives İ even on a phone set to English.
     */
    fun toUpperCase(case: String): KeyDef {
        if (shifted != null) {
            return shifted
        }
        if (character == null || isGeorgianMkhedruli(character)) {
            return this
        }
        val lUpper = Unicode.upperCase(character, case)
        if (lUpper == character) {
            return this
        }
        return KeyDef(lUpper, null, more, hint, null, repeat, null)
    }

    companion object {
        /** The dotted circle a combining mark is shown on, as in Unicode charts. */
        const val DOTTED_CIRCLE = "◌"

        /** Shortcut for a variant written as a plain character. */
        @JvmStatic
        fun ofCharacter(character: String): KeyDef =
            KeyDef(character, null, null, null, null, false, null)

        /**
         * A text starting with a combining mark, shown on a dotted circle: alone, a Lao,
         * Thai or Arabic mark is a tiny floating sign. Android already draws the circle
         * under an orphan Indic or Khmer mark, and draws no second one once ours is there.
         * Display only: what is sent comes from codePoints(), never from the label.
         */
        @JvmStatic
        fun onDottedCircle(text: String?): String? {
            if (text.isNullOrEmpty()) {
                return text
            }
            return if (Unicode.isMark(codePointAt(text, 0))) DOTTED_CIRCLE + text else text
        }

        /**
         * Everyday Georgian (mkhedruli, U+10D0-U+10FF) has no capitals in use: since
         * Unicode 11, uppercase() turns it into mtavruli, an alphabet of capitals kept for
         * titles. A Georgian pressing Shift expects the distinct letters of the layout, not
         * capitals. Same rule in the converter.
         */
        private fun isGeorgianMkhedruli(text: String): Boolean =
            text.any { it in 'ა'..'ჿ' }
    }
}
