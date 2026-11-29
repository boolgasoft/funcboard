package boolgasoft.funcboard.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// The looks given to [Funcboard]: one per kind of key, and one for the popup of variants.
// Each colour goes with the colour of what is drawn on it (label, icon): `background` and
// `content`, `pressed` and `pressedContent`...
//
// Plain classes, not data classes: an option can be added later without breaking the code
// compiled against these (a data class would change its copy() and componentN()).

/**
 * A key that types a character.
 *
 * @property background the key at rest
 * @property pressed the key under the finger; its long press opens the popup of variants
 * @property hint the small sign in its top right corner (another character it gives)
 */
@Immutable
class LetterKeyStyle(
    val background: Color,
    val content: Color,
    val pressed: Color,
    val pressedContent: Color,
    val hint: Color,
) {
    fun copy(
        background: Color = this.background,
        content: Color = this.content,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        hint: Color = this.hint,
    ): LetterKeyStyle = LetterKeyStyle(background, content, pressed, pressedContent, hint)
}

/**
 * A key that does something (Shift, Ctrl, arrows, Enter, space…), and every key of a panel.
 *
 * @property background the key at rest
 * @property pressed the key under the finger
 * @property hint the small sign in its top left corner (Esc on Tab, the panel of a long press)
 * @property armed a modifier armed for the next key only (Shift, Ctrl, Alt, Meta)
 * @property locked a modifier held until pressed again (Caps Lock), the second page of a panel
 * @property longPressed a key whose long press did something (Ctrl sent alone, Esc from Tab,
 *                       another panel...), while the finger stays on it; the locked colour
 *                       when not given
 */
@Immutable
class FunctionKeyStyle(
    val background: Color,
    val content: Color,
    val pressed: Color,
    val pressedContent: Color,
    val hint: Color,
    val armed: Color,
    val armedContent: Color,
    val locked: Color,
    val lockedContent: Color,
    val longPressed: Color = locked,
    val longPressedContent: Color = lockedContent,
) {
    fun copy(
        background: Color = this.background,
        content: Color = this.content,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        hint: Color = this.hint,
        armed: Color = this.armed,
        armedContent: Color = this.armedContent,
        locked: Color = this.locked,
        lockedContent: Color = this.lockedContent,
        longPressed: Color = this.longPressed,
        longPressedContent: Color = this.longPressedContent,
    ): FunctionKeyStyle = FunctionKeyStyle(background, content, pressed, pressedContent, hint,
        armed, armedContent, locked, lockedContent, longPressed, longPressedContent)
}

/**
 * The popup of variants opened by a long press: a small keyboard, one key per variant.
 *
 * @property background the popup behind its keys, as the keyboard's background behind its own
 * @property key a variant
 * @property pressed the variant under the finger
 * @property border a line around the popup, inside its edge; none when null
 */
@Immutable
class PopupStyle(
    val background: Color,
    val key: Color,
    val keyContent: Color,
    val pressed: Color,
    val pressedContent: Color,
    val border: BorderStroke? = null,
) {
    fun copy(
        background: Color = this.background,
        key: Color = this.key,
        keyContent: Color = this.keyContent,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        border: BorderStroke? = this.border,
    ): PopupStyle = PopupStyle(background, key, keyContent, pressed, pressedContent, border)
}

/**
 * What [Funcboard] uses when nothing is given: light keys on a light-grey keyboard, as most
 * phone keyboards; violet when pressed or armed, orange when locked or long pressed.
 */
object FuncboardDefaults {

    fun letters(): LetterKeyStyle = LetterKeyStyle(
        background = Color(0xFFF2F4F7),
        content = Color(0xFF12151A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
        hint = Color(0xFF888888),
    )

    fun functions(): FunctionKeyStyle = FunctionKeyStyle(
        background = Color(0xFFCFD3D8),
        content = Color(0xFF20242A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
        hint = Color(0xFF888888),
        armed = Color(0xFF5D4B75),
        armedContent = Color(0xFFFFFFFF),
        locked = Color(0xFF733100),
        lockedContent = Color(0xFFFFFFFF),
    )

    fun popup(): PopupStyle = PopupStyle(
        background = Color(0xFFCFD3D8),
        key = Color(0xFFF2F4F7),
        keyContent = Color(0xFF12151A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
    )
}
