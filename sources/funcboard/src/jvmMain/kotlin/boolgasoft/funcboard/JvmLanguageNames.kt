package boolgasoft.funcboard

import java.text.Collator
import java.util.Locale

/** The names and order of languages on the JVM (Android too), in the language [ui]. */
class JvmLanguageNames(private val ui: Locale) : LanguageNames {

    private val mCollator: Collator = Collator.getInstance(ui)

    override fun displayName(languageTag: String): String =
        Locale.forLanguageTag(languageTag).getDisplayName(ui)

    @Synchronized
    override fun compare(a: String, b: String): Int = mCollator.compare(a, b)
}
