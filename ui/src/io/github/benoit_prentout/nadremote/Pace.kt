package io.github.benoit_prentout.nadremote

import kotlin.math.sign
import kotlin.math.truncate

/** The shortest time between two steps up, whatever sends them. */
const val STEP_UP_MS = 80L

/** Holds back quick repeats on the way up, so that a flick or a held key cannot make the sound leap. Going down is always allowed. */
class Pace(private val now: () -> Long) {
    private var last: Long? = null
    fun allows(delta: Float): Boolean {
        if (delta <= 0f) return true
        val t = now()
        if (last?.let { t - it < STEP_UP_MS } == true) return false
        last = t
        return true
    }
}

/** Turns a mouse wheel or a trackpad into volume steps of 1 dB. */
class WheelSteps(now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private val pace = Pace(now)
    private var rest = 0f

    /** [scroll]: 1 for one notch down, less for a trackpad. Returns the dB to move by, 0 for none; at most 1 dB up at a time. */
    fun add(scroll: Float): Float {
        if (sign(scroll) != sign(rest)) rest = 0f
        rest += scroll
        val whole = truncate(rest + sign(rest) * 1e-4f) // ten times 0.1 is a little less than 1
        rest -= whole
        return when { whole > 0 -> -whole; whole < 0 && pace.allows(1f) -> 1f; else -> 0f }
    }
}
