package com.alex.karoo.doppio.app.core.values

/** Whether a value gated on a finished lap (`Gate.LAP_DONE`) has a number yet. */
object LapGate {
    /**
     * True when the lap-number stream says 2 or more: one lap is done. `null`: the stream has
     * given no number. The stream is the source, not the lap event: it gives its state on
     * subscribe, so the gate is right after a restart in lap 5.
     */
    fun open(lapNumber: Double?): Boolean = lapNumber != null && lapNumber >= FIRST_WITH_A_LAST
}

/** The first lap that has a lap before it. */
private const val FIRST_WITH_A_LAST = 2.0
