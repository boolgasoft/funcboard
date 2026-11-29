package boolgasoft.funcboard

import java.util.Locale

internal actual object Unicode {
    // Locale(String) is deprecated on recent JVMs, but Locale.of() does not exist on Android
    @Suppress("DEPRECATION")
    actual fun upperCase(text: String, language: String): String =
        text.uppercase(if (language.isEmpty()) Locale.ROOT else Locale(language))

    actual fun isLetter(codePoint: Int): Boolean = Character.isLetter(codePoint)

    actual fun isMark(codePoint: Int): Boolean = when (Character.getType(codePoint).toByte()) {
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true
        else -> false
    }

    actual fun isWhitespace(codePoint: Int): Boolean = Character.isWhitespace(codePoint)

    actual fun toTitleCase(codePoint: Int): Int = Character.toTitleCase(codePoint)
}
