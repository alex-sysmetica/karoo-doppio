package com.alex.karoo.doppio.ui

import com.alex.karoo.doppio.ui.kit.Dims

// The elements of the UI kit. Every element is a data class that starts (id, rect, fixed = false),
// ends with spoken: Spoken? = null, and implements at(rect) as copy(rect = rect); one that holds a
// place besides its rect (a lead, an inner element, a tap area) moves that place with it. An
// element carries data only: ids, finished texts (wrapping text already split into lines), flags.
// Never a colour value, a drawable or a font.
//
// Element is open: an app adds its own types and registers their views. A `when` over elements
// needs an `else`.

/**
 * One building block of a screen, placed at [rect]. [fixed]: it never scrolls with the page.
 * [spoken] is set only on an element that is no stop's element and has a spoken text of its own.
 */
interface Element {
    val id: ElementId
    val rect: RectPx
    val fixed: Boolean
    val spoken: Spoken?

    /**
     * The same element at another place. A place it holds besides its rect, an inner element or a
     * tap area, moves by as much as the rect's x and y; a new size leaves it where it is (KE-69).
     * That step is the new x and y less the old: in doubles it can differ in the last bit from a
     * step a caller added to the old rect.
     */
    fun at(rect: RectPx): Element
}

/**
 * This place, held by an element besides its rect, moved as the element moves [from] one rect [to]
 * another: by the same x and y. Unmoved, it stays as it is.
 */
private fun RectPx.movedWith(from: RectPx, to: RectPx): RectPx =
    if (from.x == to.x && from.y == to.y) {
        this
    } else {
        copy(x = x + (to.x - from.x), y = y + (to.y - from.y))
    }

/**
 * This inner element moved with its container, [from] one rect [to] another, through its own
 * [Element.at], so that what it holds moves too. Unmoved, it stays as it is.
 */
private fun Element.movedWith(from: RectPx, to: RectPx): Element =
    if (from.x == to.x && from.y == to.y) this else at(rect.movedWith(from, to))

/** The font family of a [TextStyle]. The app maps it to a typeface. */
enum class TextFamily { SANS, CONDENSED, MONO }

/**
 * The text styles of the Karoo look: family, weight, size in px, line pitch as a factor of the
 * size, tracking in em, and capitals. Only texts that the line breaker splits, or that a layout
 * rule measures, need a constant.
 *
 * Plain text is Plex Medium 500 and emphasis SemiBold 600, the two weights the Karoo's own apps
 * draw Plex in: its system maps Regular to the Medium file and Bold to the SemiBold one.
 */
enum class TextStyle(
    val family: TextFamily,
    val weight: Int,
    val sizePx: Double,
    val pitch: Double,
    val trackingEm: Double = 0.0,
    val caps: Boolean = false,
) {
    H1(TextFamily.CONDENSED, 700, 46.0, 1.1),
    H2(TextFamily.CONDENSED, 700, 38.0, 1.05, -0.01),
    /** A setting's name above its control: the Karoo's setting heading, 18 sp. */
    LABEL(TextFamily.SANS, 500, 34.0, 1.2),
    /** A caps line over a heading: the Karoo's caps labels, 12 sp. */
    EYEBROW(TextFamily.MONO, 600, 23.0, 1.2, 0.08, caps = true),
    BODY(TextFamily.SANS, 500, 24.0, 1.38),
    LEAD(TextFamily.SANS, 500, 27.0, 1.38),
    /** Intros, the lines under setup headings, notes and footers: the Karoo's page intro, 12 sp. */
    SMALL(TextFamily.SANS, 500, 23.0, 1.38),
    SUB(TextFamily.SANS, 500, 24.0, 1.25),
    MONO(TextFamily.MONO, 500, 15.0, 1.0, 0.04),

    /**
     * Row, card, option, hint and switch titles. Split at the box's text column, as its second
     * lines are: a long title wraps, and nothing cuts it.
     */
    TITLE(TextFamily.SANS, 500, 30.0, 1.2),

    /** Preset and option-card captions: a choice's name, at the Karoo's smallest size, 11 sp. */
    CAPTION(TextFamily.SANS, 600, 21.0, 1.2),

    /**
     * A segmented option's word, measured bold as it is drawn when picked, so that a pick never
     * moves the other options. Only the widths of a [Segmented] measure it; it is never split.
     */
    SEGMENT(TextFamily.SANS, 700, 21.0, 1.0),
    ;

    /** The height of one line, in px: the size times the pitch. */
    val pitchPx: Double get() = sizePx * pitch
}

/**
 * A small tag in a block of lines: a round outline with [mark] and [text] in it, all in [colour],
 * `null` for the accent colour. It is part of its element, never a stop. [at]: where it stands.
 */
data class Tag(
    val mark: MarkId,
    val text: String,
    val at: TagAt,
    val colour: ColourRef? = null,
    val warns: Boolean = false,
) {
    companion object {
        /** The word's style, and the one it is measured in. */
        val STYLE = TextStyle.CAPTION

        /** The outline's height, and the room between the tag and the line it stands on. */
        const val H = 28.0
        const val GAP = 8.0

        /** Inside the outline: in front of the mark, the mark, between the two, after the word. */
        const val PAD_START = 7.0
        const val MARK = 16.0
        const val MARK_GAP = 6.0
        const val PAD_END = 9.0

        /** The width of a tag whose word is [textW] wide. */
        fun width(textW: Double): Double = PAD_START + MARK + MARK_GAP + textW + PAD_END
    }
}

/** On the last title line or the last second line, after its words, or [BELOW] every line. */
enum class TagAt { TITLE, SUB, BELOW }

/** The title bar of a screen that has one. */
data class TitleBar(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val text: String,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The back pill, the static Next pill and the contextual action pill. [word] is the finished
 * text, [icon] its mark. [showWord]: the view draws [word] under the mark only then; `false`
 * draws the mark alone, centred, at the same size. It has no default, so every maker decides:
 * from [UiCtx.buttonText], or from `PillSpec.showWord` for the contextual pill. The spoken
 * text does not depend on it. [isStatic]: the static Next pill of a page; while the engine gives
 * a contextual pill, the host draws that one in its place. [tone]: the fill of an action pill; the
 * back pill takes [PillTone.ACCENT] alone, where going back ends something.
 */
data class Pill(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val side: PillSide,
    val word: String,
    val showWord: Boolean,
    val icon: MarkId,
    val isStatic: Boolean,
    val tone: PillTone = PillTone.ACTION,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** The bottom-left pill (back) or the bottom-right pill (action). */
enum class PillSide { BACK, ACTION }

/**
 * The fill of an action pill. [ACTION]: the routine action.
 * [ACCENT]: the one pill that finishes something, in the app's colour. [PICTURE]: a pill on a
 * picture's ground.
 */
enum class PillTone { ACTION, ACCENT, PICTURE }

/**
 * The two tabs by the top buttons, shown while the app's Top button arrows is on
 * ([UiCtx.topButtonArrows]). Never in a frame: the host builds it from [ShellFrame.tabs].
 */
data class KeyTabs(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val up: TabMark,
    val down: TabMark,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The Skip pill of a first-run page. A stop. It has no mark, so it always shows its word.
 * [rect]: the pill's room; the pill is drawn at its right, `Dims.SKIP_W` wide or as wide as its
 * word and `Dims.SKIP_PAD` to either end need, and its ring goes round the pill drawn.
 * [touch]: where a finger presses it, when that is more than [rect]; the pill keeps its look
 * (KE-107). `null`: its rect.
 */
data class SkipPill(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val word: String,
    override val spoken: Spoken? = null,
    val touch: RectPx? = null,
) : Element {
    /** Moves the pill and its tap area together. */
    override fun at(rect: RectPx): Element =
        copy(rect = rect, touch = touch?.movedWith(this.rect, rect))
}

/**
 * The page indicator of a group of first-run pages. Not a stop.
 *
 * [count] dots, the page [current] (from 0) among them. [gone]: where the dots of the pages the
 * group may still add would go, in rising order, among the [full] row of `count + gone.size`;
 * empty when every page counts. Dots that come or go between two frames drop in from above or
 * rise out (KE-105).
 */
data class Dots(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val count: Int,
    val current: Int,
    val gone: List<Int> = emptyList(),
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    /** The dots of the full row: [count], and those at [gone] of the pages that may still come. */
    val full: Int get() = count + gone.size

    /**
     * Where the dot [i] of the [count] sits in the [full] row: past each [gone] place up to it.
     */
    fun place(i: Int): Int = gone.fold(i) { at, g -> if (g <= at) at + 1 else at }
}

/** The faint version between the two bottom pills of a first-run page. Not a stop. */
data class VersionLabel(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val text: String,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * A plain text: a heading, a label, a body text. [lines] are already split by the line breaker.
 * [sizePx]: a size of the text's own, in place of its style's, for a text that is never split;
 * `null` for the style's. [accent]: in the rider's colour, not the style's.
 */
data class Text(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val style: TextStyle,
    val lines: List<String>,
    val align: TextAlign = TextAlign.START,
    val sizePx: Double? = null,
    override val spoken: Spoken? = null,
    val accent: Boolean = false,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    /** The height of one line, in px: the size drawn times the style's pitch. */
    val pitchPx: Double get() = (sizePx ?: style.sizePx) * style.pitch
}

/** The alignment of a [Text] inside its rect. */
enum class TextAlign { START, CENTER, END }

/**
 * A picture place. [radius]: the corner radius. [animated]: the picture may move; the view only
 * honours the flag.
 */
data class Picture(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val picture: PictureRef,
    val radius: Int,
    val animated: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The one full-width row: a navigation row, a switch row, a section header, a greyed row.
 *
 * [title] and [sub]: the title's lines and the second lines, already split at the row's text
 * column. A section header's [title] is one line, its name. [swatch]: a round colour swatch in
 * place of the icon.
 * [on] and [toggleWord]: the switch's state and the word for it. [count] and [open]: the count
 * and the fold state of a section header; a section with [open] `null` is a plain band.
 * `null` where the kind has none. [enabled] `false`: a greyed switch row, no stop. [onGrey]: a
 * section header of a page on grey ([ScreenFrame.onGrey]), which is white where others are grey.
 * [tag]: a navigation row's own.
 */
data class Row(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val kind: RowKind,
    val icon: IconRef?,
    val swatch: ColourRef?,
    val title: List<String>,
    val sub: List<String>,
    val on: Boolean?,
    val toggleWord: String?,
    val count: String?,
    val open: Boolean?,
    val enabled: Boolean = true,
    override val spoken: Spoken? = null,
    val onGrey: Boolean = false,
    val tag: Tag? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * [NAV]: a row with a chevron that opens a screen. [SWITCH]: a row with the toggle. [SECTION]: a
 * foldable section header, or a plain band. [STATIC]: a greyed row that is not a stop. [ACTION]: a
 * row that does something at once and stays on the page: as [NAV], without the chevron.
 */
enum class RowKind { NAV, SWITCH, SECTION, STATIC, ACTION }

/**
 * The toggle in a box, outside a list. [title]: its lines, already split at the box's text
 * column. [enabled] `false`: greyed, and no stop. [toggleWord]: the On / Off word right of the
 * toggle; empty, the toggle stands alone at the box's right and the title has its room.
 */
data class SwitchBox(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val title: List<String>,
    val on: Boolean,
    val enabled: Boolean,
    val toggleWord: String,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * One choice in a list. [title] and [sub]: the title's lines and the second lines, already split
 * at the option's text column; in [OptionVariant.LANGUAGE] [title] is one line and [sub] at most
 * one text, in small text on the title's line at the right, before the tick. [lead]: an inner
 * element in front of the title, drawn by its registered view; its id is `<id>.lead`, and its rect
 * a place in the frame, as the option's is. [flag]: the language's flag, for
 * [OptionVariant.LANGUAGE] only. [sample]: lines of sample text, for [OptionVariant.SAMPLE] only.
 * [enabled] `false`: an unavailable choice that stays a stop. [icon]: a row's icon in front of
 * the title, in a row icon's place, size and colour, which the focus does not change. [onGrey]: a
 * card of a list on grey ([ScreenFrame.onGrey]), with the corner of the Karoo's own lists and the
 * paddings of such a card. [tag]: after its second line.
 */
data class Option(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val variant: OptionVariant,
    val title: List<String>,
    val sub: List<String>,
    val lead: Element?,
    val flag: IconRef?,
    val sample: List<String>,
    val selected: Boolean,
    val enabled: Boolean,
    override val spoken: Spoken? = null,
    val icon: IconRef? = null,
    val onGrey: Boolean = false,
    val tag: Tag? = null,
) : Element {
    /** Moves the option and its lead together (KE-69). */
    override fun at(rect: RectPx): Element =
        copy(rect = rect, lead = lead?.movedWith(this.rect, rect))
}

/**
 * [LANGUAGE]: a language list. [SAMPLE]: an option with a sample. [VALUE]: a picker's value.
 * [NOTE]: a note in a list, not a choice and not a stop: filled grey, no border, no tick, its
 * words grey. [WARNING]: a card in the warning colour that opens something, with a chevron in the
 * tick's place.
 */
enum class OptionVariant { LANGUAGE, SAMPLE, VALUE, NOTE, WARNING }

/**
 * A segmented control: two to four choices side by side in one box, one of them picked.
 * [options]: the finished words. [selected]: the index of the picked option. [widths]: the width
 * of each option, one per option, in px.
 *
 * The widths share the room inside the box: `rect.w` less 5 px at each side and 8 px between two
 * options. The rule that makes them: the options share the room equally, but one whose word,
 * measured in [TextStyle.SEGMENT], needs more than its share takes its word plus a padding at
 * each side, and the others share the rest. When the words together are too long for that, the
 * padding is what is left, the same on every side. The kit's layout rules compute them; the
 * element only holds them.
 *
 * The element is the box. Each option is a key stop whose [Stop.element] is this element's id;
 * option `k` is part `k` ([ScreenFrame.partOf]), so the screen lists the option stops in option
 * order. Option `k` sits at [optionRect] `k`. A screen may also put one stop on the box as a
 * whole, before the options, with every option inside it ([Stop.within]): then ▲ ▼ pass the
 * control in one step, and ● goes inside it. [onGrey]: a control of a page on grey
 * ([ScreenFrame.onGrey]), white with the line of a card, where others are a grey box.
 */
data class Segmented(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val options: List<String>,
    val selected: Int,
    val widths: List<Double>,
    override val spoken: Spoken? = null,
    val onGrey: Boolean = false,
) : Element {
    init {
        require(widths.size == options.size) {
            "Segmented ${id.id} has ${options.size} options and ${widths.size} widths"
        }
    }

    override fun at(rect: RectPx): Element = copy(rect = rect)

    /**
     * The place of option [k], in the coordinates of [rect]: [Dims.SEG_INSET] inside the box,
     * [Dims.SEG_GAP] between two options, each option as wide as [widths] says.
     */
    fun optionRect(k: Int): RectPx {
        require(k in options.indices) { "Segmented ${id.id} has no option $k" }
        return RectPx(
            x = rect.x + Dims.SEG_INSET + widths.take(k).sum() + k * Dims.SEG_GAP,
            y = rect.y + Dims.SEG_INSET,
            w = widths[k],
            h = rect.h - 2 * Dims.SEG_INSET,
        )
    }
}

/**
 * The place of a switch whose options are elements of their own, such as the cards of a setting:
 * a box round all of them that draws nothing. Its stop is the switch as a whole, with the
 * options' stops inside it ([Stop.within], rule 28). The options lie over it, so it comes before
 * them in the frame's elements.
 */
data class OptionGroup(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** A line across the page between two parts of it, as high as its rect. Not a stop (KE-197). */
data class Divider(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** The band behind the category chips of a picker. Not a stop. */
data class ChipBand(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * One category chip, its own stop. [slot]: the category's icon. [isClear]: the ✕ chip that shows
 * all categories. [picked]: this chip's category is the filter. [stripX]: the chip's x in the
 * strip before the strip scroll; [rect] holds its place on screen.
 */
data class Chip(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val slot: IconRef?,
    val isClear: Boolean,
    val picked: Boolean,
    val stripX: Int,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** One colour tile of a swatch grid. A stop. */
data class Swatch(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val colour: ColourRef,
    val name: String,
    val selected: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The grey drafting-paper panel with an optional inner element on it. The inner element is never
 * in the frame's elements and never a stop; its id is `<id>.inner`, and its rect a place in the
 * frame, as the panel's is. [border]: a line round the paper's edge. [shadow]: the soft
 * shadow of a card round the inner element; off for one that draws its own.
 */
data class Panel(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val inner: Element?,
    override val spoken: Spoken? = null,
    val border: Boolean = false,
    val shadow: Boolean = true,
) : Element {
    /** Moves the panel and its inner element together (KE-69). */
    override fun at(rect: RectPx): Element =
        copy(rect = rect, inner = inner?.movedWith(this.rect, rect))
}

/** The construction tape over something that ships later, turned by [angleDeg]. */
data class Tape(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val text: String,
    val angleDeg: Double,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * An arrow with a title and a text, beside an example. [title]: one line, at [TITLE_PX]. [sub]:
 * split in [TextStyle.SMALL] in the room beside the arrow, `rect.w - ARROW_ROOM`, as it is drawn.
 */
data class Callout(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val arrow: ArrowDir,
    val title: String,
    val sub: List<String>,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /** The title: the Karoo's radio row and dialog option, 14 sp, SemiBold. */
        const val TITLE_PX = 26.0
        const val TITLE_WEIGHT = 600

        /** The height of the title's line. */
        const val TITLE_LINE = TITLE_PX * 1.2

        /**
         * The advance of the design's arrow sign at 44 px. The view's arrow, on the middle of its
         * 44 px mark box at the edge, inks inside it.
         */
        const val ARROW_ADVANCE = 36.09375

        /** Between the arrow and the texts. */
        const val ARROW_GAP = 10.0

        /**
         * What the arrow takes of a callout's width: [ARROW_ADVANCE], then [ARROW_GAP]. The title
         * and the sub have the rest, `rect.w - ARROW_ROOM`: the screen splits the sub in it and
         * the view draws both in it, from `ARROW_ROOM` on with the arrow on the left, up to
         * `rect.w - ARROW_ROOM` with the arrow on the right (KE-37).
         */
        const val ARROW_ROOM = ARROW_ADVANCE + ARROW_GAP

        /** The texts' room in a callout [width] wide: what the arrow leaves of it. */
        fun textRoom(width: Double): Double = width - ARROW_ROOM

        /** Where the texts' room starts: after the arrow on the left, else at the left edge. */
        fun textLeft(arrow: ArrowDir): Double = if (arrow == ArrowDir.LEFT) ARROW_ROOM else 0.0
    }
}

/** The direction of a callout's arrow. */
enum class ArrowDir { LEFT, RIGHT }

/** A numbered step. [picture] `null`: no picture box. [lines]: split in [TextStyle.BODY]. */
data class Step(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val n: Int,
    val picture: PictureRef?,
    val lines: List<String>,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * A mark of the kit with a text after it, or alone (KE-214): a line of a list, the arrows between
 * two things, or a [Tag] on its own. [lines]: split in [TextStyle.BODY]; a tag has one, in
 * [Tag.STYLE], and an arrow none. [colour]: a tag's own, `null` for the accent colour.
 */
data class MarkText(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val mark: MarkId,
    val look: MarkLook,
    val lines: List<String> = emptyList(),
    val colour: ColourRef? = null,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /** The disc in front of a line of a list, and where the line's text starts. */
        const val DISC = 28.0
        const val TEXT_X = DISC + 14
    }
}

/**
 * How a [MarkText] looks, its mark in the accent colour: [LIST] on a disc before the first of the
 * lines, [ALONE] in the middle of its rect, [TAG] in the outline of a tag, which can have a colour
 * of its own.
 */
enum class MarkLook { LIST, ALONE, TAG }

/**
 * A card on a home page: the hint card or the news card. A stop. [title]: a hint card's title
 * lines, already split at its text column, or a news card's tag line, one line. [lines]: one list
 * per item, each holding that item's split lines. [version], [badge] and [more] are set on a news
 * card only.
 */
data class Card(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val kind: CardKind,
    val title: List<String>,
    val lines: List<List<String>>,
    val version: String?,
    val badge: String?,
    val more: String?,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** [HINT]: a hint card. [NEWS]: a news card. */
enum class CardKind { HINT, NEWS }

/** Where the tick of a selected card sits: in the corner or by the name. */
enum class TickAt { CORNER, BY_NAME }

/**
 * A QR code, black on white. [rows]: the square matrix, one string of `1` (dark) and `0` per
 * row.
 */
data class Qr(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val rows: List<String>,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * A text link that is a stop, drawn as [look]. [mark]: for [LinkLook.BUTTON], the mark before
 * the word, `null` for a word alone. [outline]: for [LinkLook.BUTTON], the pill's outline at all
 * times. [accent]: that pill filled in the rider's colour, for the one way on of a page.
 */
data class Link(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val text: String,
    override val spoken: Spoken? = null,
    val look: LinkLook = LinkLook.PLAIN,
    val mark: MarkId? = null,
    val outline: Boolean = true,
    val accent: Boolean = false,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * How a [Link] looks. [PLAIN]: its word in the middle, in the link colour, no ground; the ring
 * shows it is a button only while it has the focus. [BUTTON]: a pill holding [Link.mark], if it
 * has one, and the word, drawn as a row's icon and second line, in colours the focus never
 * changes; the focus rings the pill ([LinkButton]).
 */
enum class LinkLook { PLAIN, BUTTON }

/**
 * The inside of a [LinkLook.BUTTON] link, in px from its left edge: the mark's middle at [MARK_X]
 * (its ink 22 px in), the word from [TEXT_X], 12 px after the mark's ink, and [END] after the
 * word. Without a mark the word has [PLAIN_PAD] on either side.
 */
object LinkButton {
    const val MARK_X = 35.0
    const val TEXT_X = 60.0
    const val END = 24.0
    const val PLAIN_PAD = 44.0

    /** The width of a button with a mark whose word is [textW] wide. */
    fun width(textW: Double): Double = TEXT_X + textW + END

    /** The width of a button without a mark whose word is [textW] wide. */
    fun plainWidth(textW: Double): Double = 2 * PLAIN_PAD + textW
}
