package boolgasoft.funcboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.jvm.JvmStatic

/** Where the layout files come from: FuncboardLayouts in an app, the disk in tests. */
fun interface LayoutSource {
    /** The text of the file [name] (without ".json"); LayoutNotFoundException if there is none. */
    suspend fun read(name: String): String
}

/** No layout file of that name. */
class LayoutNotFoundException(name: String) : Exception("No layout file: $name")

/** A layout file that does not follow the format. */
class LayoutFormatException(message: String) : Exception(message)

/**
 * Reads a layout or panel file and resolves it for a given set of settings.
 *
 * The variants are resolved here, once, and not at rendering time: the engine must not
 * have to know the settings.
 *
 * See sources/funcboard/tools/FORMAT.md for the grammar.
 */
object KeyboardLoader {

    /**
     * @param name file name without extension, e.g. "layout-azerty-fr"
     * @param activeSettings active tokens for the "when" of the files. Only "platformMac"
     *                       exists (server on macOS): the digit row and the extra
     *                       characters are always shown, with no setting.
     */
    suspend fun load(source: LayoutSource, name: String, activeSettings: Set<String>?): KeyboardDef =
        parse(source.read(name), name, activeSettings)

    /** The same, from the text of the file. */
    @JvmStatic
    @Throws(LayoutFormatException::class)
    fun parse(json: String, name: String, activeSettings: Set<String>?): KeyboardDef {
        val lRoot = Json.parseToJsonElement(json).asObject()

        val lFormat = lRoot.optInt("format", 0)
        if (lFormat != 1) {
            throw LayoutFormatException("Unsupported layout format: $lFormat (1 expected) in $name")
        }

        val lSettings = activeSettings ?: emptySet()

        val lRows = ArrayList<List<KeyDef>>()
        for (lRow in lRoot.getArray("rows")) {
            val lKeys = resolveRow(lRow.asObject(), lSettings)
            if (lKeys != null) {
                lRows.add(lKeys)
            }
        }

        val lStyle = lRoot.optObject("style")
        val lRowHeightDp = lStyle?.optDouble("rowHeightDp", 0.0)?.toFloat() ?: 0f

        return KeyboardDef(
            lRoot.optString("kind", "layout"),
            lRoot.optString("id", name),
            lRoot.optString("label", name),
            lRows,
            lRowHeightDp,
            if (lRoot.containsKey("symbols")) lRoot.getString("symbols") else null,
            languageOf(lRoot.optString("locale", "")))
    }

    /** Shortcut: the settings as a set, for one-off calls. */
    @JvmStatic
    fun settingsOf(vararg names: String): Set<String> = names.toHashSet()

    /**
     * The language of a "locale" field (fr, en_US, sr_ZZ, en_Shaw): only the language
     * counts, it is what decides the capitals.
     */
    private fun languageOf(locale: String): String = locale.split("_")[0].lowercase()

    /** The keys of the row, or null if it must not be shown. */
    private fun resolveRow(row: JsonObject, settings: Set<String>): List<KeyDef>? {
        // Conditional row: "when" at the row level.
        if (row.containsKey("when") && !row.containsKey("variants")) {
            if (!conditionsMet(row.getValue("when"), settings)) {
                return null
            }
        }

        if (row.containsKey("variants")) {
            // The FIRST variant whose conditions are all true is kept, hence the order of
            // the file: from the most specific to the least.
            for (lVariantElement in row.getArray("variants")) {
                val lVariant = lVariantElement.asObject()
                if (lVariant.optBoolean("default", false)
                    || conditionsMet(lVariant.getValue("when"), settings)) {
                    return parseKeys(lVariant.getArray("keys"))
                }
            }
            return null
        }

        return parseKeys(row.getArray("keys"))
    }

    /** "when" accepts a single string or an array; all must be active. */
    private fun conditionsMet(`when`: JsonElement, settings: Set<String>): Boolean {
        if (`when` is JsonPrimitive && `when`.isString) {
            return settings.contains(`when`.content)
        }
        if (`when` !is JsonArray) {
            throw LayoutFormatException("\"when\" is neither a string nor an array")
        }
        return `when`.all { settings.contains(it.asText()) }
    }

    private fun parseKeys(keys: JsonArray): List<KeyDef> = keys.map { parseKey(it.asObject()) }

    private fun parseKey(key: JsonObject): KeyDef {
        // Widths are decided by the engine (KeyWidths): a file that still carries some
        // dates from before, and saying so is better than ignoring it silently.
        if (key.containsKey("w")) {
            throw LayoutFormatException("Field \"w\" refused: widths are decided by the engine,"
                    + " not by the file (see FORMAT.md)")
        }
        // A variant is written short ("a") or long ({"key": "esc", "label": "Esc"}): a
        // variant is a key.
        val lMore = if (key.containsKey("more")) key.getArray("more").map { keyOrCharacter(it) } else null

        // The key with Shift, when it is not a plain capital. Same syntax as a variant:
        // short ("O") or long ({"c": ...}).
        val lShifted = if (key.containsKey("shift")) keyOrCharacter(key.getValue("shift")) else null

        return KeyDef(
            if (key.containsKey("c")) key.getString("c") else null,
            if (key.containsKey("key")) key.getString("key") else null,
            lMore,
            if (key.containsKey("hint")) key.getString("hint") else null,
            if (key.containsKey("nav")) key.getString("nav") else null,
            if (key.containsKey("icon")) key.getString("icon") else null,
            if (key.containsKey("label")) key.getString("label") else null,
            key.optBoolean("repeat", false),
            lShifted)
    }

    private fun keyOrCharacter(entry: JsonElement): KeyDef =
        if (entry is JsonObject) parseKey(entry) else KeyDef.ofCharacter(entry.asText())

    // --- JSON, read as Android's org.json did -------------------------------------------

    private fun JsonElement.asObject(): JsonObject =
        this as? JsonObject ?: throw LayoutFormatException("Object expected")

    private fun JsonObject.getArray(name: String): JsonArray =
        this[name] as? JsonArray ?: throw LayoutFormatException("Array expected: $name")

    private fun JsonObject.getValue(name: String): JsonElement =
        this[name] ?: throw LayoutFormatException("Missing: $name")

    private fun JsonObject.optObject(name: String): JsonObject? = this[name] as? JsonObject

    /** As String.valueOf on an org.json value: a number or a boolean becomes its text. */
    private fun JsonElement.asText(): String = when (this) {
        is JsonNull -> "null"
        is JsonPrimitive -> content
        else -> toString()
    }

    /** As getString: numbers are turned into text, and so is null ("null"). */
    private fun JsonObject.getString(name: String): String = getValue(name).asText()

    private fun JsonObject.optString(name: String, fallback: String): String {
        val lValue = this[name] ?: return fallback
        return lValue.asText()
    }

    private fun JsonObject.optInt(name: String, fallback: Int): Int {
        val lValue = this[name] as? JsonPrimitive ?: return fallback
        return lValue.content.toDoubleOrNull()?.toInt() ?: fallback
    }

    private fun JsonObject.optDouble(name: String, fallback: Double): Double {
        val lValue = this[name] as? JsonPrimitive ?: return fallback
        return lValue.content.toDoubleOrNull() ?: fallback
    }

    private fun JsonObject.optBoolean(name: String, fallback: Boolean): Boolean {
        val lValue = this[name] as? JsonPrimitive ?: return fallback
        return when (lValue.content.lowercase()) {
            "true" -> true
            "false" -> false
            else -> fallback
        }
    }
}
