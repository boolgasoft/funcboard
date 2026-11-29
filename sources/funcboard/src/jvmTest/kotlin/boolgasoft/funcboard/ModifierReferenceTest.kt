package boolgasoft.funcboard

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The actions of modifier-reference.txt replayed on the Kotlin ModifierState. The
 * file was written by the Java ModifierState (client 1.10.6.6): after each action, the
 * state it left; the Kotlin one must leave the same.
 */
class ModifierReferenceTest {

    private var mChanges = 0

    private fun state(state: ModifierState): String {
        val lSnap = state.snapshot()
        val lActive = NAMES.filter { state.isActive(it) }.joinToString("") { "$it," }
        val lLocked = NAMES.filter { state.isLocked(it) }.joinToString("") { "$it," }
        return "= shift=${state.shift()} ctrl=${state.ctrl()} alt=${state.alt()}" +
                " meta=${state.meta()} snap=${lSnap.shift},${lSnap.shiftOneShot}" +
                ",${lSnap.ctrl},${lSnap.alt},${lSnap.meta} mods=${lSnap.modifiers()}" +
                " special=${lSnap.specialKeyModifiers()} active=$lActive" +
                " locked=$lLocked changes=$mChanges"
    }

    @Test
    fun replaysTheJavaReference() {
        val lLines = javaClass.getResourceAsStream("/modifier-reference.txt")!!
            .bufferedReader(Charsets.UTF_8).readLines()
        var lState = ModifierState()
        var lChecked = 0
        for ((lIdx, lLine) in lLines.withIndex()) {
            when {
                lLine.startsWith("== ") -> {
                    lState = ModifierState()
                    mChanges = 0
                    lState.setOnChange { mChanges++ }
                }
                lLine.startsWith("= ") -> {
                    assertEquals(lLine, state(lState), "line ${lIdx + 1}")
                    lChecked++
                }
                else -> {
                    val lParts = lLine.split(' ')
                    when (lParts[0]) {
                        "tapShift" -> lState.tapShift(lParts[1].toLong())
                        "lockShift" -> lState.lockShift()
                        "togglePage" -> lState.togglePage()
                        "clearShift" -> lState.clearShift()
                        "tapCtrl" -> lState.tapCtrl()
                        "tapAlt" -> lState.tapAlt()
                        "tapMeta" -> lState.tapMeta()
                        "consume" -> lState.consume()
                        "reset" -> lState.reset()
                        else -> error("Unknown action: $lLine")
                    }
                }
            }
        }
        assertEquals(80 * 26, lChecked, "states checked")
    }

    companion object {
        private val NAMES = listOf("shift", "ctrl", "alt", "meta", "page")
    }
}
