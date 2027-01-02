package com.alex.karoo.doppio.app.core.field.colour

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.ColourTable

/**
 * Turns a [PaletteSpec] into the colour of every [ColourRole]. Pure and immutable.
 *
 * - Highlight gives the rider's colour to one part of a pair. Main: the main icons, the second
 *   value is grey. Secondary: the second value and its icon, the main icons and the name are in
 *   the text colour, or grey with Main name and icon Muted ([MainTone]).
 * - A single's icons have the rider's colour under both Highlights.
 * - The unset tile's glyph and hint are grey under both Highlights.
 * - A zone chip starts from the rider's colour, or from the second value's: see [ZoneTint]. So does
 *   a zone bar (KE-206), whose average line is grey under every setting. Heart rate and power zones
 *   have the same colours.
 * - In a drawer of the ride page a field has the colours of the dark theme, by day too: its ground
 *   is a dark blue or purple there (KE-230).
 *
 * [ground]: what the field paints behind itself. `null`: nothing, it stands on the Karoo's.
 */
class FieldPalette private constructor(
    private val text: Fill,
    private val name: Fill,
    private val mainIcon: Fill,
    private val singleIcon: Fill,
    private val idleIcon: Fill,
    private val secondary: Fill,
    private val cell: Fill,
    private val cardEdge: Fill,
    private val sign: SignColours,
    private val piece: PieceColours,
    private val dialTrack: Fill,
    private val unsetInk: Fill,
    private val recordDot: Fill,
    private val zones: ZoneChipColours,
    val ground: Fill?,
) {
    fun fill(role: ColourRole): Fill = when (role) {
        ColourRole.Text -> text
        ColourRole.Name -> name
        ColourRole.MainIcon -> mainIcon
        ColourRole.SingleIcon -> singleIcon
        ColourRole.IdleIcon -> idleIcon
        // The grey and the rider's colour as they are under both Highlights.
        is ColourRole.TapIcon -> plain(role.colour)
        ColourRole.RecordDot -> recordDot
        ColourRole.Warning -> WARNING
        ColourRole.WarningInk -> WARNING_INK
        ColourRole.Secondary -> secondary
        ColourRole.NameIcon -> if (name == mainIcon) secondary else name
        ColourRole.Cell -> cell
        ColourRole.CardEdge -> cardEdge
        ColourRole.Sign -> sign.fill
        ColourRole.SignRim -> sign.rim
        ColourRole.SignInk -> sign.ink
        ColourRole.PiecePage -> piece.page
        ColourRole.PieceField -> piece.field
        ColourRole.DialTrack -> dialTrack
        ColourRole.UnsetInk -> unsetInk
        is ColourRole.ZoneFill -> Fill.Solid(zones.fill(role.n, role.of))
        is ColourRole.ZoneRim -> Fill.Solid(zones.rim(role.n, role.of))
        is ColourRole.ZoneInk -> Fill.Solid(zones.ink(role.n, role.of))
        is ColourRole.ZoneMain -> Fill.Solid(zones.main(role.n, role.of))
        is ColourRole.ZoneRest -> Fill.Solid(zones.rest(role.n, role.of))
        ColourRole.ZoneOff -> Fill.Solid(zones.off)
        // The grey as it is under both Highlights: the line must not pass for a zone.
        ColourRole.ZoneAverage -> unsetInk
        is ColourRole.Faded -> faded(fill(role.role), role.percent)
    }

    private fun plain(colour: TapIconColour): Fill = when (colour) {
        TapIconColour.TEXT -> text
        TapIconColour.GREY -> unsetInk
        TapIconColour.COLOUR -> singleIcon
    }

    /** [fill] with [percent] of its alpha. */
    private fun faded(fill: Fill, percent: Int): Fill = when (fill) {
        is Fill.Solid -> {
            val alpha = (fill.argb ushr ALPHA_SHIFT) * percent / 100
            Fill.Solid(alpha shl ALPHA_SHIFT or (fill.argb and RGB))
        }
    }

    companion object {
        /** The default of the style's colour. */
        private val KAROO = ColourId("karoo")

        /** The red of a recording, 4.5:1 or more on its ground (KE-216). */
        private const val RECORD_ON_WHITE = 0xFFE0202B.toInt()
        private const val RECORD_ON_BLACK = 0xFFFF5A55.toInt()

        /** The same by day and at night: the app's warnings have the same two (KE-216). */
        private val WARNING = Fill.Solid(0xFFFFC83D.toInt())
        private val WARNING_INK = Fill.Solid(0xFF000000.toInt())
        private const val ALPHA_SHIFT = 24
        private const val RGB = 0xFFFFFF

        /**
         * How much white is in the grey of a drawer; the rest is the drawer's ground. It reads there
         * nearly as well as the dark theme's grey on black, and stays apart from the white value.
         */
        private const val WHITE_IN_GREY = 0.75

        /**
         * The palette of [spec]. A colour that [colours] does not know is drawn as the default,
         * Karoo: a stored one never gets here, and a field must never fail over a colour.
         */
        fun of(spec: PaletteSpec, colours: ColourTable, tokens: FieldTokens): FieldPalette {
            val day = spec.theme == Theme.LIGHT
            val drawer = spec.ground.drawer
            val light = day && drawer == null
            val theme = if (light) tokens.colors.light else tokens.colors.dark
            val def = colours.byId(spec.colour) ?: colours.byId(KAROO)
            checkNotNull(def) { "FieldPalette: no colour ${spec.colour.value}, and no karoo" }
            val rider = argb(if (light) def.light else def.dark)
            val text = argb(theme.text)
            // Of the drawer's own hue there: a plain grey looks brown on the blue.
            val grey = drawer?.let { mix(argb(it.ground), WHITE, WHITE_IN_GREY) }
                ?: argb(theme.secondary)
            val onMain = spec.highlight == Highlight.MAIN
            val secondary = if (onMain) grey else rider
            // Main name and icon acts under Highlight Secondary only.
            val muted = !onMain && spec.mainTone == MainTone.MUTED
            val quiet = if (muted) grey else text
            return FieldPalette(
                text = Fill.Solid(text),
                name = Fill.Solid(quiet),
                mainIcon = Fill.Solid(if (onMain) rider else quiet),
                singleIcon = Fill.Solid(rider),
                idleIcon = Fill.Solid(argb(theme.iconIdle)),
                secondary = Fill.Solid(secondary),
                // What is behind a field: under it on an app card, round a wind dial's needle.
                cell = Fill.Solid(argb(drawer?.ground ?: theme.cell)),
                cardEdge = Fill.Solid(argb(drawer?.line ?: theme.border)),
                sign = SignColours.of(rider, tokens),
                piece = if (light) PieceColours.LIGHT else PieceColours.DARK,
                dialTrack = Fill.Solid(argb(theme.dialTrack)),
                unsetInk = Fill.Solid(grey),
                recordDot = Fill.Solid(if (light) RECORD_ON_WHITE else RECORD_ON_BLACK),
                zones = ZoneChipColours(
                    mode = spec.zoneColours,
                    base = when (spec.zoneTint) {
                        ZoneTint.ALWAYS_COLOUR -> rider
                        ZoneTint.FOLLOW_HIGHLIGHT -> secondary
                    },
                    page = if (light) WHITE else BLACK,
                    grey = grey,
                    lastZones = spec.lastZones,
                    tokens = tokens,
                    drawer = drawer?.let { argb(it.ground) },
                ),
                // At night a page is as dark as a drawer: the same colours read on both.
                ground = if (day && !spec.ground.sure) {
                    Fill.Solid(argb(drawer?.ground ?: theme.cell))
                } else {
                    null
                },
            )
        }
    }
}

/** The colours of a [com.alex.karoo.doppio.app.core.field.RowSign]. */
private class SignColours(val fill: Fill, val rim: Fill, val ink: Fill) {
    companion object {
        fun of(rider: Int, tokens: FieldTokens) = SignColours(
            fill = Fill.Solid(rider),
            rim = Fill.Solid(mix(rider, BLACK, tokens.proposal.zoneChip.edgeDarken)),
            ink = Fill.Solid(inkOn(rider)),
        )
    }
}

/** The greys of the page round a row of cards in small, and of the fields on it (KE-221). */
private class PieceColours(val page: Fill, val field: Fill) {
    companion object {
        val LIGHT = PieceColours(Fill.Solid(argb("#DDDDDD")), Fill.Solid(argb("#EFEFEF")))
        val DARK = PieceColours(Fill.Solid(argb("#484848")), Fill.Solid(argb("#2B2B2B")))
    }
}
