package boolgasoft.funcboard

/**
 * What the keyboard needs from the platform's Unicode tables. Common Kotlin only knows
 * the characters of the basic plane, and has no capitals by language (Turkish i gives İ):
 * each platform answers with its own tables, the JVM with java.lang.Character.
 */
internal expect object Unicode {
    /** [text] in capitals, by the rules of [language] ("" for none: the root rules). */
    fun upperCase(text: String, language: String): String

    fun isLetter(codePoint: Int): Boolean

    /** A combining mark: non-spacing, spacing or enclosing. */
    fun isMark(codePoint: Int): Boolean

    /** Whitespace as Java says it: not the no-break spaces. */
    fun isWhitespace(codePoint: Int): Boolean

    fun toTitleCase(codePoint: Int): Int
}

/** The code points of [text], in order; an unpaired surrogate stands for itself. */
internal fun codePointsOf(text: String): IntArray {
    val lResult = ArrayList<Int>(text.length)
    var lIdx = 0
    while (lIdx < text.length) {
        val lCodePoint = codePointAt(text, lIdx)
        lResult.add(lCodePoint)
        lIdx += if (lCodePoint >= 0x10000) 2 else 1
    }
    return lResult.toIntArray()
}

/** The code point at [index] of [text], as String.codePointAt. */
internal fun codePointAt(text: String, index: Int): Int {
    val lHigh = text[index]
    if (lHigh.isHighSurrogate() && index + 1 < text.length) {
        val lLow = text[index + 1]
        if (lLow.isLowSurrogate()) {
            return 0x10000 + ((lHigh.code - 0xD800) shl 10) + (lLow.code - 0xDC00)
        }
    }
    return lHigh.code
}

/** [codePoint] as text: one char, or two for a character outside the basic plane. */
internal fun textOf(codePoint: Int): String {
    if (codePoint < 0x10000) {
        return codePoint.toChar().toString()
    }
    val lOffset = codePoint - 0x10000
    return charArrayOf((0xD800 + (lOffset shr 10)).toChar(), (0xDC00 + (lOffset and 0x3FF)).toChar())
        .concatToString()
}
