package boolgasoft.funcboard.compose

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntSize
import kotlin.math.max

@Composable
internal actual fun screenSizePx(): IntSize {
    val lMetrics = LocalResources.current.displayMetrics
    return IntSize(lMetrics.widthPixels, lMetrics.heightPixels)
}

internal actual fun labelExtent(text: String, sizePx: Float, bold: Boolean): Size {
    val lPaint = Paint()
    lPaint.textSize = sizePx
    lPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    val lBounds = Rect()
    lPaint.getTextBounds(text, 0, text.length, lBounds)
    return Size(max(lBounds.width().toFloat(), lPaint.measureText(text)), lBounds.height().toFloat())
}
