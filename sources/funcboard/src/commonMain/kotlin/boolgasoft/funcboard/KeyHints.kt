package boolgasoft.funcboard

import kotlin.jvm.JvmStatic

/**
 * Hints computed for keys that have variants but no hint of their own (most keys of the
 * symbols panel, which used to show a bare "..."): the top right corner then shows the
 * first variant of the popup that is
 *   - not easier to reach elsewhere in the keyboard: a main key (1 gesture), or a
 *     Shift / page 2 key or a shown hint (2 gestures) on any panel of the layout;
 *   - not out of the host's reach (for a remote keyboard: the characters the remote computer can type).
 * A hint is there to show a character that is hard to find; showing one already at hand
 * would waste it. Hints written by the upstream (the ! @ # of the digits row, as on a PC
 * keyboard) are kept as they are.
 */
object KeyHints {

    /** At most this many gestures away, a character does not deserve a hint. */
    private const val EASY = 2

    /** How many gestures each character takes, at best, on the given panels. */
    @JvmStatic
    fun reachCosts(panels: List<KeyboardDef?>): Map<String, Int> {
        val lCosts = HashMap<String, Int>()
        for (lPanel in panels) {
            if (lPanel == null) {
                continue
            }
            val lCase = lPanel.shiftCase()
            for (lRow in lPanel.rows) {
                for (lKey in lRow) {
                    if (lKey.isSpecial || lKey.character == null) {
                        continue
                    }
                    put(lCosts, lKey.character, 1)
                    // Shift: a capital on letters, page 2 on the symbols panel.
                    val lShifted = lKey.shifted
                        ?: if (lCase != null) lKey.toUpperCase(lCase) else null
                    if (lShifted?.character != null) {
                        put(lCosts, lShifted.character, 2)
                        if (lShifted.hint != null) {
                            put(lCosts, lShifted.hint, 2)
                        }
                    }
                    if (lKey.hint != null) {
                        put(lCosts, lKey.hint, 2)
                    }
                }
            }
        }
        return lCosts
    }

    private fun put(costs: MutableMap<String, Int>, character: String, cost: Int) {
        val lKnown = costs[character]
        if (lKnown == null || cost < lKnown) {
            costs[character] = cost
        }
    }

    /**
     * The computed hint of a key, or null: it has a hint of its own, no variants, or no
     * variant deserving one.
     *
     * @param available characters the host can type, or null when unknown (then only the
     *                  "easier elsewhere" part of the rule applies)
     */
    @JvmStatic
    fun hintFor(key: KeyDef, costs: Map<String, Int>?, available: Set<Int>?): String? {
        if (key.hint != null || key.more.isEmpty() || costs == null) {
            return null
        }
        for (lVariant in key.more) {
            val lCharacter = lVariant.character
            if (lVariant.isSpecial || lCharacter == null || lCharacter == key.character) {
                continue
            }
            val lCost = costs[lCharacter]
            if (lCost != null && lCost <= EASY) {
                continue
            }
            if (available != null && !typable(lCharacter, available)) {
                continue
            }
            return lCharacter
        }
        return null
    }

    private fun typable(text: String, available: Set<Int>): Boolean =
        codePointsOf(text).all { available.contains(it) }
}
