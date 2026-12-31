package io.github.benoit_prentout.nadremote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StringsTest {
    @Test fun french() = assertEquals("Augmenter le volume", textOf(R.string.cd_volume_up, "fr"))
    @Test fun english() = assertEquals("Volume up", textOf(R.string.cd_volume_up, "en"))
    @Test fun panelPrintsAreNeverTranslated() { for (l in listOf("en", "fr")) assertEquals("MUTE", textOf(R.string.panel_mute, l)) }
    @Test fun arguments() = assertTrue("-20 dB" in textOf(R.string.volume_limit_fmt, "fr", -20))
    @Test fun nothingLeftEscaped() {
        assertEquals("Détection d'entrée", textOf(R.string.autosense, "fr"))
        for (l in listOf("en", "fr")) for (id in 0 until TEXT_COUNT) assertFalse(Regex("""\\|&\w+;""").containsMatchIn(textOf(id, l)), textOf(id, l))
    }
    @Test fun systemLanguage() { assertEquals("fr", languageFor("system", "fr")); assertEquals("en", languageFor("system", "de")); assertEquals("fr", languageFor("fr", "en")) }
}
