package com.alex.karoo.doppio.app.core.model

/**
 * The rider's answer to Light or dark app? (KE-176), in the order the page offers them: [AUTO], as
 * the ride pages are in a ride and by [NightIdle] without one; [LIGHT] and [DARK], day and night.
 * Stored by its name, as every enum: the class name and the constant names are permanent, and a
 * build that does not know a name reads the default.
 */
enum class NightMode { AUTO, LIGHT, DARK }

/**
 * What [NightMode.AUTO] does while no ride is active, in the order its strip offers it: dark while
 * the sun is down, or light or dark day and night. Kept while another way is picked. Stored by its
 * name, as [NightMode].
 */
enum class NightIdle { SUNSET, LIGHT, DARK }

/**
 * What the pages' look can hang on, at one moment. [riding]: a ride is active, paused or not.
 * [karoo]: the Karoo's ride pages are dark. [sunDown]: the sun is down where the Karoo is.
 */
data class NightNow(
    val riding: Boolean = false,
    val karoo: Boolean = false,
    val sunDown: Boolean = false,
)

/**
 * The one rule for the night colours of the app's own pages (KE-176). No other class reads
 * [AppSettings.nightMode] to choose a colour, a picture or an example field's theme.
 *
 * The Karoo makes its ride pages light or dark by its In-Ride Appearance, and a ride field goes
 * with them whatever the app wears. In a ride [NightMode.AUTO] gives the pages the same answer, so
 * a tap on a dark ride field opens a dark page. It only reads the Karoo's setting: the app's look
 * never touches the process's own day and night, which is where the ride field reads the Karoo's.
 */
object NightRule {
    /** Whether the app's pages are in night colours, as things are [now]. */
    fun night(app: AppSettings, now: NightNow): Boolean = when (app.nightMode) {
        NightMode.AUTO -> if (now.riding) now.karoo else idle(app.nightIdle, now)
        NightMode.LIGHT -> false
        NightMode.DARK -> true
    }

    /** Whether the answer can hang on the sun: only then does Doppio ask where the Karoo is. */
    fun bySun(app: AppSettings): Boolean =
        app.nightMode == NightMode.AUTO && app.nightIdle == NightIdle.SUNSET

    /** Whether the answer is the same at every moment. */
    fun fixed(app: AppSettings): Boolean = app.nightMode != NightMode.AUTO

    private fun idle(way: NightIdle, now: NightNow): Boolean = when (way) {
        NightIdle.SUNSET -> now.sunDown
        NightIdle.LIGHT -> false
        NightIdle.DARK -> true
    }
}
