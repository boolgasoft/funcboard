package boolgasoft.funcboard

/**
 * What the keyboard tells the host.
 *
 * The modifiers are resolved by the keyboard and go with the key: Shift is already applied
 * to the character, Ctrl, Alt and Meta are attached as they are, as [KeyModifiers] flags.
 * The host thus has no state to keep.
 */
interface OnKeyboardListener {

    /**
     * A character key was pressed, capital already applied.
     *
     * @param codePoint Unicode code point, never a cut char
     */
    fun onCharacter(codePoint: Int, modifiers: Int)

    /**
     * A special key was pressed: "enter", "esc", "f5", "home"... and
     * [KeyboardEngine.IME_SWITCH].
     *
     * Shift, Ctrl, Alt and Meta never come here: they are states, not keys.
     */
    fun onSpecialKey(keyName: String, modifiers: Int)

    /**
     * Modifiers sent alone, with no key (long press on Ctrl, Alt or Meta): Alt for the
     * menu bar, Win for the Start menu, Super for the GNOME overview.
     */
    fun onModifiersAlone(modifiers: Int)

    /**
     * A key that changes what the keyboard SHOWS, one name per destination: "panel"
     * (special panel), "symbols" (symbols panel), "letters" (letters). It never reaches
     * the host's target.
     */
    fun onModeKey(keyName: String)
}
