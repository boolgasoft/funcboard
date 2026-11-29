package boolgasoft.funcboard

import kotlin.math.max

/**
 * The widths of the keys, decided by the engine and not by the data files.
 *
 * A layout file says WHICH keys exist; their size is a matter of rendering, and part of it
 * depends on a user setting. It has nothing to do in the data.
 *
 * The unit is the width of a character key. In a layout:
 *  - a character, and any special key not listed below, is worth 1;
 *  - Enter is worth 2;
 *  - Shift and backspace FILL the free room of their row, with a settable minimum
 *    (1.3 by default);
 *  - the space also fills the free room of its row, with a minimum of 3; but if it is the
 *    only filling key, beside other special keys (bottom row of the symbols), it stays at
 *    3 and those keys share the free room.
 *
 * The computation is done ROW BY ROW: a row imposes nothing on the others. The reference
 * unit is given by the widest row with no filling key (10 for the usual layouts: digits,
 * first row).
 *  - A filling row that fits in the reference: its filling keys take the rest (AZERTY:
 *    Shift and backspace at 1.5).
 *  - A row wider than the reference, minimums included, shrinks ALONE to fit (QWERTY:
 *    1.3 + 8 + 1.3 = 10.6, brought back to 10; its letters are 0.94).
 *  - A shorter row with no filling (second QWERTY row, 9 letters) stays at the unit and is
 *    centred: the usual half-key offset.
 * Character keys may thus differ slightly from one row to another; that is wanted, the
 * rows of a keyboard are not aligned anyway.
 *
 * In a panel, every key is worth 1: it is a regular grid.
 */
class KeyWidths(keyboard: KeyboardDef, minSideWidth: Float) {

    private val mWidths: Array<FloatArray>
    private val mReference: Float

    init {
        val lIsPanel = keyboard.kind == "panel"
        val lRowCount = keyboard.rowCount()

        // 1. Each key has its minimum; the filling rows are noted.
        val lNatural = FloatArray(lRowCount)
        val lHasFill = BooleanArray(lRowCount)
        mWidths = Array(lRowCount) { lIdx ->
            val lRow = keyboard.rows[lIdx]
            FloatArray(lRow.size) { lKey ->
                val lDef = lRow[lKey]
                val lWidth = if (lIsPanel) 1f else minimum(lDef, minSideWidth)
                lNatural[lIdx] += lWidth
                lHasFill[lIdx] = lHasFill[lIdx] or (!lIsPanel && fills(lDef))
                lWidth
            }
        }

        // 2. The reference: the widest row WITHOUT filling. Failing that (every row has
        //    some), the widest one.
        var lReference = 0f
        for (lIdx in 0 until lRowCount) {
            if (!lHasFill[lIdx]) {
                lReference = max(lReference, lNatural[lIdx])
            }
        }
        if (lReference == 0f) {
            for (lWidth in lNatural) {
                lReference = max(lReference, lWidth)
            }
        }
        mReference = max(1f, lReference)

        // 3. Row by row: fill if it fits, shrink alone if it is wider.
        for (lIdx in 0 until lRowCount) {
            val lRow = keyboard.rows[lIdx]
            val lRowWidths = mWidths[lIdx]
            if (lNatural[lIdx] > mReference) {
                val lScale = mReference / lNatural[lIdx]
                for (lKey in lRowWidths.indices) {
                    lRowWidths[lKey] *= lScale
                }
            } else if (lHasFill[lIdx] && spreadsBesideSpace(lRow)) {
                // A row whose only filling key is the space, beside other special keys
                // (symbols panel: keyboard, Meta, Ctrl, Alt): the space stays at its
                // minimum, the room left goes to those keys -- wider targets for keys
                // pressed alone, rather than an ever wider space bar.
                val lSpreadCount = lRow.count { spreads(it) }
                val lExtra = (mReference - lNatural[lIdx]) / lSpreadCount
                for (lKey in lRowWidths.indices) {
                    if (spreads(lRow[lKey])) {
                        lRowWidths[lKey] += lExtra
                    }
                }
            } else if (lHasFill[lIdx]) {
                val lFillCount = lRow.count { fills(it) }
                val lExtra = (mReference - lNatural[lIdx]) / lFillCount
                for (lKey in lRowWidths.indices) {
                    if (fills(lRow[lKey])) {
                        lRowWidths[lKey] += lExtra
                    }
                }
            }
            // Else: a short row with no filling, left as it is and centred.
        }
    }

    /**
     * Reference width, in units: the available width divided by this value gives the size
     * of a character key. No row is wider.
     */
    fun gridWidth(): Float = mReference

    fun width(row: Int, key: Int): Float = mWidths[row][key]

    fun rowWidth(row: Int): Float {
        var lTotal = 0f
        for (lWidth in mWidths[row]) {
            lTotal += lWidth
        }
        return lTotal
    }

    companion object {
        /** Default minimum of Shift and backspace: 30 % more than a key. */
        const val DEFAULT_MIN_SIDE_WIDTH = 1.3f

        private const val MIN_SPACE_WIDTH = 3f
        private const val ENTER_WIDTH = 2f

        /** A special key that takes the room the space leaves: not Enter, not a filling key. */
        private fun spreads(key: KeyDef): Boolean =
            key.special != null && key.special != "enter" && !fills(key)

        /** True if the space is the row's only filling key and other keys can take the room. */
        private fun spreadsBesideSpace(row: List<KeyDef>): Boolean {
            var lSpace = false
            var lOtherFill = false
            var lSpreads = false
            for (lDef in row) {
                if (lDef.special == "space") {
                    lSpace = true
                } else if (fills(lDef)) {
                    lOtherFill = true
                } else if (spreads(lDef)) {
                    lSpreads = true
                }
            }
            return lSpace && !lOtherFill && lSpreads
        }

        private fun fills(key: KeyDef): Boolean = when (key.special) {
            "shift", "backspace", "space", "page" -> true
            else -> false
        }

        private fun minimum(key: KeyDef, minSideWidth: Float): Float = when (key.special) {
            null -> 1f
            "shift", "page", "backspace" -> minSideWidth
            "space" -> MIN_SPACE_WIDTH
            "enter" -> ENTER_WIDTH
            else -> 1f
        }
    }
}
