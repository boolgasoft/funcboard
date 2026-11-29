package boolgasoft.funcboard

import kotlin.jvm.JvmStatic

/** Which characters are letters, by the platform's Unicode tables (a code point, not a char). */
object Letters {
    @JvmStatic
    fun isLetter(codePoint: Int): Boolean = Unicode.isLetter(codePoint)
}
