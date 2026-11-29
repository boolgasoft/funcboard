package boolgasoft.funcboard.compose

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyHints
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardEngine
import boolgasoft.funcboard.KeyboardSettings
import boolgasoft.funcboard.OnKeyboardListener
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The variants of a long press, and the key they open from, in pixels of the keyboard. */
internal class VariantsRequest(
    val keys: List<KeyDef>,
    val variantsCase: String?,
    val anchorX: Int,
    val anchorY: Int,
    val anchorWidth: Int,
    val anchorHeight: Int,
    /** The size of the key's label: the variants are shown at that size. */
    val textPx: Float,
)

/**
 * What the keyboard shows and what its host tells it; [Funcboard] draws it. Only [show] is
 * needed: what the host can type and the input method switch are optional.
 */
@Stable
class FuncboardState {

    internal val engine = KeyboardEngine()

    /** Grows when the modifiers or what the host can type change: the keys read it. */
    internal var revision by mutableIntStateOf(0)
        private set

    internal var keyboard by mutableStateOf<KeyboardDef?>(null)
        private set

    internal var labelLanguage by mutableStateOf<String?>(null)
        private set

    /** The user's settings: height, long press delay, vibration. */
    var settings by mutableStateOf(KeyboardSettings())

    internal var imeSign by mutableStateOf<String?>(null)
        private set

    internal var variants by mutableStateOf<VariantsRequest?>(null)

    /** Gestures each character takes on the layout's panels (KeyHints). */
    internal var reachCosts by mutableStateOf<Map<String, Int>?>(null)
        private set

    init {
        engine.modifiers.setOnChange { revision++ }
    }

    fun setOnKeyboardListener(listener: OnKeyboardListener?) {
        engine.setOnKeyboardListener(listener)
    }

    /**
     * Shows a keyboard, Shift released.
     *
     * @param labelLanguage the language the words of special keys follow (Del, Suppr, Entf):
     *                      the letters layout's, shared by its other panels; null: English
     * @param panels the panels of the layout (letters, symbols, special), from which a
     *               character is "easier to reach elsewhere" than in a popup
     */
    fun show(keyboard: KeyboardDef?, labelLanguage: String? = null, panels: List<KeyboardDef?> = listOf(keyboard)) {
        engine.setKeyboard(keyboard)
        this.keyboard = keyboard
        this.labelLanguage = labelLanguage
        reachCosts = KeyHints.reachCosts(panels)
        variants = null
        revision++
    }

    /**
     * The characters the host can type, or null to show every key normally. A key whose
     * character is missing is dimmed, but stays clickable.
     */
    fun setAvailableCharacters(available: Set<Int>?) {
        engine.setAvailableCharacters(available)
        revision++
    }

    /**
     * The host's target has an input method with two modes (Korean: en / hangul): the long
     * press on the space bar switches them, shown by [sign] in its top left corner -- where
     * the switch leads. Null: no switch. Letters and symbols only, not the special panel.
     */
    fun setImeSwitch(sign: String?) {
        imeSign = sign
        engine.setImeSwitch(sign != null)
        revision++
    }

    /** Locks Shift (to show the Shift layer, without touching the keyboard). */
    fun lockShift() {
        engine.modifiers.lockShift()
    }

    @OptIn(ExperimentalTime::class)
    internal fun press(key: KeyDef) {
        variants = null
        engine.press(key, Clock.System.now().toEpochMilliseconds())
    }
}
