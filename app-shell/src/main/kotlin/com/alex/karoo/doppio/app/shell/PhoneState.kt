package com.alex.karoo.doppio.app.shell

/**
 * How far the link to a phone is while the page On your phone is open (KE-238). The page shows one
 * thing for each.
 */
sealed interface PhoneState {
    /** The Karoo is on no Wi-Fi yet: it may be joining one. */
    data object Looking : PhoneState

    /** A phone had the link, and the Wi-Fi under it went. Once it is back, the phone goes on. */
    data object Dropped : PhoneState

    /** The Karoo is making its own Wi-Fi, which takes some seconds. */
    data object Making : PhoneState

    /**
     * A phone can open a link that begins with [base]: on the Wi-Fi the Karoo is on or, with
     * [join], on its own, which a phone joins with [join] as a QR code. [joined]: one has. [step]:
     * what the page shows of it. [quiet]: linked, but nothing was heard of the phone for a while.
     * [ownFailed]: the rider wanted the Karoo's own Wi-Fi, and it could not be made. [met]: a phone
     * has a page of this link, also while a code is shown for another one.
     */
    data class Up(
        val base: String,
        val step: PhoneStep,
        val join: String? = null,
        val joined: Boolean = false,
        val quiet: Boolean = false,
        val ownFailed: Boolean = false,
        val met: Boolean = false,
    ) : PhoneState

    /**
     * There is no Wi-Fi, or not one the rider wants, and the Karoo's own needs their OK. [no]: they
     * have refused it already.
     */
    data class NeedsOk(val no: PhoneRefusal? = null) : PhoneState

    /** As [NeedsOk], and allowed, but Android's Location is off, without which it makes none. */
    data object LocationOff : PhoneState

    /** The Wi-Fi radio is off, as during a ride. */
    data object WifiOff : PhoneState

    /** The Karoo is on no Wi-Fi and could not make its own. */
    data object Failed : PhoneState

    /** The rider has closed the link on the phone. */
    data object Ended : PhoneState
}

/** The rider's no to the location, without which the Karoo makes no Wi-Fi. */
enum class PhoneRefusal {
    /** Android asks once more. */
    ONCE,

    /** Android asks no more: only its settings can allow it. */
    FOR_GOOD,
}

/** What the page shows of a link that is up. */
enum class PhoneStep {
    /** The first of two codes: the Karoo's own Wi-Fi. */
    JOIN,

    /** The code of the link itself. */
    SCAN,

    /** A phone has the page: no code, but what goes on. */
    LINKED,

    /** The question whether to stop, before the rider leaves [LINKED]. */
    ASK,
}

/** What a press on the page On your phone asks for. */
interface PhoneAsks {
    /** From now on the Karoo's own Wi-Fi, also while it is on another one. */
    fun ownWifi()

    /** Turns to another [step] of a link that is up. */
    fun show(step: PhoneStep)

    /** Opens Android's question that [PhoneState.NeedsOk] waits for, or its settings. */
    fun allow()

    /** Opens Android's page with the switch that [PhoneState.LocationOff] misses. */
    fun openLocation()

    /** After [PhoneState.Ended] or [PhoneState.Failed]: the link again, from the start. */
    fun again()
}
