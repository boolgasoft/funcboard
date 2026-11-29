package boolgasoft.funcboard.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyHints
import boolgasoft.funcboard.KeyLabels
import boolgasoft.funcboard.KeyWidths
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val KEY_TEXT_SP = 20f

/** Text labels (Ctrl, Esc, F10) are reduced; a single glyph is not, and is bold. */
private const val TEXT_LABEL_SCALE = 0.72f

/** Smallest size a label is shrunk to, as a share of its intended size. */
private const val MIN_LABEL_SCALE = 0.6f

/** Hints are sized on the keyboard's text, not on the key's label. */
private const val HINT_SCALE = 0.55f

/** Opacity of the label of a key the host cannot type (the background stays). */
private const val DIMMED_ALPHA = 0.4f

/** Before the first repeat of a held key, then between repeats. */
private const val REPEAT_FIRST_MS = 400L
private const val REPEAT_NEXT_MS = 55L

/**
 * One vibration per gesture: when a key is sent (short), or when a long press opens the
 * variants or locks Shift (long), nothing at the release.
 */
private const val KEY_VIBRATION_MS = 20
private const val LONG_PRESS_VIBRATION_MS = 50

/**
 * A function key whose long press did something takes its long press colour until the finger
 * leaves it, and at least this long to be seen.
 */
private const val LONG_PRESS_FLASH_MS = 200L

/** Shown on a key with variants and no hint. */
private const val POPUP_HINT = "…"

/** The popup of variants stands above the keyboard: its shadow. */
private val POPUP_SHADOW = 6.dp

/** At most 8 columns of variants, as the upstream layouts. */
private const val MAX_VARIANT_COLUMNS = 8

/** What [Funcboard] was given to draw the keys and the popup of variants. */
@Immutable
private class FuncboardLook(
    val letters: LetterKeyStyle,
    val functions: FunctionKeyStyle,
    val popup: PopupStyle,
    val keySpacing: Dp,
    val cornerRadius: Dp,
)

private val LocalFuncboardLook = staticCompositionLocalOf {
    FuncboardLook(FuncboardDefaults.letters(), FuncboardDefaults.functions(), FuncboardDefaults.popup(), 4.dp, 4.dp)
}

/**
 * The keyboard. It knows no layout: it receives a list of rows and draws them. There must
 * be no constant such as "4 rows" or "10 keys" here.
 *
 * Height: a share of the screen, whatever the number of rows, so that what is above does
 * not move when switching between letters, symbols and the special panel.
 *
 * The space between the keys, and around them, is the background the host gives (its
 * [modifier], or the view around it).
 *
 * @param letters the keys that type a character
 * @param functions the keys that do something, and every key of a panel
 * @param popup the popup of variants opened by a long press
 * @param contentPadding the space between the keyboard's edges and its keys; none by default
 * @param keySpacing the space between two keys, and between two rows; the same in the popup
 *                   of variants
 * @param cornerRadius the corners of every key, the variants' included
 * @param onVibrate the host's vibration, given its length in ms; the keyboard only decides
 *                  when, and whether the user wants it
 */
@Composable
fun Funcboard(state: FuncboardState, modifier: Modifier = Modifier,
              letters: LetterKeyStyle = FuncboardDefaults.letters(),
              functions: FunctionKeyStyle = FuncboardDefaults.functions(),
              popup: PopupStyle = FuncboardDefaults.popup(),
              contentPadding: PaddingValues = PaddingValues(0.dp),
              keySpacing: Dp = 4.dp,
              cornerRadius: Dp = 4.dp,
              onVibrate: (Int) -> Unit = {}) {
    val lOnVibrate by rememberUpdatedState(onVibrate)
    val lVibrate = remember(state) {
        { ms: Int ->
            if (state.settings.vibration) {
                lOnVibrate(ms)
            }
        }
    }
    val lMeasurer = rememberTextMeasurer()
    val lIcons = FUNCBOARD_ICONS.mapValues { rememberVectorPainter(it.value) }

    // Left to right in every language of the interface, the keys in the order of the file.
    val lLook = remember(letters, functions, popup, keySpacing, cornerRadius) {
        FuncboardLook(letters, functions, popup, keySpacing, cornerRadius)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalFuncboardLook provides lLook) {
        Box(modifier) {
            val lKeyboard = state.keyboard
            if (lKeyboard != null) {
                key(lKeyboard) {
                    KeyGrid(state, lKeyboard, contentPadding, keySpacing, lMeasurer, lIcons, lVibrate)
                }
            }
            val lVariants = state.variants
            if (lVariants != null) {
                VariantsPopup(state, lVariants, lMeasurer, lVibrate)
            }
        }
    }
}

@Composable
private fun KeyGrid(state: FuncboardState, keyboard: KeyboardDef, padding: PaddingValues,
                    spacing: Dp, measurer: TextMeasurer, icons: Map<String, VectorPainter>,
                    vibrate: (Int) -> Unit) {
    val lScreenHeight = screenSizePx().height
    val lWidths = remember(keyboard) { KeyWidths(keyboard, KeyWidths.DEFAULT_MIN_SIDE_WIDTH) }

    Layout(content = {
        for (lRow in keyboard.rows) {
            for (lKey in lRow) {
                KeyCell(state, keyboard, lKey, measurer, icons, vibrate)
            }
        }
    }) { measurables, constraints ->
        val lRowCount = keyboard.rowCount()
        // The file may impose its row height; else a share of the screen for the whole keyboard.
        val lRowHeightDp = when {
            keyboard.rowHeightDp > 0f -> keyboard.rowHeightDp
            lRowCount == 0 -> 0f
            else -> lScreenHeight * state.settings.heightPercent / 100f / lRowCount / density
        }
        val lGap = spacing.toPx()
        // The padding inside the layout, not around it: the popup of variants is placed from
        // the keys' positions in it.
        val lPadLeft = padding.calculateLeftPadding(LayoutDirection.Ltr).roundToPx()
        val lPadTop = padding.calculateTopPadding().roundToPx()
        val lPadRight = padding.calculateRightPadding(LayoutDirection.Ltr).roundToPx()
        val lPadBottom = padding.calculateBottomPadding().roundToPx()
        val lAvailable = max(0, constraints.maxWidth - lPadLeft - lPadRight)
        val lHeight = (lRowCount * lRowHeightDp * density).roundToInt()
        // Each key owns a cell made of its own width and one gap after it. The grid is one gap
        // wider and taller than the keyboard, so that the last gap falls outside: the keys
        // reach the edges, and the columns stay aligned from one row to the next.
        val lUnit = (lAvailable + lGap) / lWidths.gridWidth()
        val lRowPitch = if (lRowCount == 0) 0f else (lHeight + lGap) / lRowCount

        var lNext = 0
        val lPlaced = ArrayList<Pair<androidx.compose.ui.layout.Placeable, IntOffset>>(measurables.size)
        for (lRowIdx in 0 until lRowCount) {
            val lTop = (lRowIdx * lRowPitch).roundToInt()
            val lBottom = ((lRowIdx + 1) * lRowPitch - lGap).roundToInt()
            // A row shorter than the grid, with no key to fill it, is centred.
            var lX = (lAvailable + lGap - lWidths.rowWidth(lRowIdx) * lUnit) / 2f
            for (lKeyIdx in keyboard.rows[lRowIdx].indices) {
                val lCellWidth = lWidths.width(lRowIdx, lKeyIdx) * lUnit
                val lLeft = lX.roundToInt()
                val lRight = (lX + lCellWidth - lGap).roundToInt()
                val lPlaceable = measurables[lNext++].measure(Constraints.fixed(
                    max(0, lRight - lLeft), max(0, lBottom - lTop)))
                lPlaced.add(lPlaceable to IntOffset(lPadLeft + lLeft, lPadTop + lTop))
                lX += lCellWidth
            }
        }
        layout(lPadLeft + lAvailable + lPadRight, lPadTop + lHeight + lPadBottom) {
            for ((lPlaceable, lPosition) in lPlaced) {
                lPlaceable.place(lPosition)
            }
        }
    }
}

/** What a key looks like, from the state of the keyboard. */
private class KeyLook(
    val background: Color,
    val foreground: Color,
    val pressedBackground: Color,
    val pressedForeground: Color,
    val hintColor: Color,
    val text: String,
    val underlined: Boolean,
    val icon: String?,
    val dimmed: Boolean,
    /** The key as shown: itself, or its Shift version. */
    val shown: KeyDef,
    val hint: String?,
    val cornerSign: String?,
)

/** On a panel, every key is drawn as a function key, characters included. */
private fun drawnAsFunction(keyboard: KeyboardDef, key: KeyDef): Boolean =
    key.isSpecial || keyboard.kind == "panel"

private fun lookOf(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, look: FuncboardLook): KeyLook {
    // A read: the key is drawn again when the modifiers change.
    state.revision
    val lEngine = state.engine
    val lModifiers = lEngine.modifiers
    val lShifted = lModifiers.isShifted
    val lLanguage = state.labelLanguage
    val lName = key.special

    // On a panel, everything is a key: "/" and "|" there are characters, but tinting them
    // apart gave two white keys in a grey grid, which meant nothing to the user.
    val lFunctions = look.functions
    val lLetters = look.letters
    val lAsFunction = drawnAsFunction(keyboard, key)
    var lBackground = if (lAsFunction) lFunctions.background else lLetters.background
    var lForeground = if (lAsFunction) lFunctions.content else lLetters.content
    var lPressedBackground = if (lAsFunction) lFunctions.pressed else lLetters.pressed
    var lPressedForeground = if (lAsFunction) lFunctions.pressedContent else lLetters.pressedContent
    val lHintColor = if (lAsFunction) lFunctions.hint else lLetters.hint
    var lUnderlined = false
    var lIcon = KeyLabels.iconOf(key)?.takeIf { it in FUNCBOARD_ICONS }

    // Purely visual: the emission applies the capital on its side. An explicit label does
    // not depend on the case, unless the file declares a key with Shift.
    val lShown = if (key.isSpecial || key.character == null || (key.label != null && key.shifted == null)) key
    else if (lShifted) key.withShift(lEngine.shiftCase()) else key

    var lText = when {
        lIcon != null || KeyLabels.isBlank(key) -> ""
        key.isSpecial -> KeyLabels.translate(key.displayLabel(), lLanguage) ?: ""
        else -> lShown.displayLabel() ?: ""
    }

    if (lName == "page") {
        // The page key of the symbols panel says where one is. On page 2 it takes the colour
        // of Ctrl and Alt when on, its neighbours on this panel: one colour for "on" here.
        lText = if (lShifted) "2/2" else "1/2"
        if (lShifted) {
            lBackground = lFunctions.armed
            lForeground = lFunctions.armedContent
        }
    } else if (lName == "shift" || lName == "ctrl" || lName == "alt" || lName == "meta") {
        // Active: armed for the next key only. Locked: held (Caps Lock, with its own icon).
        // Locked keys keep their colour under the finger: the long press on Shift locks it
        // while still held, as a long press locks a mouse button.
        val lActive = lModifiers.isActive(lName)
        val lLocked = lModifiers.isLocked(lName)
        lUnderlined = lActive
        if (lLocked) {
            lBackground = lFunctions.locked
            lForeground = lFunctions.lockedContent
            lPressedBackground = lFunctions.locked
            lPressedForeground = lFunctions.lockedContent
        } else if (lActive) {
            lBackground = lFunctions.armed
            lForeground = lFunctions.armedContent
        }
        if (lLocked && lName == "shift" && key.icon == null) {
            lIcon = KeyLabels.SHIFT_LOCK_ICON
        }
    }

    // Computed hints, on the symbols panel first: they depend on what the host can type.
    val lHint = lShown.hint ?: if (keyboard.kind == "symbols")
        KeyHints.hintFor(lShown, state.reachCosts, lEngine.getAvailableCharacters()) else null

    val lCornerSign = if (lName == "space" && lEngine.hasImeSwitch()) state.imeSign else null

    return KeyLook(lBackground, lForeground, lPressedBackground, lPressedForeground, lHintColor,
        lText, lUnderlined, lIcon,
        !lEngine.isAvailable(key, lShifted), lShown, lHint, lCornerSign)
}

private fun isSingleGlyph(label: String?): Boolean {
    if (label.isNullOrEmpty()) {
        return false
    }
    // One code point: a char is 16 bits, a symbol out of the basic plane counts for two.
    return label.length == 1 || (label.length == 2 && label[0].isHighSurrogate() && label[1].isLowSurrogate())
}

/** Where a key is, and the size of its label, for the variants popup. */
private class KeyCellState {
    var pressed by mutableStateOf(false)
    /** A function key whose long press did something: drawn in its long press colour. */
    var flash by mutableStateOf(false)
    var coordinates: LayoutCoordinates? = null
    var labelPx = 0f
}

@Composable
private fun KeyCell(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, measurer: TextMeasurer,
                    icons: Map<String, VectorPainter>, vibrate: (Int) -> Unit) {
    val lCell = remember(key) { KeyCellState() }
    val lStyle = LocalFuncboardLook.current
    val lAsFunction = drawnAsFunction(keyboard, key)

    Box(Modifier
        .onPlaced { lCell.coordinates = it }
        .semantics { key.displayLabel()?.let { contentDescription = it } }
        .keyGestures(state, key, lCell, lAsFunction, vibrate)
        .drawWithCache {
            val lLook = lookOf(state, keyboard, key, lStyle)
            val lKeyboardPx = KEY_TEXT_SP.sp.toPx()
            val lHintPx = lKeyboardPx * HINT_SCALE
            val lCorner = CornerRadius(lStyle.cornerRadius.toPx())

            val lGlyph = key.isSpecial && isSingleGlyph(key.displayLabel())
            val lBasePx = if (lAsFunction && !lGlyph) lKeyboardPx * TEXT_LABEL_SCALE else lKeyboardPx

            lCell.labelPx = lBasePx
            var lLabel: TextLayoutResult? = null
            if (lLook.text.isNotEmpty()) {
                val lPx = fitLabel(lLook.text, lBasePx, lGlyph, size)
                lCell.labelPx = lPx
                lLabel = measure(measurer, lLook.text, TextStyle(fontSize = lPx.toSp(),
                    fontWeight = if (lGlyph) FontWeight.Bold else FontWeight.Normal,
                    textDecoration = if (lLook.underlined) TextDecoration.Underline else null))
            }
            val lHints = hintsOf(lLook, key, state.labelLanguage, measurer, lHintPx, size)

            onDrawBehind {
                val lAlpha = if (lLook.dimmed) DIMMED_ALPHA else 1f
                val lForeground = if (lCell.flash) lStyle.functions.longPressedContent
                else if (lCell.pressed) lLook.pressedForeground else lLook.foreground
                drawRoundRect(if (lCell.flash) lStyle.functions.longPressed
                    else if (lCell.pressed) lLook.pressedBackground else lLook.background,
                    cornerRadius = lCorner)
                if (lLabel != null) {
                    // On whole pixels: the glyphs of two keys sit alike in their keys.
                    drawText(lLabel, color = lForeground, alpha = lAlpha, topLeft = Offset(
                        floor((size.width - floor(lLabel.multiParagraph.maxIntrinsicWidth)) / 2f),
                        floor((size.height - lLabel.size.height) / 2f)))
                }
                val lIcon = lLook.icon?.let { icons[it] }
                if (lIcon != null) {
                    val lIconPx = lKeyboardPx.roundToInt().toFloat()
                    translate((size.width - lIconPx) / 2f, (size.height - lIconPx) / 2f) {
                        with(lIcon) {
                            draw(Size(lIconPx, lIconPx), alpha = lAlpha, colorFilter = ColorFilter.tint(lForeground))
                        }
                    }
                }
                for (lHint in lHints) {
                    drawText(lHint.layout, color = lLook.hintColor, alpha = lAlpha, topLeft = lHint.topLeft)
                }
            }
        })
}

private fun measure(measurer: TextMeasurer, text: String, style: TextStyle): TextLayoutResult =
    measurer.measure(text, style, TextOverflow.Visible, softWrap = false, maxLines = 1)

/**
 * Shrinks a label wider or taller than its key (Kannada or Telugu vowel signs...), down to
 * MIN_LABEL_SCALE, on the glyphs' real extent. The hint keeps the intended size.
 */
private fun fitLabel(text: String, basePx: Float, bold: Boolean, room: Size): Float {
    if (room.width <= 0f || room.height <= 0f) {
        return basePx
    }
    val lExtent = labelExtent(text, basePx, bold)
    val lScale = min(1f, min(room.width / max(1f, lExtent.width), room.height / max(1f, lExtent.height)))
    return basePx * max(MIN_LABEL_SCALE, lScale)
}

private class PlacedHint(val layout: TextLayoutResult, val topLeft: Offset)

/** The small signs in the corners of a key. */
private fun androidx.compose.ui.unit.Density.hintsOf(look: KeyLook, key: KeyDef, language: String?,
                                                     measurer: TextMeasurer, hintPx: Float, size: Size): List<PlacedHint> {
    val lResult = ArrayList<PlacedHint>(2)
    val lStyle = TextStyle(fontSize = hintPx.toSp())

    // Top left: the long press of a special key (change panel, switch the input method); the
    // top right is for the long press of a character key.
    val lCorner = look.shown.nav ?: look.cornerSign
    if (lCorner != null) {
        val lLayout = measure(measurer, lCorner, lStyle)
        lResult.add(PlacedHint(lLayout, Offset(hintPx * 0.25f, hintPx - lLayout.firstBaseline)))
    }

    val lRight = size.width - hintPx * 0.25f
    val lShownHint = look.hint
    if (lShownHint == null) {
        // A key with variants and no hint (scripts whose upstream defines none: Hindi,
        // Georgian...) would say nothing of its long press.
        if (look.shown.hasMore()) {
            val lLayout = measure(measurer, POPUP_HINT, lStyle)
            lResult.add(PlacedHint(lLayout, Offset(lRight - lLayout.size.width,
                size.height - hintPx * 0.35f - lLayout.firstBaseline)))
        }
        return lResult
    }

    // The hint of a character key goes top right, as on a physical keyboard; that of a special
    // key (Esc on Tab) top left, with the other long presses of special keys.
    val lText = (if (key.isSpecial) KeyLabels.translate(lShownHint, language) else KeyDef.onDottedCircle(lShownHint))
        ?: return lResult
    if (lText.isEmpty()) {
        return lResult
    }
    // A hint wider than half the key (ZWNJ) is shrunk instead of being cut.
    var lPx = hintPx
    var lLayout = measure(measurer, lText, lStyle)
    val lMaxWidth = size.width * 0.5f
    if (lLayout.size.width > lMaxWidth) {
        lPx = hintPx * lMaxWidth / lLayout.size.width
        lLayout = measure(measurer, lText, TextStyle(fontSize = lPx.toSp()))
    }
    lResult.add(PlacedHint(lLayout, Offset(
        if (key.isSpecial) hintPx * 0.25f else lRight - lLayout.size.width,
        lPx - lLayout.firstBaseline)))
    return lResult
}

/**
 * Three behaviours, which never overlap: a tap sends the key; a long press opens its variants
 * if it has some; holding repeats it if it is marked "repeat". A key cannot have both variants
 * and repeat: they are the same gesture.
 *
 * @param flashes whether a long press that did something shows the long press colour
 *                (function keys)
 */
private fun Modifier.keyGestures(state: FuncboardState, key: KeyDef, cell: KeyCellState, flashes: Boolean,
                                 vibrate: (Int) -> Unit): Modifier = pointerInput(key) {
    coroutineScope {
        val lScope = this
        awaitEachGesture {
            val lDown = awaitFirstDown(requireUnconsumed = false)
            lDown.consume()
            cell.pressed = true
            var lLongPressFired = false
            var lReleased = false
            var lFlashSeen = false

            val lPending: Job
            if (key.repeat) {
                // Sent at once, then again.
                state.press(key)
                vibrate(KEY_VIBRATION_MS)
                lPending = lScope.launch {
                    delay(REPEAT_FIRST_MS)
                    while (true) {
                        state.press(key)
                        delay(REPEAT_NEXT_MS)
                    }
                }
            } else {
                // Armed for every key: Shift uses it to lock. The answer tells whether the
                // gesture served: if not, the key leaves at the release, it must not become
                // mute when held.
                lPending = lScope.launch {
                    delay(state.settings.longPressDelayMs.toLong())
                    lLongPressFired = longPress(state, key, cell)
                    if (lLongPressFired) {
                        vibrate(LONG_PRESS_VIBRATION_MS)
                        if (flashes) {
                            // Not in lPending: the release cancels it, the flash must last.
                            cell.flash = true
                            lScope.launch {
                                delay(LONG_PRESS_FLASH_MS)
                                lFlashSeen = true
                                if (lReleased) {
                                    cell.flash = false
                                }
                            }
                        }
                    }
                }
            }

            // The finger leaving the key ends its pressed look, not the gesture.
            val lSlop = viewConfiguration.touchSlop
            while (true) {
                val lChange = awaitPointerEvent().changes.firstOrNull { it.id == lDown.id } ?: break
                lChange.consume()
                if (!lChange.pressed) {
                    break
                }
                val lAt = lChange.position
                if (lAt.x < -lSlop || lAt.y < -lSlop || lAt.x > size.width + lSlop || lAt.y > size.height + lSlop) {
                    cell.pressed = false
                }
            }

            cell.pressed = false
            lReleased = true
            if (lFlashSeen) {
                cell.flash = false
            }
            lPending.cancel()
            if (key.repeat) {
                // Already sent: only the end of the burst (the modifiers are released here).
                state.engine.repeatEnd()
            } else if (!lLongPressFired) {
                state.press(key)
                vibrate(KEY_VIBRATION_MS)
            }
        }
    }
}

private fun longPress(state: FuncboardState, key: KeyDef, cell: KeyCellState): Boolean {
    val lResult = state.engine.longPress(key)
    if (lResult is KeyboardEngine.LongPress.ShowVariants) {
        val lCoordinates = cell.coordinates
        val lPosition = lCoordinates?.positionInParent() ?: Offset.Zero
        val lSize = lCoordinates?.size ?: IntSize.Zero
        state.variants = VariantsRequest(lResult.keys, lResult.variantsCase, lPosition.x.roundToInt(),
            lPosition.y.roundToInt(), lSize.width, lSize.height, cell.labelPx)
        return true
    }
    return lResult != KeyboardEngine.LongPress.NotHandled
}

/**
 * The variants of a long press, above the key: the standard gesture of a phone keyboard. Drawn
 * as a small keyboard, so that each variant shows where to touch: each one a key, spaced as the
 * keys, on the popup's background, in its border if any, with a shadow to stand above the
 * keyboard.
 */
@Composable
private fun VariantsPopup(state: FuncboardState, request: VariantsRequest, measurer: TextMeasurer,
                          vibrate: (Int) -> Unit) {
    val lDensity = LocalDensity.current
    val lStyle = LocalFuncboardLook.current
    val lScreenWidth = screenSizePx().width
    // Each variant's cell holds half a spacing around its key: with the same half around them
    // all, the keys are one spacing apart and one spacing from the popup's edges. The whole
    // cell is touchable, the spaces included: no dead zone between two variants.
    val lPad = with(lDensity) { (lStyle.keySpacing / 2).roundToPx() }
    // The border is drawn inside the popup's edge: the keys move in as much.
    val lBorder = lStyle.popup.border
    val lBorderPx = if (lBorder == null) 0 else with(lDensity) { lBorder.width.roundToPx() }
    // Room around the popup for its shadow: a popup is its own window, which would cut it.
    val lShadow = with(lDensity) { POPUP_SHADOW.roundToPx() }
    val lKeyWidth = max(request.anchorWidth, with(lDensity) { 40.dp.roundToPx() })
    val lKeyHeight = max(request.anchorHeight, with(lDensity) { 44.dp.roundToPx() })
    val lCount = request.keys.size
    // Past one line, the popup wraps: the 16 variants of the "." key would leave the screen.
    val lColumns = max(1, min(MAX_VARIANT_COLUMNS, min(lCount, (lScreenWidth - (lPad + lBorderPx) * 2) / lKeyWidth)))
    val lRowCount = (lCount + lColumns - 1) / lColumns

    val lPosition = remember(request) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
                                           layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                // Above the key, moved left to stay on the screen when the key is on its edge;
                // the room of the shadow may leave it.
                val lVisibleWidth = popupContentSize.width - lShadow * 2
                var lX = anchorBounds.left + request.anchorX
                if (lX + lVisibleWidth > lScreenWidth) {
                    lX = max(0, lScreenWidth - lVisibleWidth)
                }
                val lVisibleTop = anchorBounds.top + request.anchorY - lKeyHeight * lRowCount - (lPad + lBorderPx) * 2
                return IntOffset(lX - lShadow, lVisibleTop - lShadow)
            }
        }
    }

    Popup(popupPositionProvider = lPosition, onDismissRequest = { state.variants = null },
        properties = PopupProperties(focusable = true)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalFuncboardLook provides lStyle) {
            val lShape = RoundedCornerShape(lStyle.cornerRadius)
            Box(Modifier.padding(POPUP_SHADOW)) {
                Column(Modifier
                    .shadow(POPUP_SHADOW, lShape)
                    .background(lStyle.popup.background, lShape)
                    .then(if (lBorder != null) Modifier.border(lBorder, lShape) else Modifier)
                    .padding(with(lDensity) { (lPad + lBorderPx).toDp() })) {
                    // The first row is the closest to the key, so at the BOTTOM: the most
                    // common variants stay under the finger.
                    for (lRow in lRowCount - 1 downTo 0) {
                        Row {
                            val lLast = min((lRow + 1) * lColumns, lCount)
                            for (lIdx in lRow * lColumns until lLast) {
                                VariantCell(state, request, request.keys[lIdx], measurer, lKeyWidth,
                                    lKeyHeight, lPad, vibrate)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One variant: a key inset by [padPx] in its cell, which is touchable as a whole. */
@Composable
private fun VariantCell(state: FuncboardState, request: VariantsRequest, variant: KeyDef, measurer: TextMeasurer,
                        widthPx: Int, heightPx: Int, padPx: Int, vibrate: (Int) -> Unit) {
    val lDensity = LocalDensity.current
    val lBoard = LocalFuncboardLook.current
    val lCase = request.variantsCase
    val lLabel = (if (lCase != null) variant.toUpperCase(lCase).displayLabel() else variant.displayLabel()) ?: ""
    val lText = (if (variant.isSpecial) KeyLabels.translate(lLabel, state.labelLanguage) else lLabel) ?: ""
    val lAvailable = state.engine.isAvailable(if (lCase != null) variant.toUpperCase(lCase) else variant, false)

    // One line: a word (Echap) wider than the key is shrunk instead of wrapping.
    val lStyle = with(lDensity) { TextStyle(fontSize = request.textPx.toSp()) }
    val lTextWidth = remember(lText, lStyle) { measure(measurer, lText, lStyle).size.width }
    val lRoom = (widthPx - padPx * 2) * 0.9f
    val lPx = if (lTextWidth > lRoom) request.textPx * lRoom / lTextWidth else request.textPx

    val lInteraction = remember { MutableInteractionSource() }
    val lPressed by lInteraction.collectIsPressedAsState()

    // Same feedback as the keys while pressed. Dimmed but still clickable, like the keys: the
    // label only, the key stays.
    Box(Modifier
        .size(with(lDensity) { widthPx.toDp() }, with(lDensity) { heightPx.toDp() })
        .clickable(lInteraction, indication = null) {
            state.variants = null
            vibrate(KEY_VIBRATION_MS)
            state.engine.emit(variant)
        }
        .padding(with(lDensity) { padPx.toDp() })
        .background(if (lPressed) lBoard.popup.pressed else lBoard.popup.key, RoundedCornerShape(lBoard.cornerRadius)),
        contentAlignment = Alignment.Center) {
        BasicText(lText, modifier = Modifier.alpha(if (lAvailable) 1f else DIMMED_ALPHA), style = with(lDensity) {
            TextStyle(fontSize = lPx.toSp(), color = if (lPressed) lBoard.popup.pressedContent else lBoard.popup.keyContent)
        }, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    }
}
