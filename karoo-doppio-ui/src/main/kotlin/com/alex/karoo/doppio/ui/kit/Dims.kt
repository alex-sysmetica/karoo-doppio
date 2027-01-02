package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.engine.EngineDims

/**
 * The sizes that two or more screens or blocks share, in px, and the scale an example field is
 * drawn at. A view takes its outer size from its rect; a size only one screen uses stays in that
 * screen's file, a size only a view needs in that view's file.
 */
object Dims {
    /** The x of the content column. */
    const val COL_X = 24

    /** The width of the content column. */
    const val COL_W = 432

    /** The height of a row. */
    const val ROW_H = 103

    /**
     * The width a row's title and second line wrap at: the row less its padding, the icon, the
     * chevron and the gaps between them (`480 − 2 × 24 − 44 − 12.171875 − 2 × 18`).
     */
    const val ROW_SUB_W = 339.828125

    /** The width of the focus ring. */
    const val RING = 5

    /**
     * The gap between an element and its focus ring: none, the ring lies on the element's edge
     * (KE-105). A 2 px gap showed as a white strip between ring and border.
     */
    const val RING_GAP = 0

    /**
     * The gap between a bottom pill (Next, back) and its focus ring: on a dark pill a ring on its
     * edge was hard to see (KE-105). Skip's ring stays on its edge.
     */
    const val PILL_RING_GAP = 2

    const val SCREEN_W = 480
    const val SCREEN_H = 800

    /**
     * A list of cards on grey (`ScreenFrame.onGrey`, KE-146): a card is this far from the
     * screen's sides and from the next card, so it is wider than the content column. What it
     * holds at its right, and a field preview at its left, is [LIST_PAD] from its edge.
     */
    const val LIST_GAP = 12
    const val LIST_W = SCREEN_W - 2 * LIST_GAP
    const val LIST_PAD = 16

    /** In such a card, between the icon's box in front of a title and the title. */
    const val LIST_LEAD_GAP = 18

    /** The top of the two bottom pills. */
    const val PILL_Y = 683

    /** A segmented option's padding at each side of its word, while the room allows it. */
    const val SEG_PAD = 20

    /** The space between a segmented box and its options. */
    const val SEG_INSET = 5

    /** The space between two options of a segmented control: a focus ring never covers the next. */
    const val SEG_GAP = 8

    /** A segmented control's box. */
    const val SEG_H = 76

    /** The title bar's height. */
    const val BAR_H = 56

    /** A bottom pill: a square of this side, the back pill at x 0, the action pill at [NEXT_X]. */
    const val PILL = 100

    /**
     * Between the lowest content and the bottom pills' top: 19 px, about as much as under the
     * pills, whose [PILL] ends 17 px over the screen's edge.
     */
    const val CONTENT_GAP = 19

    /**
     * The lowest y a focused element may reach, and the content of a page that fits the screen:
     * [CONTENT_GAP] over the bottom pills, 664 (KE-105; it was 663).
     */
    const val BOTTOM = PILL_Y - CONTENT_GAP

    /** The x of the action pill. */
    const val NEXT_X = 380

    /** The top of a first-run page's body, under the Skip pill: where its heading sits. */
    const val INTRO_TOP = 72

    /** Where a first-run page's content starts under a heading at [INTRO_TOP] and its line. */
    const val SETUP_CONTENT_Y = 154

    /** The scale an example field is drawn at, laid out at its cell's size: a factor, not px. */
    const val EXAMPLE_SCALE = 0.95

    /** The corner radius of a picture in a page's body. */
    const val PICTURE_RADIUS = 16

    /** The Skip pill of a first-run page: x, y, width, height, at its least width. */
    const val SKIP_X = 318
    const val SKIP_Y = 10
    const val SKIP_W = 150
    const val SKIP_H = 52

    /**
     * Where a finger presses the Skip pill: x, y, width, height. More than the pill, which was hard
     * to hit (KE-107), and its look stays: from the screen's top and right edges down to the page's
     * heading ([INTRO_TOP]), and [SKIP_REACH_LEFT] px left of the pill, far from the dots. So it
     * never reaches into a page's body.
     */
    const val SKIP_REACH_LEFT = 40
    const val SKIP_TOUCH_X = SKIP_X - SKIP_REACH_LEFT
    const val SKIP_TOUCH_Y = 0
    const val SKIP_TOUCH_W = SCREEN_W - SKIP_TOUCH_X
    const val SKIP_TOUCH_H = INTRO_TOP

    /**
     * The room of the Skip pill, right-aligned with it: a long word (German, Polish) makes the
     * pill wider to the left, up to this, so the word keeps [SKIP_PAD] to either end (KE-105).
     * It ends where the pill's tap area starts, so the tap area holds it.
     */
    const val SKIP_ROOM = SKIP_X + SKIP_W - SKIP_TOUCH_X

    /** The least room between the Skip pill's word and either of its ends. */
    const val SKIP_PAD = 26

    /**
     * The page dots of a first-run page: x, y, width, height. Their row is centred on the Skip
     * pill's (KE-93).
     */
    const val DOTS_X = 24
    const val DOTS_H = 30
    const val DOTS_Y = SKIP_Y + (SKIP_H - DOTS_H) / 2
    const val DOTS_W = 170

    /** The faint version between the bottom pills: x, y, width, height. */
    const val VER_X = 140
    const val VER_Y = 752
    const val VER_W = 200
    const val VER_H = 24

    /**
     * The blurred edges of a page that scrolls under them, a first-run page (KE-205) for one: the
     * head, from the screen's top down to [HEAD_H], and the foot, from [FOOT_Y] down to the
     * screen's edge. A focused element is never in one: the page scrolls it clear of [INTRO_TOP]
     * and the 16 px over a focus, which is [HEAD_H], and it ends at [BOTTOM].
     */
    const val HEAD_H = INTRO_TOP + EngineDims.FOCUS_MARGIN
    const val FOOT_Y = BOTTOM
    const val FOOT_H = SCREEN_H - FOOT_Y

    /** From here down the page in the foot is too soft to read, so a tap there presses nothing. */
    const val FOOT_BLIND_Y = FOOT_Y + FOOT_H / 2

    /** The top of a text page's body, under its title bar. */
    const val TEXT_TOP = 76

    /** A section header, or a plain band, of a picker or a list. */
    const val SECTION_H = 64

    /** After an open section header and after a plain band. */
    const val SECTION_GAP = 12

    /** After the items of a section. */
    const val SECTION_TAIL = 4

    /** The band behind the category chips: its top and height. */
    const val CHIP_BAND_Y = 56
    const val CHIP_BAND_H = 94

    /** The bottom of the chip band: a picker's top limit, where a focused item stays whole. */
    const val PICKER_TOP = CHIP_BAND_Y + CHIP_BAND_H

    /** Between the chip band and the first item of a picker's list. */
    const val PICKER_LIST_GAP = 16

    /** A category chip: its side, its top and the pitch between two chips. */
    const val CHIP = 66
    const val CHIP_Y = 70
    const val CHIP_PITCH = 85

    /** The strip's first chip: at [CHIP_START], or at [CHIP_START_FILTERED] after the ✕ chip. */
    const val CHIP_START = 30
    const val CHIP_START_FILTERED = 86

    /** The ✕ chip that shows all categories: its side, x and top. */
    const val CHIP_CLEAR = 36
    const val CHIP_CLEAR_X = 34
    const val CHIP_CLEAR_Y = 85

    /**
     * A colour tile of a swatch grid: wide enough for its longest names (Raspberry, Lavender),
     * as high as its circle and name with little room (KE-105).
     */
    const val SWATCH_W = 108
    const val SWATCH_H = 109

    /** A numbered step. */
    const val STEP_H = 76
}
