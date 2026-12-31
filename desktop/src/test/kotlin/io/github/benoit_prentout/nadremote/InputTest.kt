package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class InputTest {
    @get:Rule val ui = createComposeRule()
    private var time = 0L
    private val log = mutableListOf<String>()
    private val n = { _: Any -> }
    private val actions = Actions({ log += "step $it" }, { log += "move $it" }, n, n, { k, v -> log += "$k=$v" }, n, {}, { h, _ -> log += "connect $h" }, {}, n, n, n, n, n, {}, {}, n, n)

    private fun amp(vararg s: Pair<String, String>, connected: Boolean = true) = Amp().apply {
        this.s.putAll(mapOf("Power" to "On", "Volume" to "-30.0", "Source" to "TV", "Mute" to "Off") + s); this.connected = connected; shownVolume = -30f; phoneKeys = false
    }

    private fun show(amp: Amp): Amp {
        val keys = PanelKeys(amp, step = { log += "step $it" }, mute = { log += "mute" }, now = { time })
        ui.setContent { FacadeTheme(FinishChoice.Graphite) { Box(Modifier.size(420.dp, 820.dp).onPreviewKeyEvent(keys::on)) { App(amp, actions) } } }
        return amp
    }
    private fun press(first: Key) = keys(listOf(first))
    private fun keys(k: List<Key>) { k.forEach { key -> ui.onRoot().performKeyInput { pressKey(key) } }; ui.waitForIdle() }
    /** Something of the screen has the focus, as after a first Tab. */
    private fun focus() = press(Key.Tab)

    // The way up is slow, the way down is not

    @Test fun aTrackpadFlingRisesSlowly() {
        val w = WheelSteps { time }; var up = 0f
        for (i in 0 until 100) { time = i * 4L; up += w.add(-1f) }
        assertTrue(up in 1f..6f, "$up dB")
    }
    @Test fun oneBigJumpIsOneStepUp() { assertEquals(1f, WheelSteps { time }.add(-12f)) }
    @Test fun fineScrollAddsUp() { val w = WheelSteps { time }; assertEquals(1f, (1..10).map { time += 100; w.add(-0.1f) }.sum()) }
    @Test fun turningBackStartsAfresh() { val w = WheelSteps { time }; w.add(-0.9f); assertEquals(0f, w.add(0.5f)); assertEquals(-1f, w.add(0.5f)) }
    @Test fun goingDownIsNeverSlowed() { val w = WheelSteps { time }; assertEquals(-5f, (1..5).map { time += 10; w.add(1f) }.sum()) }

    @Test fun aHeldArrowRisesSlowly() {
        show(amp()); focus()
        repeat(30) { time += 33; press(Key.DirectionUp) }
        assertTrue(log.size in 8..13, "${log.size} steps in 1 s"); assertTrue(log.all { it == "step 1.0" })
    }

    // Keys

    @Test fun arrowsAndM() {
        show(amp()); focus()
        keys(listOf(Key.DirectionDown, Key.DirectionUp, Key.M))
        assertEquals(listOf("step -1.0", "step 1.0", "mute"), log)
    }
    @Test fun shortcutsOfTheSystemAreLeftAlone() {
        show(amp()); focus()
        ui.onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.M); pressKey(Key.DirectionUp) } }
        assertEquals(emptyList(), log)
    }
    @Test fun nothingInStandby() { show(amp("Power" to "Off")); focus(); keys(listOf(Key.DirectionDown, Key.M)); assertEquals(emptyList(), log) }
    @Test fun nothingWithoutConnection() { show(amp(connected = false)); focus(); keys(listOf(Key.DirectionDown, Key.M)); assertEquals(emptyList(), log) }
    @Test fun nothingInTheMenuAndEscapeClosesIt() {
        val amp = show(amp())
        ui.onNodeWithContentDescription("Settings").performClick(); ui.waitForIdle(); focus()
        keys(listOf(Key.DirectionDown, Key.M)); assertEquals(emptyList(), log)
        press(Key.Escape); ui.onNodeWithContentDescription("Volume").assertExists()
        focus(); press(Key.M); assertEquals(listOf("mute"), log); assertEquals(false, amp.menuOpen)
    }
    @Test fun typingInTheAddressFieldSendsNothing() {
        show(Amp())
        val field = ui.onNode(hasSetTextAction()); field.performClick()
        field.performKeyInput { pressKey(Key.M); pressKey(Key.DirectionUp) }; ui.waitForIdle()
        assertEquals(emptyList(), log)
    }

    // Wheel

    @Test fun wheelOverTheKnob() {
        show(amp())
        ui.onNodeWithContentDescription("Volume").performMouseInput { moveTo(center); scroll(1f); scroll(-1f) }
        ui.waitForIdle(); assertEquals(listOf("step -1.0", "step 1.0"), log)
    }
    @Test fun wheelInStandbyDoesNothing() {
        show(amp("Power" to "Off"))
        ui.onNodeWithContentDescription("Volume").performMouseInput { moveTo(center); scroll(1f) }
        ui.waitForIdle(); assertEquals(emptyList(), log)
    }

    // Outline of the keyboard's place

    private fun picture(button: String) = ui.onNodeWithContentDescription(button).captureToImage().toPixelMap().let { m -> (0 until m.width).map { m[it, m.height / 2] } + (0 until m.height).map { m[m.width / 2, it] } }
    @Test fun outlineOnlyForTheKeyboard() {
        val amp = show(amp()); val power = picture("Power"); val settings = picture("Settings")
        ui.onNodeWithContentDescription("Power").performMouseInput { click() }; ui.mainClock.advanceTimeBy(500); ui.waitForIdle()
        assertEquals(power, picture("Power"), "after a click")
        focus(); assertNotEquals(settings, picture("Settings"), "after Tab, on the next button"); assertEquals(power, picture("Power"))
        press(Key.Enter); assertEquals(listOf("Power=Off"), log); assertEquals(true, amp.menuOpen)
    }
}
