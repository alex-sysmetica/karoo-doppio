package com.alex.karoo.doppio.app.core.model

/**
 * When Doppio's own pages wear their night colours: never, always, or with the Karoo, so while its
 * ride pages are dark. In the order Settings offers them. Stored by its name, as every enum: the
 * class name and the constant names are permanent, and a build that does not know a name reads the
 * default.
 */
enum class NightMode { OFF, ON, KAROO }

/**
 * The one rule for the night colours of the app's own pages (KE-176). No other class reads
 * [AppSettings.nightMode] to choose a colour, a picture or an example field's theme. Only the
 * window the system draws before the app runs goes by the way itself (`NightWindow`), as the rule
 * cannot be asked yet.
 *
 * The Karoo makes its ride pages light or dark by its In-Ride Appearance, and a ride field goes
 * with them whatever the app wears. [NightMode.KAROO] gives the pages the same answer, so a tap on
 * a dark ride field opens a dark page. It only reads the Karoo's setting: night mode never touches
 * the process's own day and night, which is where the ride field reads the Karoo's.
 */
object NightRule {
    /** Whether the app's pages are in night colours; [karoo]: the Karoo's ride pages are. */
    fun night(app: AppSettings, karoo: Boolean): Boolean = when (app.nightMode) {
        NightMode.OFF -> false
        NightMode.ON -> true
        NightMode.KAROO -> karoo
    }
}
