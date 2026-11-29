package boolgasoft.funcboard

import kotlin.jvm.JvmField

/**
 * The modifier flags the keyboard sends with a key. They belong to the keyboard, not to
 * any protocol: a host translates them into its own.
 */
object KeyModifiers {
    const val CTRL = 0x01
    const val ALT = 0x02
    /** Windows key, Super (Linux), Command (macOS): one key, three names. */
    const val META = 0x04
    /**
     * Shift, for SPECIAL keys only (Shift + Tab, Shift + Enter, Shift + arrows): on a
     * character, Shift is in the character itself (the capital), never in the flags.
     */
    const val SHIFT = 0x08
}

/**
 * The state of the keyboard's modifiers.
 *
 * The rules:
 *
 *   Shift  1 press      -> one shot, valid for the next key
 *          2 presses    -> LOCKED until the next press
 *          long press   -> LOCKED too. It is the Android convention
 *                          (config_longpress_shift_lock_timeout upstream): many users will
 *                          try it by reflex, so both gestures must lead to the same result.
 *
 *          Shift as a one shot also applies to special keys (Shift + Tab, Shift + arrows);
 *          locked, it is Caps Lock: capitals only, no effect on special keys, as on a
 *          physical keyboard.
 *
 *   Ctrl   1 press      -> one shot. NEVER locked.
 *   Alt    the same.
 *   Meta   the same (Windows key, Super, Command).
 *
 * Point to watch, the flaw of the landscape PoC fixed here: the state must be READ before
 * it is consumed. The PoC unchecked the key, then read it, so it never sent the modifier.
 */
class ModifierState {

    enum class Latch { OFF, ONE_SHOT, LOCKED }

    /** What goes with a key when it leaves. */
    class Snapshot internal constructor(
        @JvmField val shift: Boolean,
        /** Shift armed for one key only (a short press), not locked (Caps Lock). */
        @JvmField val shiftOneShot: Boolean,
        @JvmField val ctrl: Boolean,
        @JvmField val alt: Boolean,
        @JvmField val meta: Boolean,
    ) {
        /** Ctrl, Alt and Meta as KeyModifiers flags (Shift is in the character). */
        fun modifiers(): Int =
            (if (ctrl) KeyModifiers.CTRL else 0) or
                    (if (alt) KeyModifiers.ALT else 0) or
                    (if (meta) KeyModifiers.META else 0)

        /**
         * The flags for a SPECIAL key (Tab, Enter, arrows...): those of modifiers(), plus
         * Shift when it is armed for one key. Locked Shift is Caps Lock, as on a physical
         * keyboard: capitals on letters, no effect on the special keys -- the arrows move,
         * they do not select.
         */
        fun specialKeyModifiers(): Int = modifiers() or (if (shiftOneShot) KeyModifiers.SHIFT else 0)
    }

    fun interface OnChange {
        fun onModifiersChanged()
    }

    private var mShift = Latch.OFF
    private var mCtrl = false
    private var mAlt = false
    private var mMeta = false
    private var mLastShiftTapMs = 0L
    private var mListener: OnChange? = null

    fun setOnChange(listener: OnChange?) {
        mListener = listener
    }

    fun shift(): Latch = mShift

    fun ctrl(): Boolean = mCtrl

    fun alt(): Boolean = mAlt

    fun meta(): Boolean = mMeta

    /** True when Shift is on, armed or locked. */
    val isShifted: Boolean
        get() = mShift != Latch.OFF

    fun isActive(keyName: String?): Boolean = when (keyName) {
        "shift" -> mShift != Latch.OFF
        "ctrl" -> mCtrl
        "alt" -> mAlt
        "meta" -> mMeta
        else -> false
    }

    fun isLocked(keyName: String?): Boolean = keyName == "shift" && mShift == Latch.LOCKED

    /** A press on Shift. Two close presses lock it. */
    fun tapShift(nowMs: Long) {
        val lDoubleTap = (nowMs - mLastShiftTapMs) <= DOUBLE_TAP_MS
        mLastShiftTapMs = nowMs

        mShift = when {
            lDoubleTap -> Latch.LOCKED
            mShift == Latch.OFF -> Latch.ONE_SHOT
            // A press on a Shift already on turns it off, locked or not.
            else -> Latch.OFF
        }
        notifyChanged()
    }

    /** Long press on Shift: locks it, as the double press. */
    fun lockShift() {
        mShift = Latch.LOCKED
        mLastShiftTapMs = 0L
        notifyChanged()
    }

    /**
     * The page key of the symbols panel: a TOGGLE that stays on (Shift locked), to type
     * several symbols of page 2 in a row.
     */
    fun togglePage() {
        mShift = if (mShift == Latch.LOCKED) Latch.OFF else Latch.LOCKED
        mLastShiftTapMs = 0L
        notifyChanged()
    }

    /**
     * Releases Shift without touching Ctrl or Alt: at a keyboard switch, a locked page 2
     * must not end up as capitals on the letters, but a Ctrl armed before fetching F5 on
     * the panel must hold.
     */
    fun clearShift() {
        if (mShift != Latch.OFF) {
            mShift = Latch.OFF
            notifyChanged()
        }
    }

    fun tapCtrl() {
        mCtrl = !mCtrl
        notifyChanged()
    }

    fun tapAlt() {
        mAlt = !mAlt
        notifyChanged()
    }

    fun tapMeta() {
        mMeta = !mMeta
        notifyChanged()
    }

    /** The state to attach to the key that leaves. To call BEFORE [consume]. */
    fun snapshot(): Snapshot =
        Snapshot(mShift != Latch.OFF, mShift == Latch.ONE_SHOT, mCtrl, mAlt, mMeta)

    /** Consumes the one-shot modifiers. The Shift lock survives; everything else drops. */
    fun consume() {
        var lChanged = false

        if (mShift == Latch.ONE_SHOT) {
            mShift = Latch.OFF
            lChanged = true
        }
        if (mCtrl) {
            mCtrl = false
            lChanged = true
        }
        if (mAlt) {
            mAlt = false
            lChanged = true
        }
        if (mMeta) {
            mMeta = false
            lChanged = true
        }
        if (lChanged) {
            notifyChanged()
        }
    }

    fun reset() {
        mShift = Latch.OFF
        mCtrl = false
        mAlt = false
        mMeta = false
        mLastShiftTapMs = 0L
        notifyChanged()
    }

    private fun notifyChanged() {
        mListener?.onModifiersChanged()
    }

    companion object {
        /** Maximal delay between two presses for a double press. */
        const val DOUBLE_TAP_MS = 350L
    }
}
