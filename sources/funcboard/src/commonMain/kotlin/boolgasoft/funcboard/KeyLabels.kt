package boolgasoft.funcboard

import kotlin.jvm.JvmStatic

/**
 * What a special key shows: a drawn icon, or a word in the language of the LAYOUT.
 *
 * Both are tied to the key's name, not written in the layout files: every "shift" or
 * "enter" key of the 104 layouts gets its icon without regenerating them, and a layout
 * may still force its own with "icon".
 *
 * Words follow physical keyboards: English almost everywhere (Arabic, Indian, Russian,
 * Chinese, Portuguese, Dutch keyboards all print Esc, Ins, Del, Ctrl), translated only
 * where keyboards traditionally are (French, German, Spanish, Italian). The language is
 * the layout's, as on a physical keyboard: AZERTY prints Suppr because it is French,
 * not because its owner is.
 */
object KeyLabels {

    /** Icon (FUNCBOARD_ICONS in :funcboard-compose) of each special key that has one. */
    private val ICONS = mapOf(
        "shift" to "shift",
        "backspace" to "backspace",
        "enter" to "enter",
        "tab" to "tab",
        "left" to "left",
        "right" to "right",
        "up" to "up",
        "down" to "down",
        "home" to "home",
        "end" to "end",
        "pageUp" to "page_up",
        "pageDown" to "page_down",
    )

    /** Icon shown by Shift when it is locked (Caps Lock). */
    const val SHIFT_LOCK_ICON = "shift_lock"

    /** English label -> translations, by language. */
    private val WORDS = mapOf(
        "Esc" to mapOf("fr" to "Echap"),
        "Ins" to mapOf("fr" to "Inser", "de" to "Einfg"),
        "Del" to mapOf("fr" to "Suppr", "de" to "Entf", "es" to "Supr", "it" to "Canc"),
        "Ctrl" to mapOf("de" to "Strg"),
    )

    /** True for a key shown blank: the space bar, recognised by its size alone. */
    @JvmStatic
    fun isBlank(key: KeyDef): Boolean = key.special == "space" && key.icon == null

    /**
     * The icon of a key: the one its file declares, else the one of its name. Meta has
     * two: Command on a Mac (label ⌘), the Windows key elsewhere (⊞, Super on Linux).
     */
    @JvmStatic
    fun iconOf(key: KeyDef): String? {
        if (key.icon != null) {
            return key.icon
        }
        if (!key.isSpecial) {
            return null
        }
        if (key.special == "meta") {
            return if (key.label == "⌘") "meta_mac" else "meta_windows"
        }
        return ICONS[key.special]
    }

    /** A key word (label or hint) in the given language, or the text as it is. */
    @JvmStatic
    fun translate(text: String?, language: String?): String? {
        if (text == null || language == null) {
            return text
        }
        return WORDS[text]?.get(language) ?: text
    }
}
