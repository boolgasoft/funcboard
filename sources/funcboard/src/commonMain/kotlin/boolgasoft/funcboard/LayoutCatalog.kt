package boolgasoft.funcboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.jvm.JvmField
import kotlin.jvm.JvmStatic

/**
 * The names of the languages, and their alphabetical order, in the language of the
 * interface: the platform knows them (java.util.Locale and Collator on the JVM), the
 * catalog has no translation to maintain.
 */
interface LanguageNames {
    /** The name of the language of a BCP 47 tag ("fr-CA", "sr-Latn"), maybe lowercase. */
    fun displayName(languageTag: String): String

    /** The order of two labels, as the language of the interface sorts them. */
    fun compare(a: String, b: String): Int
}

/**
 * The list of the available layouts, read in layouts/layouts-index.json (made by the
 * converter), without opening each file.
 *
 * The labels are built HERE, in the language of the interface: the name of the language
 * comes from [LanguageNames], and the name of the layout (AZERTY, BEPO...) is only added
 * if the language has several. No translation to maintain.
 */
object LayoutCatalog {

    /** Preference value: the layout follows the language of the device. */
    const val SYSTEM = "system"

    /** If nothing matches the language of the device. */
    const val FALLBACK = "layout-qwerty-en_US"

    /** The name of the index, read through a LayoutSource. */
    const val INDEX = "layouts-index"

    /** Old language codes some Android versions still return. */
    private val LEGACY_LANGUAGES = mapOf("iw" to "he", "in" to "id", "ji" to "yi")

    class Entry internal constructor(
        /** File name without extension: "layout-azerty-fr". */
        @JvmField val id: String,
        /** Locale as the upstream declares it: "fr", "en_US", "sr_ZZ". */
        @JvmField val locale: String,
        @JvmField val layoutName: String,
        /** True for the main layout of its locale. */
        @JvmField val primary: Boolean,
    ) {
        /** Label to show, computed by [parse]. */
        @JvmField
        var label: String? = null
    }

    /** Every layout, with its label, sorted by label. */
    suspend fun load(source: LayoutSource, names: LanguageNames): List<Entry> =
        parse(source.read(INDEX), names)

    /** The same, from the text of the index. */
    @JvmStatic
    fun parse(indexJson: String, names: LanguageNames): List<Entry> {
        val lArray = Json.parseToJsonElement(indexJson) as JsonArray
        val lEntries = ArrayList<Entry>(lArray.size)
        val lPerLocale = HashMap<String, Int>()
        for (lElement in lArray) {
            val lItem = lElement as JsonObject
            val lEntry = Entry(text(lItem, "id")!!, text(lItem, "locale")!!,
                text(lItem, "layoutName") ?: "", flag(lItem, "primary") ?: true)
            lEntries.add(lEntry)
            lPerLocale[lEntry.locale] = (lPerLocale[lEntry.locale] ?: 0) + 1
        }

        for (lEntry in lEntries) {
            val lLanguage = capitalize(names.displayName(languageTagOf(lEntry.locale)))
            // The name of the layout adds nothing when the language has only one.
            lEntry.label = if (lPerLocale.getValue(lEntry.locale) > 1)
                lLanguage + " — " + lEntry.layoutName else lLanguage
        }

        lEntries.sortWith { lA, lB -> names.compare(lA.label!!, lB.label!!) }
        return lEntries
    }

    /**
     * The layout that follows the language of the device: the exact locale, then the
     * language alone, preferring the main layout of the locale; failing that, FALLBACK.
     *
     * @param language the language of the device ("fr"), as Locale.getLanguage() gives it
     * @param country its country ("FR"), maybe empty
     */
    @JvmStatic
    fun resolveSystem(entries: List<Entry>, language: String, country: String): String {
        val lLanguage = normalizeLanguage(language)
        val lFull = lLanguage + "_" + country

        var lBest: Entry? = null
        var lBestScore = 0
        for (lEntry in entries) {
            val lEntryLanguage = normalizeLanguage(lEntry.locale.split("_")[0])
            var lScore = 0
            if (lEntry.locale == lFull) {
                lScore = 4
            } else if (lEntry.locale == lLanguage) {
                lScore = 3
            } else if (lEntryLanguage == lLanguage) {
                lScore = 2
            }
            if (lScore > 0 && lEntry.primary) {
                lScore += 10  // between layouts of the same language, the main one
            }
            if (lScore > lBestScore) {
                lBestScore = lScore
                lBest = lEntry
            }
        }
        return lBest?.id ?: FALLBACK
    }

    /** A BCP 47 tag for an upstream code ("sr_ZZ" = Serbian in the latin alphabet). */
    @JvmStatic
    fun languageTagOf(code: String): String {
        if (code == "sr_ZZ") {
            return "sr-Latn"
        }
        // Shavian: English in its own script (a script subtag, not a country).
        if (code == "en_Shaw") {
            return "en-Shaw"
        }
        val lParts = code.split("_")
        return if (lParts.size > 1) lParts[0] + "-" + lParts[1] else lParts[0]
    }

    private fun normalizeLanguage(language: String): String = LEGACY_LANGUAGES[language] ?: language

    /** Some languages give their name in lowercase ("français"). */
    private fun capitalize(text: String): String {
        if (text.isEmpty()) {
            return text
        }
        val lFirst = codePointAt(text, 0)
        return textOf(Unicode.toTitleCase(lFirst)) + text.substring(if (lFirst >= 0x10000) 2 else 1)
    }

    private fun text(item: JsonObject, name: String): String? = (item[name] as? JsonPrimitive)?.content

    private fun flag(item: JsonObject, name: String): Boolean? =
        when ((item[name] as? JsonPrimitive)?.content?.lowercase()) {
            "true" -> true
            "false" -> false
            else -> null
        }
}
