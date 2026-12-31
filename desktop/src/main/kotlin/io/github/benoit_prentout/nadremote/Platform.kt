package io.github.benoit_prentout.nadremote

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import java.util.Locale

// What the shared screens (ui/src) need from the computer. The Android app has its own version of these functions.

/** The language on screen, "en" or "fr". */
var language by mutableStateOf("en")

/** [chosen] in the menu ("system", "en" or "fr"), with [system] the computer's own language. */
fun languageFor(chosen: String, system: String): String = if ((if (chosen == "system") system else chosen) == "fr") "fr" else "en"

fun textOf(id: Int, language: String, vararg args: Any): String {
    val text = (if (language == "fr") TEXTS_FR else TEXTS_EN)[id]
    return if (args.isEmpty()) text else text.format(Locale.forLanguageTag(language), *args)
}

@Composable fun stringResource(id: Int, vararg args: Any): String = textOf(id, language, *args)

/** What Escape does; the last one on screen wins. */
private val backs = mutableListOf<() -> Unit>()
fun goBack(): Boolean = backs.lastOrNull()?.let { it(); true } ?: false

@Composable
fun BackHandler(onBack: () -> Unit) {
    val now by rememberUpdatedState(onBack)
    DisposableEffect(Unit) { val back = { now() }; backs += back; onDispose { backs -= back } }
}

@Composable fun animationsOn(): Boolean = true

fun imageOf(argb: IntArray, side: Int): ImageBitmap =
    BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB).apply { setRGB(0, 0, side, side, argb, 0, side) }.toComposeImageBitmap()
