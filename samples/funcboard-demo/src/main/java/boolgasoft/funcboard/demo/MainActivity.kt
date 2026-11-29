package boolgasoft.funcboard.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import boolgasoft.funcboard.JvmLanguageNames
import boolgasoft.funcboard.KeyModifiers
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardEngine
import boolgasoft.funcboard.KeyboardLoader
import boolgasoft.funcboard.LayoutCatalog
import boolgasoft.funcboard.OnKeyboardListener
import boolgasoft.funcboard.compose.Funcboard
import boolgasoft.funcboard.compose.FuncboardLayouts
import boolgasoft.funcboard.compose.FuncboardState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                DemoScreen()
            }
        }
    }
}

/** The panels of a layout: its letters, its symbols if it has some, the special keys. */
private class Panels(val letters: KeyboardDef, val symbols: KeyboardDef?, val special: KeyboardDef)

private suspend fun readPanels(id: String, settings: Set<String>?): Panels = withContext(Dispatchers.Default) {
    val lSource = FuncboardLayouts.source
    val lLetters = KeyboardLoader.load(lSource, id, settings)
    Panels(lLetters, lLetters.symbols?.let { KeyboardLoader.load(lSource, it, settings) },
        KeyboardLoader.load(lSource, "panel-special", settings))
}

/** What the modifiers held with a key look like: Ctrl + C shows ^C. */
private fun prefix(modifiers: Int): String = buildString {
    if (modifiers and KeyModifiers.META != 0) append("Meta+")
    if (modifiers and KeyModifiers.ALT != 0) append("Alt+")
    if (modifiers and KeyModifiers.SHIFT != 0) append("Shift+")
    if (modifiers and KeyModifiers.CTRL != 0) append("^")
}

@Composable
private fun DemoScreen() {
    val lKeyboard = remember { FuncboardState() }
    var lText by remember { mutableStateOf("") }
    var lCatalog by remember { mutableStateOf<List<LayoutCatalog.Entry>>(emptyList()) }
    var lLayoutId by remember { mutableStateOf<String?>(null) }
    var lPanels by remember { mutableStateOf<Panels?>(null) }
    var lMac by remember { mutableStateOf(false) }
    var lImeSwitch by remember { mutableStateOf(false) }
    // There is no input method behind this demo: the long press only changes the sign.
    var lImeNative by remember { mutableStateOf(false) }

    LaunchedEffect(lKeyboard) {
        lKeyboard.setOnKeyboardListener(object : OnKeyboardListener {
            override fun onCharacter(codePoint: Int, modifiers: Int) {
                val lCharacter = String(Character.toChars(codePoint))
                lText += prefix(modifiers) +
                        if (modifiers and KeyModifiers.CTRL != 0) lCharacter.uppercase() else lCharacter
            }

            override fun onSpecialKey(keyName: String, modifiers: Int) {
                when {
                    keyName == KeyboardEngine.IME_SWITCH -> {
                        lImeNative = !lImeNative
                        lText += if (lImeNative) "[input method: hangul]" else "[input method: latin]"
                    }
                    modifiers != 0 -> lText += "[${prefix(modifiers)}$keyName]"
                    keyName == "backspace" ->
                        lText = lText.substring(0, lText.offsetByCodePoints(lText.length, if (lText.isEmpty()) 0 else -1))
                    keyName == "enter" -> lText += "\n"
                    keyName == "space" -> lText += " "
                    else -> lText += "[$keyName]"
                }
            }

            override fun onModifiersAlone(modifiers: Int) {
                lText += "[${prefix(modifiers)}]"
            }

            override fun onModeKey(keyName: String) {
                val lShown = lPanels ?: return
                val lPanel = when (keyName) {
                    "panel" -> lShown.special
                    "symbols" -> lShown.symbols ?: return
                    else -> lShown.letters
                }
                lKeyboard.show(lPanel, lShown.letters.language, listOf(lShown.letters, lShown.symbols, lShown.special))
            }
        })
        val lEntries = withContext(Dispatchers.Default) {
            LayoutCatalog.load(FuncboardLayouts.source, JvmLanguageNames(Locale.getDefault()))
        }
        lCatalog = lEntries
        val lDevice = Locale.getDefault()
        lLayoutId = LayoutCatalog.resolveSystem(lEntries, lDevice.language, lDevice.country)
    }

    LaunchedEffect(lLayoutId, lMac) {
        val lId = lLayoutId ?: return@LaunchedEffect
        val lRead = readPanels(lId, if (lMac) KeyboardLoader.settingsOf("platformMac") else null)
        lPanels = lRead
        lKeyboard.show(lRead.letters, lRead.letters.language, listOf(lRead.letters, lRead.symbols, lRead.special))
    }

    // The sign says where the switch leads.
    LaunchedEffect(lImeSwitch, lImeNative) {
        lKeyboard.setImeSwitch(if (!lImeSwitch) null else if (lImeNative) "A" else "가")
    }

    // systemBarsPadding: from Android 15 the app is drawn under the system bars (edge to edge)
    Column(Modifier.fillMaxSize().background(Color.White).systemBarsPadding()) {
        Box(Modifier.fillMaxWidth().weight(1f).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(lText.ifEmpty { "Type on the keyboard. Ctrl, then C, shows ^C." },
                color = if (lText.isEmpty()) Color.Gray else Color.Black, fontFamily = FontFamily.Monospace)
        }
        LayoutChoice(lCatalog, lLayoutId) { lLayoutId = it }
        Option("Mac keyboard", lMac) { lMac = it }
        Option("Input method switch", lImeSwitch) { lImeSwitch = it }
        Funcboard(lKeyboard, Modifier.fillMaxWidth().background(Color(0xFF61677A)),
            contentPadding = PaddingValues(4.dp))
    }
}

@Composable
private fun Option(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.Gray, maxLines = 1, softWrap = false)
        Switch(checked, onChange)
    }
}

@Composable
private fun LayoutChoice(catalog: List<LayoutCatalog.Entry>, current: String?, onChosen: (String) -> Unit) {
    var lOpen by remember { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Keyboard layout", color = Color.Gray, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(12.dp))
        Box {
            OutlinedButton(onClick = { lOpen = true }) {
                Text(catalog.firstOrNull { it.id == current }?.label ?: current ?: "",
                    Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("  ▾")
            }
            DropdownMenu(expanded = lOpen, onDismissRequest = { lOpen = false }) {
                for (lEntry in catalog) {
                    DropdownMenuItem(text = { Text(lEntry.label ?: lEntry.id) }, onClick = {
                        lOpen = false
                        onChosen(lEntry.id)
                    })
                }
            }
        }
    }
}
