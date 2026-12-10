package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId

/**
 * A page of the app that opens straight from outside it, by the intent action
 * `<package name>.<suffix>`: the Control Center cards ask for them (`ride.DrawerCards`).
 * `MainActivity` opens the page alone, the bottom of its stack, so ◀ closes Doppio and the rider
 * is back where they were (owner, 2026-12-10, KE-113). [title] names the page on its card.
 *
 * The actions are declared on `MainActivity` in the manifest and frozen in `ids.lock` (family
 * `action`): a suffix never changes.
 */
enum class PageLink(val suffix: String, val title: StringId) {
    FIELDS("OPEN_FIELDS", StringIds.FIELDS),
    STYLE("OPEN_STYLE", StringIds.STYLE),
    SETTINGS("OPEN_SETTINGS", StringIds.SETTINGS),
    ;

    /** The intent action of this page for the app [packageName]. */
    fun action(packageName: String): String = "$packageName.$suffix"

    companion object {
        /** The page [action] asks for, or `null` when it is none of them. */
        fun of(action: String?, packageName: String): PageLink? =
            entries.firstOrNull { it.action(packageName) == action }
    }
}
