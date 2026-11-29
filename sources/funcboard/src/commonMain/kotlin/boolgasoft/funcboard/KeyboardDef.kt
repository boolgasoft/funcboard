package boolgasoft.funcboard

import kotlin.jvm.JvmField

/**
 * A layout or a panel, resolved for a given set of settings.
 *
 * The object holds no variants any more: [KeyboardLoader] has settled them. The rendering
 * engine thus only has a list of rows to draw, and does not know whether they come from a
 * layout or a panel.
 */
class KeyboardDef(
    /** "layout", "panel" or "symbols". */
    @JvmField val kind: String,
    @JvmField val id: String,
    @JvmField val label: String,
    rows: List<List<KeyDef>>?,
    /**
     * Wished row height, in dp, or 0 to let the view decide.
     *
     * A panel has more rows than a keyboard and is not typed on in bursts: it is better off
     * with lower rows, otherwise it eats half the screen at the expense of the touchpad.
     */
    @JvmField val rowHeightDp: Float,
    /** For a layout: the name of the symbols panel of its locale, or null. */
    @JvmField val symbols: String?,
    /** The language of the layout, which decides its capitals; "" if none. */
    @JvmField val language: String,
) {

    /** Rows to show, from top to bottom. */
    @JvmField
    val rows: List<List<KeyDef>> = rows ?: ArrayList()

    /**
     * The language Shift capitalises in ("" for the root rules), or null when Shift does
     * not capitalise: on the symbols panel, Shift only turns the page, and a symbol has no
     * capital.
     */
    fun shiftCase(): String? = if (kind == "symbols") null else language

    fun rowCount(): Int = rows.size
}
