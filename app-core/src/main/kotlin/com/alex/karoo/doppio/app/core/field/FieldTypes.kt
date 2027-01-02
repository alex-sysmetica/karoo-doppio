package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId

// What describes a field: plain data. Every text arrives ready to draw: formatted, in the case
// the tables hold, in the field-names language. The engine never formats and never translates.

/**
 * The one input of `FieldEngine.plan` and `FieldEngine.safePlan`: where (the cell), what (the
 * content), how (the style), in which surroundings (the env). It holds no colour value. [tapIcon]:
 * the icon that says what a tap on the field does ([TapMark]), `null` for none. No fit reads it.
 */
data class FieldSpec(
    val cell: Cell,
    val content: FieldContent,
    val style: FieldStyle,
    val env: FieldEnv,
    val tapIcon: TapIcon? = null,
)

/**
 * One row of [CellTable]: the numbers of one Karoo cell. [key] names the cell ("238x126",
 * "238x126L"); a size does not, so never match on [w] and [h]: ask `CellResolver`.
 * [derived] marks a row `CellResolver` built at run time for a view no row matches.
 */
data class CellMetrics(
    val key: String,
    val w: Int,
    val h: Int,
    val valueSize: Int,
    val labelSize: Int,
    val caps: Int,
    val labelLines: Int,
    val capsTop1: Int,
    val capsTop2: List<Int>?,
    val iconBox: Int,
    val iconDy: Double,
    val digitsBottom: Int,
    val emptyBottom: Int,
    val secFloor: Int,
    val iconLeft: Int,
    val rightInset: Int,
    val zeroInset: Int,
    val derived: Boolean,
)

/**
 * A cell that is ready for layout: its metrics row, the main value's [baseline] and the right
 * edge of its advance box [valueRight]. Header's main always ends its box there, Baseline's only
 * without Bold main value: with it, Baseline's main ends its box half its outline further in
 * (`baselineMainRight`). Only a `FieldEngine` makes one. [exact] is false when the cell
 * approximates the real view.
 */
class Cell internal constructor(
    val m: CellMetrics,
    val baseline: Int,
    val valueRight: Double,
    val exact: Boolean,
)

/** What a field shows. */
sealed interface FieldContent {
    /**
     * A Blend with a main value. [second] `null`: a Single shot. [widest]: the widest text the main
     * can have, every digit a 0 ("0000"): a zone bar keeps clear of it from the start, so it never
     * moves (KE-206), but for the small one of [FieldStyle.over1000]; `null`: of the text it has.
     * [bar]: the rider's zones beside a value and its average, the [second]. It goes with a
     * [widest]. [mainRoom]: the text the main typically has, every digit a 0 ("000"), and the
     * least room it has beside its second value: beside 0 watts that stands where it does beside
     * 245. In a tall row of cards it is what the number is measured by. `null`: the room of the
     * text it has.
     */
    data class Values(
        val name: FieldName,
        val icons: List<IconId>,
        val main: MainText,
        val second: Second?,
        val nameProbe: NameProbe? = null,
        val widest: String? = null,
        val bar: ZoneBar? = null,
        val mainRoom: String? = null,
    ) : FieldContent

    /**
     * A specialty field of cards (KE-201): each is a field of its own. Side by side, the left one
     * first, they are in the Header style; one under the other, in a high field, in the rider's
     * ([FieldStyle.inRows]). `null`: an empty card, whose place stays blank (KE-221). Where the
     * cell has no room for a row, the first one with values stands alone. One [FieldStyle] is for
     * all of them. [focus]: the one card the app shows in full, the others faint; `null` on a ride
     * page. [sign]: what tells the field by its name where the row has no room; `null`: nothing
     * does, that card is as any other field.
     */
    data class Cards(
        val cards: List<Values?>,
        val focus: Int? = null,
        val sign: RowSign? = null,
    ) : FieldContent {
        init {
            require(cards.isNotEmpty()) { "FieldContent.Cards: no card" }
        }

        /** The first card with values, by its place from 0; `null`: every card is empty. */
        val first: Int? get() = cards.indexOfFirst { it != null }.takeIf { it >= 0 }
    }

    /**
     * A Blend without a main, on a ride page and in the Karoo's editor: the unset tile.
     * [glyph] is `IconId("dp_glyph")`; [hint] and [hintShort] are the hint pair.
     */
    data class Unset(
        val name: FieldName,
        val glyph: IconId,
        val hint: String,
        val hintShort: String,
    ) : FieldContent
}

/**
 * How a row of cards says which field it is in a cell without room for the row, where one card
 * alone looks like any other field: by its [name] or by the whole row in small, as [look] has it.
 * On a ride page it also says that the field is made for a wider place.
 */
data class RowSign(val name: String, val look: Look) {
    enum class Look {
        /** On a page, also in the editor: the first card, the name on a stripe over its corner. */
        STRIPE,

        /** In the lists of the app: the whole row in small, and nothing round it (KE-221). */
        SMALL_ROW,

        /**
         * In the Karoo's list of fields: the whole row in small as a piece of a page, between two
         * rows of ordinary fields (KE-221).
         */
        PAGE_PIECE,
        ;

        companion object {
            /**
             * The list of fields (SELECT DATA) shows every field in a view of 240 × 128 px (KOS
             * 1.674), and nothing else tells it from the editor. A half-width cell of a page is
             * 236 or 238 px wide. One without the Karoo's cards may be as large as the list's: in
             * the editor it then has the small row, which says as well which field it is.
             */
            fun of(view: ViewInfo): Look =
                if (view.preview && view.w == LIST_W && view.h == LIST_H) PAGE_PIECE else STRIPE

            private const val LIST_W = 240
            private const val LIST_H = 128
        }
    }
}

/** A header name as the table holds it: the full name and its short steps, longest first. */
data class FieldName(val full: String, val shorts: List<String>)

/**
 * The main value.
 *
 * The main icons keep their colour without data, also for [Dashes] and [Words]. Only
 * `Text(live = false)` takes `ColourRole.IdleIcon`, and only tests reach it: `FieldAssembler`
 * never emits `live = false` in 1.0.0.
 */
sealed interface MainText {
    /** A value. `live = false` draws the text as live and its icons in `IdleIcon`. */
    data class Text(val text: String, val live: Boolean) : MainText

    /** "--" where the main's number goes, the pair kept, the icons in colour. */
    data object Dashes : MainText

    /**
     * The Karoo's word for the cause, where the main value ends, as drawn. [yields]: the word only
     * says that the main has not begun, so a Baseline pair draws "--" in its place once the second
     * value has a number (KE-155). Header, where the two are on lines of their own, keeps it.
     */
    data class Words(val text: String, val yields: Boolean = false) : MainText
}

/**
 * The second value.
 *
 * `FieldAssembler` never emits `live = false` in 1.0.0: only tests reach it. A [Text] or a
 * [Zone] with `live = false` draws as live and its icon takes `ColourRole.IdleIcon`.
 */
sealed interface Second {
    data class Text(val text: String, val icon: IconId?, val live: Boolean) : Second

    /**
     * Zone [n] of [of]. [word] is the chip's word, already in the field-names language. [tenth],
     * 0 to 9: how far through the zone. A chip has it after the number ("ZONE 2.9", KE-202);
     * `null`: the number alone. A bar ([FieldStyle.zoneBar]) fills the zone's part as far; `null`:
     * all of it.
     */
    data class Zone(
        val n: Int,
        val of: Int,
        val kind: ZoneKind,
        val word: String,
        val icon: IconId?,
        val live: Boolean,
        val tenth: Int? = null,
    ) : Second

    /**
     * Both layouts draw "--" with its icon in `Secondary` (Baseline since KE-120). [zone]: the
     * value is a zone, so both draw the icon its [Zone] has (KE-141, KE-150): it does not change
     * when the data arrives. [chip]: a zone's is fitted as the chip it will have, in the rider's
     * count of zones, so the main keeps its size when the zone arrives (KE-155); it is never
     * drawn. `null`: fitted as "--". [zones]: the rider has such zones, so a zone bar stays with
     * every part empty (KE-206).
     */
    data class Missing(
        val icon: IconId?,
        val zone: Boolean = false,
        val chip: Zone? = null,
        val zones: Boolean = true,
    ) : Second

    /**
     * A live reading's blip: both layouts keep the fit of [last] (a [Text] or a [Zone]) and draw
     * "--".
     */
    data class Held(val last: Second) : Second
}

/** Zone [n] from 1 and how far through it, in tenths: 0 to 9, and 10 over the end of the last. */
data class ZoneSpot(val n: Int, val tenth: Int)

/**
 * The zone bar of a field of one value (KE-206): a part for each of the [of] zones. [now]: where
 * the main value stands, `null` without a number: every part is empty. [average]: where the second
 * value stands, `null` before the first. The bar's place and size follow from neither.
 *
 * [through]: of the app's example that rides through the zones alone, never of a field on a ride:
 * how far the main value is through the zone of [now], 0 to 1. The bar then fills evenly in place
 * of by tenths, and one zone hands over to the next softly.
 */
data class ZoneBar(
    val kind: ZoneKind,
    val of: Int,
    val now: ZoneSpot?,
    val average: ZoneSpot?,
    val through: Double? = null,
)

/** The texts the shared name is picked with. `null` [second]: the live texts. */
data class NameProbe(val main: String, val second: String?)

/**
 * Every part of the rider's style that changes what is drawn and where. Colours are not here, only
 * whose colour a filled zone has ([barOneColour]) and the main value ([zoneMain]).
 * [secondarySize] is a step of [secondaryRules]: −3 … 3 for the rider's ([SecondarySize.step]).
 * [mainSize] is Baseline's: [MainSize] says how a Header style is planned under it.
 * [dataIcons] is reserved: no layout reads it. [lapAvgBar] has no default: every caller decides.
 * It picks the icon of a lap average ([IconChoices.place]), and so its ink: with the bar, it
 * starts higher in Baseline.
 * [mainBold] and [secondBold] are Bold main value and Bold second value, steps 0 (Off) to
 * [BoldStroke.MAX]: the outline round each glyph of the value ([BoldStroke]). A style with a step
 * outside them is not made, so a plan never fails on one.
 * [zoneBar]: a zone as the second value is a bar with a part per zone, in place of the chip with
 * its word ([ZoneLook.BAR], KE-206). [zoneNumber]: the rider's zone has its number, in every bar.
 * [averageBar]: the bar of a field of one value ([FieldContent.Values.bar]) has the line up to the
 * average under it. It is not [lapAvgBar], which picks an icon. [over1000]: the rider often goes
 * over 1000 watts, so the bar of Power keeps the room of a fourth digit in every cell (`BarPlace`).
 * [barOneColour]: every filled zone of a bar has the colour of the rider's, else its own.
 * [zoneMain]: the main value has the colour of the zone its field shows (KE-228).
 * [secondIcon]: in Header the second value has its icon also where it is a zone bar. Without it the
 * bar starts where the icon would. Baseline's icons are on no line of a bar, and stay.
 * [zonesAlike]: the rider's zone is as wide in a bar of power as in one of heart rate, in every
 * cell. The first is a Trio's, the second of all specialty fields: a Blend has the icon, and a
 * wider zone only in a small Baseline field.
 * [averageTitle]: in a card of a row with a bar of its own ([FieldContent.Values.bar]) the average
 * stands where the name would, in the name's colour with [averageAsName], else in that of any
 * second value. Anywhere else such a field has its name.
 * [ofAll]: for a field with a style of its own (KE-199) under Main size Same for all, the style of
 * all fields, which gives the one main size; `null`: this style gives it.
 * [inRows]: for a row of cards, whose style this is where they stand side by side, their style
 * where each is a row of its own (KE-201); `null`: the same.
 */
data class FieldStyle(
    val layout: Layout,
    val iconOrder: IconOrder,
    val secondarySize: Int,
    val line: Line,
    val longNames: LongNames,
    val mainSize: MainSize,
    val zoneBar: Boolean,
    val dataIcons: Boolean,
    val lapAvgBar: Boolean,
    val secondaryFit: SecondaryFit = SecondaryFit.COMPACT_SLASH,
    val secondaryFont: SecondaryFont = SecondaryFont.VALUE,
    val secondaryRules: SecondaryRules = SecondaryRules.CURRENT,
    val mainBold: Int = 0,
    val secondBold: Int = 0,
    val zoneNumber: Boolean = true,
    val averageBar: Boolean = true,
    val over1000: Boolean = false,
    val barOneColour: Boolean = true,
    val zoneMain: Boolean = false,
    val secondIcon: Boolean = true,
    val zonesAlike: Boolean = false,
    val averageTitle: AverageTitle = AverageTitle.OFF,
    val averageAsName: Boolean = false,
    val ofAll: FieldStyle? = null,
    val inRows: FieldStyle? = null,
) {
    init {
        require(mainBold in 0..BoldStroke.MAX && secondBold in 0..BoldStroke.MAX) {
            "FieldStyle: Bold main value $mainBold and Bold second value $secondBold " +
                "are not both 0 to ${BoldStroke.MAX}"
        }
    }
}

/** The style's layout. Not the interface of the layout objects, which is `FieldLayout`. */
enum class Layout { BASELINE, HEADER }

/** Which icon comes first in the header. */
enum class IconOrder { MAIN_FIRST, SECONDARY_FIRST }

/** Header: the second value's line sits below or above the name. Not the op `DrawOp.Line`. */
enum class Line { BELOW, ABOVE }

/** A name that does not fit one line: a short name at full size, or two lines. */
enum class LongNames { SHORTEN, WRAP }

/**
 * Baseline: one main size per cell and style, or each field's own. A Header field is always
 * [PER_FIELD]: the engine plans a Header style under [SAME] as under [PER_FIELD]. Only the pair
 * beside a wind dial or a gear ladder keeps [SAME], as it is a Baseline pair in every style.
 */
enum class MainSize { SAME, PER_FIELD }

/** Which part takes the rider's colour. Part of [PaletteSpec], never of [FieldStyle]. */
enum class Highlight { MAIN, SECONDARY }

/**
 * How a field shows a zone (KE-206): its number ("ZONE 2"), also with how far through it the rider
 * is ("ZONE 2.9"), or a bar with a part per zone. [BAR] is the stored default.
 */
enum class ZoneLook { TEXT, TENTHS, BAR }

/** How zone chips are filled. Part of [PaletteSpec]. */
enum class ZoneColours { SHADES, ONE, KAROO }

/**
 * Which colour the zone chips start from. [ALWAYS_COLOUR], the stored default: the rider's
 * colour, whatever Highlight says. [FOLLOW_HIGHLIGHT]: the second value's colour. It changes
 * [ZoneColours.SHADES] and [ZoneColours.ONE] only. Part of [PaletteSpec], never of [FieldStyle].
 */
enum class ZoneTint { FOLLOW_HIGHLIGHT, ALWAYS_COLOUR }

/**
 * Main name and icon, a setting shown only under [Highlight.SECONDARY]: a pair's name and main
 * icons in the text colour ([DEFAULT], the stored default) or in the grey Highlight Main gives
 * the second value ([MUTED]). The main digits keep the text colour, and a single keeps its look.
 * Under [Highlight.MAIN] it changes nothing. Part of [PaletteSpec], never of [FieldStyle].
 */
enum class MainTone { DEFAULT, MUTED }

/**
 * The colour of a field's tap icon ([TapIcon], KE-167), the same under every other setting: the
 * text colour ([TEXT], the default: black, white at night), the grey of the quiet value, or the
 * rider's colour.
 */
enum class TapIconColour { TEXT, GREY, COLOUR }

/**
 * A card of a Trio whose value has zones, heart rate or power, with its average in the place of its
 * name: [OFF], the name and the second value as any card has them, or the average with the bar of
 * the rider's zones on the line under it or over it. A class and constants that are stored: their
 * names are permanent.
 */
enum class AverageTitle { OFF, BAR_BELOW, BAR_ABOVE }

/**
 * The colour of an average in the place of a name ([AverageTitle]): that of the name or that of any
 * second value, both as Highlight has them. [AUTO], until the rider picks one: as a second value,
 * but on the line of the name as the name while Highlight is on the main value. Stored by name: the
 * names are permanent.
 */
enum class AverageColour { AUTO, NAME, SECOND }

/**
 * The icon [id] a field shows for its tap, in [colour] ([TapMark.of]). [sign]: what the icon tells
 * about a capture of the screen that runs or is done; it changes nothing about its place.
 */
data class TapIcon(
    val id: IconId,
    val colour: TapIconColour = TapIconColour.TEXT,
    val sign: TapSign = TapSign.NONE,
)

/**
 * What a tap icon tells (KE-216): nothing; the red dot beside it, which blinks while a video is
 * recorded, so [NONE] and [DOT] take turns; or, in the icon's place, a tick: it is saved, or a
 * warning triangle: the rider said no to the capture, and the next tap asks again.
 */
enum class TapSign { NONE, DOT, DONE, WARNING }

/** The [TapSign] of each icon that has one: all fields with the same tap show the same. */
data class CaptureSigns(val camera: TapSign = TapSign.NONE, val video: TapSign = TapSign.NONE)

/** Heart-rate or power zones. */
enum class ZoneKind { HR, POWER }

enum class Theme { LIGHT, DARK }

/**
 * A drawer that slides over the ride page and has fields (KE-230). The Karoo has them dark in both
 * themes: [ground] is behind a field, [line] round it.
 */
enum class Drawer(val ground: String, val line: String) {
    CLIMB(ground = "#00294B", line = "#2386D9"),

    /** That of a workout looks the same. */
    LAP(ground = "#36084D", line = "#EABFFF"),
}

/** What is behind a field, as far as anybody knows (KE-230). */
enum class Ground(val drawer: Drawer? = null, val sure: Boolean = true) {
    /** The ride page: white in the light theme, black in the dark one. */
    PAGE,

    /** The page or a drawer. By day the field brings the white of the page: it reads on both. */
    EITHER(sure = false),

    CLIMB_DRAWER(Drawer.CLIMB),
    LAP_DRAWER(Drawer.LAP),

    /** A drawer in all likelihood. By day the field brings the drawer's ground, for the page. */
    LIKELY_CLIMB_DRAWER(Drawer.CLIMB, sure = false),
    LIKELY_LAP_DRAWER(Drawer.LAP, sure = false),
    ;

    companion object {
        fun of(drawer: Drawer, sure: Boolean): Ground =
            entries.first { it.drawer == drawer && it.sure == sure }
    }
}

/** The Karoo's alignment setting of the view. */
enum class Align { LEFT, CENTER, RIGHT }

/** How Baseline fits a wide second value: its '/' is a narrow one that stays on the baseline. */
enum class SecondaryFit { COMPACT_SLASH }

/**
 * The face of the second value: the main's ([VALUE]), or the name's narrow one ([NARROW]). A
 * zone chip keeps its own face in both.
 */
enum class SecondaryFont { VALUE, NARROW }

/**
 * The rider's Secondary size, one for both styles ([SecondaryRules.CURRENT] says what each step
 * draws). [DEFAULT], step 0: in Header the second value reads as tall as the name, in Baseline it
 * is half the main. Stored by its name, so a size of the earlier 1 … 6 can never pass for one of
 * these.
 */
enum class SecondarySize(val step: Int) {
    MINUS_3(-3),
    MINUS_2(-2),
    MINUS_1(-1),
    DEFAULT(0),
    PLUS_1(1),
    PLUS_2(2),
    PLUS_3(3),
    ;

    companion object {
        /**
         * The size whose look is nearest to [old] of the earlier sizes 1 … 6, which ran in fifths
         * from the name's size to half the main: 1 is [DEFAULT], 6 is [PLUS_3]. `null` out of
         * that range.
         */
        fun nearest(old: Int): SecondarySize? = when (old) {
            1 -> DEFAULT
            2, 3 -> PLUS_1
            4, 5 -> PLUS_2
            6 -> PLUS_3
            else -> null
        }

        /**
         * The size an earlier size [old] 1 … 6 becomes in a style of [layout]: in Header the
         * [nearest] look; in Baseline [DEFAULT], the look it always had, as Baseline never read
         * the size. `null` out of that range.
         */
        fun migrated(old: Int, layout: Layout): SecondarySize? = when {
            old !in 1..6 -> null
            layout == Layout.HEADER -> nearest(old)
            else -> DEFAULT
        }
    }
}

/** What the surroundings decide, not the rider's style. */
data class FieldEnv(
    val cardsOff: Boolean,
    val align: Align = Align.RIGHT,
    val extra: FieldExtra? = null,
)

/** The example fields' extras. Never on a ride page. */
sealed interface FieldExtra {
    /** The wind dial. [deg]: where the air moves, in degrees clockwise from up. */
    data class WindDial(val deg: Double) : FieldExtra

    /**
     * The cassette ladder. [current] counts from the biggest cog, from 0. The main value is
     * drawn at [mainPx].
     */
    data class GearLadder(val cogs: Int, val current: Int, val mainPx: Int) : FieldExtra {
        init {
            require(cogs >= 2) { "GearLadder: cogs must be 2 or more, was $cogs" }
            require(current in 0 until cogs) { "GearLadder: current $current not in 0 until $cogs" }
        }
    }
}

/**
 * Everything that only picks colours. It never reaches the engine. No defaults: every caller
 * decides, so none drops [zoneTint] or [mainTone] by accident. [lastZones]: the last zones have a
 * white number, and every colour is dark enough for it (KE-206). [ground] alone has one: only a
 * field on the Karoo ever stands anywhere else than on a page.
 */
data class PaletteSpec(
    val theme: Theme,
    val colour: ColourId,
    val highlight: Highlight,
    val zoneColours: ZoneColours,
    val zoneTint: ZoneTint,
    val mainTone: MainTone,
    val lastZones: Boolean,
    val ground: Ground = Ground.PAGE,
)

/** What a screen passes to show a piece of a field. It carries no [Cell]. */
sealed interface Shot

/**
 * One field as an element of a screen shows it. [content] `null`: the app's empty cup, with
 * [emptyWords]; no plan is made. With a row of cards they stand in each empty card, whose sides
 * are then dashed (KE-221); `null`: such a card stays blank, as on a ride. The rider's Bold main
 * value and Bold second value travel in [style] (`FieldStyle.mainBold`, `FieldStyle.secondBold`),
 * so the plan draws them. [tapIcon]: the field's tap icon ([TapMark]). [card]: of a row of cards
 * ([FieldContent.Cards]), the only one that is shown, by its place from 0.
 */
data class FieldShot(
    val content: FieldContent?,
    val style: FieldStyle,
    val palette: PaletteSpec,
    val cellKey: String = PreviewCell.KEY,
    val extra: FieldExtra? = null,
    val emptyWords: String? = null,
    val tapIcon: TapIcon? = null,
    val card: Int? = null,
) : Shot

/** One zone chip alone. */
data class ChipShot(
    val zone: Second.Zone,
    val sizePx: Int,
    val palette: PaletteSpec,
) : Shot

/**
 * One zone bar of [of] zones alone, [w] × [h] px, with the rider at [now]: an example of the zone
 * colours (KE-206). [style] says whether it has the zone's number and one colour. [through]: how
 * far it is through that zone while it rides through them all, as [ZoneBar.through].
 */
data class BarShot(
    val kind: ZoneKind,
    val now: ZoneSpot,
    val of: Int,
    val w: Int,
    val h: Int,
    val style: FieldStyle,
    val palette: PaletteSpec,
    val through: Double? = null,
) : Shot

/** The cell every in-app preview uses. */
object PreviewCell {
    const val KEY = "238x126"
    const val W = 238
    const val H = 126
}

/**
 * The cell the app shows a Trio in, and the width of one of its three cards there. A field of one
 * value is shown in [PreviewCell], and in this one where it needs the width (KE-206).
 */
object SpecialCell {
    const val KEY = "478x148"
    const val W = 478
    const val H = 148
    const val CARD_W = 160
}
