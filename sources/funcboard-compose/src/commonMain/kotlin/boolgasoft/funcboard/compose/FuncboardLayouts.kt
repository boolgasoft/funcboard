package boolgasoft.funcboard.compose

import boolgasoft.funcboard.LayoutNotFoundException
import boolgasoft.funcboard.LayoutSource
import boolgasoft.funcboard.compose.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.MissingResourceException

/** The layouts the library comes with. */
object FuncboardLayouts {

    @OptIn(ExperimentalResourceApi::class)
    val source = LayoutSource { name ->
        try {
            Res.readBytes("files/layouts/$name.json").decodeToString()
        } catch (e: MissingResourceException) {
            throw LayoutNotFoundException(name)
        }
    }
}
