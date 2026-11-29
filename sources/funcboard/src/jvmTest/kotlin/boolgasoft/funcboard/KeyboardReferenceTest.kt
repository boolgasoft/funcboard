package boolgasoft.funcboard

import kotlinx.coroutines.runBlocking
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.TreeMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * What the keyboard computes for every file of the layouts, against what the Java
 * code computed before it moved to Kotlin (client 1.10.6.6). The Java text was 10 MB: only
 * the SHA-256 of each section is kept (keyboard-reference.sha256). The text the Kotlin
 * code writes is left in build/keyboard-reference.txt, to compare when a section differs.
 */
class KeyboardReferenceTest {

    private val mDir = File("../funcboard-compose/src/commonMain/composeResources/files/layouts")
    private val mSource = LayoutSource { File(mDir, "$it.json").readText(Charsets.UTF_8) }
    private val mPlain = HashMap<String, KeyboardDef>()

    private fun load(name: String, settings: Array<String>): KeyboardDef {
        if (settings.isEmpty()) {
            mPlain[name]?.let { return it }
        }
        val lDef = runBlocking { KeyboardLoader.load(mSource, name, KeyboardLoader.settingsOf(*settings)) }
        if (settings.isEmpty()) {
            mPlain[name] = lDef
        }
        return lDef
    }

    @Test
    fun matchesTheJavaReference() {
        val lText = StringBuilder()
        writeLayouts(lText)
        writeCatalog(lText)
        File("build").mkdirs()
        File("build/keyboard-reference.txt").writeText(lText.toString(), Charsets.UTF_8)

        val lExpected = LinkedHashMap<String, String>()
        javaClass.getResourceAsStream("/keyboard-reference.sha256")!!.bufferedReader(Charsets.UTF_8)
            .forEachLine { lLine ->
                val lTab = lLine.lastIndexOf('\t')
                lExpected[lLine.substring(0, lTab)] = lLine.substring(lTab + 1)
            }
        val lActual = sectionHashes(lText.toString())
        assertEquals(lExpected.keys.toList(), lActual.keys.toList(), "sections")
        val lDiffering = lExpected.keys.filter { lExpected[it] != lActual[it] }
        if (lDiffering.isNotEmpty()) {
            fail("${lDiffering.size} sections differ, first: ${lDiffering.take(5)}")
        }
    }

    private fun writeLayouts(out: StringBuilder) {
        val lAscii = (0x20 until 0x7F).toHashSet()
        val lNames = mDir.list()!!.filter { it.endsWith(".json") && it != "layouts-index.json" }
            .map { it.removeSuffix(".json") }.sorted()
        for (lName in lNames) {
            for (lSettings in SETTINGS) {
                val lDef = load(lName, lSettings)
                out.append("== ").append(lName).append(' ').append(lSettings.contentToString()).append('\n')
                val lCase = lDef.shiftCase()
                out.append("def kind=${q(lDef.kind)} id=${q(lDef.id)} label=${q(lDef.label)}" +
                        " rowHeightDp=${lDef.rowHeightDp} symbols=${q(lDef.symbols)}" +
                        " lang=${q(lDef.language)} shiftCase=${q(lCase)} rows=${lDef.rowCount()}\n")
                val lW13 = KeyWidths(lDef, KeyWidths.DEFAULT_MIN_SIDE_WIDTH)
                val lW15 = KeyWidths(lDef, 1.5f)
                out.append("grid ${lW13.gridWidth()} ${lW15.gridWidth()}\n")

                val lPanels = ArrayList<KeyboardDef?>()
                lPanels.add(lDef)
                if (lDef.kind == "layout") {
                    lPanels.add(lDef.symbols?.let { load(it, lSettings) })
                    lPanels.add(load("panel-special", lSettings))
                }
                val lCosts = KeyHints.reachCosts(lPanels)
                out.append("costs ${TreeMap(lCosts)}\n")

                for (lRow in 0 until lDef.rowCount()) {
                    out.append("row $lRow ${lW13.rowWidth(lRow)} ${lW15.rowWidth(lRow)}\n")
                    val lKeys = lDef.rows[lRow]
                    for (lIdx in lKeys.indices) {
                        val lKey = lKeys[lIdx]
                        out.append(" key ${key(lKey)}\n")
                        out.append("  w=${lW13.width(lRow, lIdx)} ${lW15.width(lRow, lIdx)}" +
                                " display=${q(lKey.displayLabel())}" +
                                " cps=${codePoints(lKey.codePoints())}" +
                                " icon=${q(KeyLabels.iconOf(lKey))}" +
                                " blank=${KeyLabels.isBlank(lKey)}" +
                                " tr=${q(KeyLabels.translate(lKey.displayLabel(), lDef.language))}" +
                                " dc=${q(KeyDef.onDottedCircle(lKey.character))}" +
                                " hintA=${q(KeyHints.hintFor(lKey, lCosts, null))}" +
                                " hintB=${q(KeyHints.hintFor(lKey, lCosts, lAscii))}\n")
                        val lShifted = lKey.withShift(lCase)
                        out.append("  shift=${key(lShifted)} display=${q(lShifted.displayLabel())}" +
                                " cps=${codePoints(lShifted.codePoints())}\n")
                        for (lVariant in lKey.more) {
                            val lUpper = lVariant.toUpperCase(lCase ?: "")
                            out.append("  var display=${q(lVariant.displayLabel())}" +
                                    " upper=${q(lUpper.displayLabel())}" +
                                    " cps=${codePoints(lVariant.codePoints())}\n")
                        }
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION") // Locale(String): the constructor Android has
    private fun writeCatalog(out: StringBuilder) {
        val lIndex = File(mDir, "layouts-index.json").readText(Charsets.UTF_8)
        for (lInterface in INTERFACES) {
            out.append("== catalog $lInterface\n")
            val lEntries = LayoutCatalog.parse(lIndex, JvmLanguageNames(Locale(lInterface)))
            for (lEntry in lEntries) {
                out.append("${lEntry.id} ${q(lEntry.locale)} ${q(lEntry.layoutName)} " +
                        "${lEntry.primary} ${q(lEntry.label)}\n")
            }
            for ((lLanguage, lCountry) in DEVICES) {
                // as Locale.getLanguage() gives it: the JVM may modernise an old code (iw)
                val lDevice = Locale(lLanguage, lCountry)
                out.append("system ${lLanguage}_$lCountry " +
                        LayoutCatalog.resolveSystem(lEntries, lDevice.language, lDevice.country) + "\n")
            }
        }
    }

    companion object {
        private val SETTINGS = arrayOf(arrayOf(), arrayOf("platformMac"))
        private val INTERFACES = arrayOf("fr", "en", "ar")
        private val DEVICES = listOf("fr" to "FR", "fr" to "CA", "en" to "US", "en" to "GB",
            "ar" to "EG", "ko" to "KR", "iw" to "IL", "he" to "IL", "sr" to "RS", "de" to "CH",
            "pt" to "BR", "zz" to "ZZ")

        fun q(text: String?): String = if (text == null) "~"
        else "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

        fun key(key: KeyDef?): String {
            if (key == null) {
                return "~"
            }
            return "{c=${q(key.character)} key=${q(key.special)} hint=${q(key.hint)}" +
                    " nav=${q(key.nav)} icon=${q(key.icon)} label=${q(key.label)}" +
                    " repeat=${key.repeat} shifted=${key(key.shifted)}" +
                    " more=[${key.more.joinToString(",") { key(it) }}]}"
        }

        fun codePoints(codePoints: IntArray): String =
            codePoints.joinToString(",", "[", "]") { Integer.toHexString(it) }

        /** The SHA-256 of each section, as the reference file holds them. */
        fun sectionHashes(text: String): LinkedHashMap<String, String> {
            val lResult = LinkedHashMap<String, String>()
            val lLines = text.split('\n').let { if (it.last().isEmpty()) it.dropLast(1) else it }
            var lName: String? = null
            val lBody = StringBuilder()
            fun close() {
                if (lName != null) {
                    lResult[lName!!.substring(3)] = sha256(lBody.toString())
                }
            }
            for (lLine in lLines) {
                if (lLine.startsWith("== ")) {
                    close()
                    lName = lLine
                    lBody.setLength(0)
                }
                if (lName != null) {
                    lBody.append(lLine).append('\n')
                }
            }
            close()
            return lResult
        }

        private fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
    }
}
