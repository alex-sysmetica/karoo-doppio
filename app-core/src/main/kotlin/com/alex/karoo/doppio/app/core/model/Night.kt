package com.alex.karoo.doppio.app.core.model

/**
 * When Doppio's own pages wear their night colours. Stored by its name, as every enum: the class
 * name and the constant names are permanent, and a build that does not know a name reads the
 * default. A third way, night together with the Karoo, starts with a constant here; [NightRule]
 * says what else it needs.
 */
enum class NightMode { OFF, ON }

/**
 * The one rule for the night colours of the app's own pages (KE-176). No other class reads
 * [AppSettings.nightMode] to choose a colour, a picture or an example field's theme.
 *
 * A ride field has nothing to do with it: a field on a ride page is light or dark as the Karoo's
 * In-Ride Appearance says, whatever the app wears. So night mode never touches the process's own
 * day and night setting, which is where the ride field reads the Karoo's.
 *
 * The Karoo has no night mode for its own pages and apps. Once it has one, what it says becomes
 * a second value of [night], given by its two callers, and the switch in Settings becomes a
 * choice of three.
 */
object NightRule {
    /** Whether the app's pages are in night colours. */
    fun night(app: AppSettings): Boolean = app.nightMode == NightMode.ON
}
