package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.UiCtx

/**
 * The spoken-text builders: one per kind of control, so a kind is spoken the same way on every
 * screen. Each gives label, state, role, then position, in that order. Their words come from
 * [UiCtx.texts]; the builders hold none.
 */
object Speak {
    /** A button: [label], no state. */
    fun button(label: String): Spoken = Spoken(label, null, SpokenRole.BUTTON)

    /** A heading. */
    fun heading(label: String): Spoken = Spoken(label, null, SpokenRole.HEADING)

    /** A text that is read in order, not a stop. */
    fun text(label: String): Spoken = Spoken(label, null, SpokenRole.TEXT)

    /** A picture or an example. */
    fun image(label: String): Spoken = Spoken(label, null, SpokenRole.IMAGE)

    /**
     * One choice of a list or a control: [state] when given (why it is unavailable), else the
     * selected word while [selected]. [position] from one of the position templates.
     */
    fun option(
        ui: UiCtx,
        label: String,
        selected: Boolean,
        position: String?,
        state: String? = null,
    ): Spoken = Spoken(
        label,
        state ?: ui.texts.selected.takeIf { selected },
        SpokenRole.OPTION,
        position,
    )

    /** A switch: on or off, or [unavailable] when it cannot change here. */
    fun switch(ui: UiCtx, label: String, on: Boolean, unavailable: String? = null): Spoken =
        Spoken(
            label,
            unavailable ?: if (on) ui.texts.stateOn else ui.texts.stateOff,
            SpokenRole.SWITCH,
        )

    /** A section header that folds: its name and count, open or folded. */
    fun section(ui: UiCtx, name: String, count: String, open: Boolean): Spoken = Spoken(
        ui.texts.joinComma(name, count),
        if (open) ui.texts.expanded else ui.texts.collapsed,
        SpokenRole.BUTTON,
    )

    /** A plain band: a heading with its name, and its count when it has one. */
    fun band(ui: UiCtx, name: String, count: String?): Spoken =
        heading(count?.let { ui.texts.joinComma(name, it) } ?: name)

    /** Category chip [k] of [n], counted from 1; [picked] when it is the filter. */
    fun chip(ui: UiCtx, name: String, k: Int, n: Int, picked: Boolean): Spoken = Spoken(
        name,
        ui.texts.shownAlone.takeIf { picked },
        SpokenRole.BUTTON,
        ui.texts.positionCategory(k, n),
    )
}
