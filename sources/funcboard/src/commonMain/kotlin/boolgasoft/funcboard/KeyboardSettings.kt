package boolgasoft.funcboard

/**
 * The user's settings of the keyboard. The host fills them from its own preferences and
 * gives them to the view; the bounds and defaults below are the ones its settings screen
 * offers.
 */
data class KeyboardSettings(
    /** Height of the whole keyboard, as a share of the screen height, in %. */
    val heightPercent: Int = DEFAULT_HEIGHT_PERCENT,
    /** Delay before a held key opens its variants (or locks Shift), in ms. */
    val longPressDelayMs: Int = DEFAULT_LONG_PRESS_DELAY_MS,
    /** A short vibration when a key is touched; the host does the vibrating. */
    val vibration: Boolean = DEFAULT_VIBRATION,
) {
    companion object {
        const val MIN_HEIGHT_PERCENT = 20
        const val MAX_HEIGHT_PERCENT = 60
        /** Same height as UnexpectedKeyboard in portrait. */
        const val DEFAULT_HEIGHT_PERCENT = 35

        const val MIN_LONG_PRESS_DELAY_MS = 100
        const val MAX_LONG_PRESS_DELAY_MS = 2000
        /** SimpleKeyboard's. */
        const val DEFAULT_LONG_PRESS_DELAY_MS = 300

        const val DEFAULT_VIBRATION = true
    }
}
