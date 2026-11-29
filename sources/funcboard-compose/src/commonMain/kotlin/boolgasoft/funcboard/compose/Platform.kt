package boolgasoft.funcboard.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize

/** The size of the screen in pixels: the keyboard's height is a share of its height. */
@Composable
internal expect fun screenSizePx(): IntSize

/**
 * The real extent of a text drawn at [sizePx], not its advance: some glyphs (Kannada or Telugu
 * vowel signs) overhang their advance.
 */
internal expect fun labelExtent(text: String, sizePx: Float, bold: Boolean): Size
