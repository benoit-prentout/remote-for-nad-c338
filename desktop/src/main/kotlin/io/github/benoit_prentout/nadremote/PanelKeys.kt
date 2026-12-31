package io.github.benoit_prentout.nadremote

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Up and down for the volume, M for mute, on the front panel only: never while typing, nor in the menu. Escape leaves the menu. */
class PanelKeys(private val amp: Amp, private val step: (Float) -> Unit, private val mute: () -> Unit, now: () -> Long) {
    private val pace = Pace(now)
    private var mDown = false // holding M must not switch the sound on and off

    /** True when the key was for us. */
    fun on(e: KeyEvent): Boolean {
        if (e.key == Key.M && e.type == KeyEventType.KeyUp) mDown = false
        if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isAltPressed || e.isMetaPressed) return false
        if (e.key == Key.Escape) return goBack()
        if (amp.menuOpen || ampStatus(amp.s, amp.connected) != AmpStatus.On) return false
        when (e.key) {
            Key.DirectionUp -> if (pace.allows(1f)) step(1f)
            Key.DirectionDown -> step(-1f)
            Key.M -> { if (!mDown) mute(); mDown = true }
            else -> return false
        }
        return true
    }
}
