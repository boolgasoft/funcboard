package boolgasoft.funcboard

import kotlin.jvm.JvmField

/**
 * What a press does on the keyboard, out of any view: the view draws the keys,
 * runs the timers and the variants popup, and asks the engine what a press, a long press
 * or a variant means. The engine holds the modifiers, the keyboard shown, and what the host
 * can type.
 */
class KeyboardEngine {

    /** The answer to a long press. */
    sealed class LongPress {
        /** Nothing to do: the view treats it as a plain press. */
        object NotHandled : LongPress()

        /** Done by the engine (Shift locked, modifier alone, panel, a single special variant...). */
        object Handled : LongPress()

        /** The view opens the variants popup on [keys], shown in capitals of [variantsCase] if not null. */
        class ShowVariants internal constructor(
            @JvmField val keys: List<KeyDef>,
            @JvmField val variantsCase: String?,
        ) : LongPress()
    }

    @JvmField
    val modifiers = ModifierState()

    private var mListener: OnKeyboardListener? = null
    private var mKeyboard: KeyboardDef? = null
    private var mImeSwitch = false

    /** What the host can type; null when unknown (then every key is available). */
    private var mAvailable: Set<Int>? = null

    /**
     * The modifiers of a burst of repeats (arrow or backspace held down), read once at
     * the first emission and kept until the finger leaves the key, or null. As on a
     * physical keyboard: Ctrl + right arrow held jumps word after word, Shift + arrow
     * held selects all the way -- before, every repeat consumed the armed modifiers and
     * only the first one carried them.
     */
    private var mBurstModifiers: ModifierState.Snapshot? = null

    fun setOnKeyboardListener(listener: OnKeyboardListener?) {
        mListener = listener
    }

    fun getKeyboard(): KeyboardDef? = mKeyboard

    /** The keyboard shown changes: Shift is released (a locked page 2 is no capital). */
    fun setKeyboard(keyboard: KeyboardDef?) {
        modifiers.clearShift()
        mKeyboard = keyboard
    }

    /**
     * The host's target has an input method with two modes (Korean: en / hangul): the long
     * press on the space bar switches them. Letters and symbols only, not the special panel.
     */
    fun setImeSwitch(enabled: Boolean) {
        mImeSwitch = enabled
    }

    fun hasImeSwitch(): Boolean {
        val lKeyboard = mKeyboard
        return mImeSwitch && lKeyboard != null && lKeyboard.kind != "panel"
    }

    /** The characters the host can type, or null when unknown. */
    fun setAvailableCharacters(available: Set<Int>?) {
        mAvailable = available
    }

    fun getAvailableCharacters(): Set<Int>? = mAvailable

    /** The language Shift capitalises in ("" by default), or null when it does not. */
    fun shiftCase(): String? {
        val lKeyboard = mKeyboard
        return if (lKeyboard == null) "" else lKeyboard.shiftCase()
    }

    /** A tap on a key. */
    fun press(key: KeyDef, nowMs: Long) {
        if (key.isSpecial) {
            when (key.special) {
                "shift" -> {
                    modifiers.tapShift(nowMs)
                    return
                }
                "ctrl" -> {
                    modifiers.tapCtrl()
                    return
                }
                "alt" -> {
                    modifiers.tapAlt()
                    return
                }
                "meta" -> {
                    modifiers.tapMeta()
                    return
                }
                "page" -> {
                    modifiers.togglePage()
                    return
                }
                "panel", "symbols", "letters" -> {
                    mListener?.onModeKey(key.special)
                    return
                }
            }
        }
        emit(key)
    }

    /** A long press on a key: what to do, the variants popup being the view's. */
    fun longPress(key: KeyDef): LongPress {
        // Shift: the long press locks, as the double press. It is the Android convention
        // (config_longpress_shift_lock_timeout upstream), and a user who tries it by
        // reflex must get what they expect.
        if (key.special == "shift") {
            modifiers.lockShift()
            return LongPress.Handled
        }

        // Ctrl, Alt, Meta: the long press sends the modifier alone, with those already
        // armed (Ctrl armed + long press on Alt -> Ctrl+Alt). They have no variants.
        if (key.special == "ctrl" || key.special == "alt" || key.special == "meta") {
            emitModifiersAlone(key.special)
            return LongPress.Handled
        }

        // The space bar switches the input method, when it has modes: not sent as a
        // character, no modifier consumed.
        if (key.special == "space" && hasImeSwitch()) {
            mListener?.onSpecialKey(IME_SWITCH, 0)
            return LongPress.Handled
        }

        // One navigation key per panel, with a sign in its top left corner: the tap goes
        // to one panel, the long press to the remaining one -- neither the current panel
        // nor the tap's. The sign (Omega, Fn) only shows it.
        if (key.nav != null) {
            mListener?.onModeKey(remainingPanel(key.special))
            return LongPress.Handled
        }

        // With Shift, the variants are those of the key with Shift: in a script without
        // capitals, it is not the same list in capitals.
        val lShifted = modifiers.isShifted
        val lCase = shiftCase()
        val lSource = if (lShifted) key.withShift(lCase) else key
        if (!lSource.hasMore()) {
            return LongPress.NotHandled
        }
        // Only one variant, a special key (Tab: Esc): typed directly, no popup to aim at.
        if (lSource.more.size == 1 && lSource.more[0].isSpecial) {
            emit(lSource.more[0])
            return LongPress.Handled
        }
        val lVariantsCase = if (lShifted && key.shifted == null) lCase else null
        return LongPress.ShowVariants(lSource.more, lVariantsCase)
    }

    /** The finger leaves a repeating key: its burst ends, its modifiers are consumed. */
    fun repeatEnd() {
        if (mBurstModifiers != null) {
            mBurstModifiers = null
            modifiers.consume()
        }
    }

    /**
     * Sends the key, modifiers included.
     *
     * The order matters: the state is READ, then sent, then consumed. The landscape PoC
     * did the opposite -- it cleared the modifiers before reading them, and so never sent
     * any.
     */
    fun emit(key: KeyDef) {
        val lMods: ModifierState.Snapshot
        if (key.repeat) {
            val lBurst = mBurstModifiers ?: modifiers.snapshot()
            mBurstModifiers = lBurst
            lMods = lBurst
        } else {
            lMods = modifiers.snapshot()
        }

        val lListener = mListener
        if (lListener != null) {
            if (key.isSpecial) {
                lListener.onSpecialKey(key.special!!, lMods.specialKeyModifiers())
            } else {
                val lFinal = if (lMods.shift) key.withShift(shiftCase()) else key
                val lCodePoints = lFinal.codePoints()
                // A key with several characters (Devanagari conjunct, lam-alef...) sends
                // them all, in order: the sending queue is FIFO. Ctrl and Alt only apply to
                // a single character: Ctrl + a syllable makes no sense, and applying it to
                // each character would trigger several shortcuts.
                val lModifiers = if (lCodePoints.size == 1) lMods.modifiers() else 0
                for (lCodePoint in lCodePoints) {
                    lListener.onCharacter(lCodePoint, lModifiers)
                }
            }
        }

        // A repeating key consumes its modifiers at the end of its burst (repeatEnd).
        if (!key.repeat) {
            modifiers.consume()
        }
    }

    /**
     * The panel that is neither the one shown nor the one the key's tap goes to:
     * "letters", "symbols" or "panel" (the special panel).
     */
    internal fun remainingPanel(tapDestination: String?): String {
        val lCurrent = when (mKeyboard?.kind) {
            null -> "letters"
            "symbols" -> "symbols"
            "panel" -> "panel"
            else -> "letters"
        }
        for (lPanel in arrayOf("letters", "symbols", "panel")) {
            if (lPanel != lCurrent && lPanel != tapDestination) {
                return lPanel
            }
        }
        return "symbols"
    }

    /** Sends the armed modifiers plus this one, with no key, then releases them all. */
    private fun emitModifiersAlone(name: String) {
        var lModifiers = modifiers.snapshot().modifiers()
        lModifiers = lModifiers or when (name) {
            "ctrl" -> KeyModifiers.CTRL
            "alt" -> KeyModifiers.ALT
            else -> KeyModifiers.META
        }
        mListener?.onModifiersAlone(lModifiers)
        modifiers.consume()
    }

    /**
     * Whether the host can type what the key sends: the FINAL character (capital with
     * Shift), and every character of a key sending several. Special keys always can.
     */
    fun isAvailable(key: KeyDef, shifted: Boolean): Boolean {
        val lAvailable = mAvailable
        if (lAvailable == null || key.isSpecial) {
            return true
        }
        val lFinal = if (shifted) key.withShift(shiftCase()) else key
        // Ctrl, Alt or Meta armed: a latin letter is a shortcut, which the host types by the
        // key its target reads as that letter, even in a layout without it.
        if (modifiers.snapshot().modifiers() != 0 && isLatinLetter(lFinal)) {
            return true
        }
        return lFinal.codePoints().all { lAvailable.contains(it) }
    }

    companion object {
        /** The name the input method switch is emitted under (onSpecialKey). */
        const val IME_SWITCH = "imeSwitch"

        /** A key sending a single latin letter, a..z or A..Z. */
        private fun isLatinLetter(key: KeyDef): Boolean {
            val lCodePoints = key.codePoints()
            if (lCodePoints.size != 1) {
                return false
            }
            val lCp = lCodePoints[0]
            return (lCp >= 'a'.code && lCp <= 'z'.code) || (lCp >= 'A'.code && lCp <= 'Z'.code)
        }
    }
}
