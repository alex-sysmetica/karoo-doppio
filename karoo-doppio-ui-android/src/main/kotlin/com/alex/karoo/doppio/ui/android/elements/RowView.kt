package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Heights
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The view of [Row], in its four kinds. A line over the row and one inside its bottom edge, both
 * edge to edge: rows stack without a gap, so two lines fall on each other.
 *
 * The focus is a fill of the whole row, which the host draws under this view. A focused row is
 * `isActivated`: it then draws no ground of its own, and its grey words and marks turn stronger.
 */
class RowView(context: Context) : ElementView<Row>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slot = RectF()
    private val texts = TitleBlock()
    private val toggle = ToggleMark()
    private val name = TextPen()
    private val count = TextPen()
    private var row: Row? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook = FocusLook.Fill

    override fun bind(e: Row, deps: UiDeps) {
        speakOrHide(e.spoken)
        row = e
        this.deps = deps
        dress(e, deps)
        invalidate()
    }

    override fun setActivated(activated: Boolean) {
        super.setActivated(activated)
        dress(row ?: return, deps ?: return)
    }

    /** Takes the texts in their colours: stronger greys on the focus fill. */
    private fun dress(row: Row, deps: UiDeps) {
        val palette = deps.palette
        when (row.kind) {
            RowKind.NAV, RowKind.STATIC, RowKind.ACTION ->
                texts.bind(row.title, row.sub, deps, palette.text, grey(deps), row.tag)
            RowKind.SWITCH -> {
                toggle.bind(row.on == true, row.toggleWord.orEmpty(), deps, this, onGrey = isActivated)
                texts.bind(row.title, row.sub, deps, palette.text, grey(deps))
            }
            RowKind.SECTION -> {
                val sans = TextFamily.SANS
                val ink = palette.text
                name.set(deps.fonts, sans, NAME_WEIGHT, NAME_SIZE, ink, NAME_TRACKING)
                count.set(deps.fonts, sans, COUNT_WEIGHT, COUNT_SIZE, palette.mutedOnGrey)
            }
        }
    }

    private fun grey(deps: UiDeps): Int =
        if (isActivated) deps.palette.mutedOnGrey else deps.palette.muted

    private fun textLeft(row: Row): Float =
        if (row.icon == null && row.swatch == null) PAD else PAD + SLOT + GAP

    override fun onDraw(canvas: Canvas) {
        val row = row ?: return
        val deps = deps ?: return
        if (row.enabled && row.kind != RowKind.STATIC) return drawRow(canvas, row, deps)
        // Not the view's alpha: a faded view is cut at its bounds, and with it the line over it.
        val alpha = (CardChrome.UNAVAILABLE * OPAQUE).roundToInt()
        canvas.saveLayerAlpha(0f, -LINE, width.toFloat(), height.toFloat(), alpha)
        drawRow(canvas, row, deps)
        canvas.restore()
    }

    private fun drawRow(canvas: Canvas, row: Row, deps: UiDeps) {
        val palette = deps.palette
        val w = width.toFloat()
        val h = height.toFloat()
        if (!isActivated) {
            val band = row.kind == RowKind.SECTION && !row.onGrey
            paint.color = if (band) palette.sectionBand else palette.page
            canvas.drawRect(0f, 0f, w, h, paint)
        }
        // On a whole px, so that an icon and a mark stay sharp on a row of 103.
        val middle = ((height + 1) / 2).toFloat()
        when (row.kind) {
            RowKind.NAV, RowKind.STATIC, RowKind.ACTION -> {
                drawSlot(canvas, row, deps, middle)
                texts.draw(canvas, textLeft(row), h)
                if (row.kind != RowKind.ACTION) drawChevron(canvas, deps, middle)
            }
            RowKind.SWITCH -> {
                texts.draw(canvas, PAD, h)
                toggle.draw(canvas, w - PAD, middle, wordCentreY = h / 2)
            }
            RowKind.SECTION -> drawSection(canvas, row, deps, middle)
        }
        paint.color = palette.divider
        canvas.drawRect(0f, -LINE, w, 0f, paint)
        canvas.drawRect(0f, h - LINE, w, h, paint)
    }

    private fun drawChevron(canvas: Canvas, deps: UiDeps, middle: Float) {
        val ink = if (isActivated) deps.palette.mutedOnGrey else deps.palette.chevron
        val x = width - PAD - CHEVRON_W / 2
        Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, MarkSlot.CHEVRON, x, middle, ink)
    }

    /** The row's icon, or its round swatch in the same place. */
    private fun drawSlot(canvas: Canvas, row: Row, deps: UiDeps, middle: Float) {
        val palette = deps.palette
        slot.set(PAD, middle - SLOT / 2, PAD + SLOT, middle + SLOT / 2)
        val swatch = row.swatch
        val icon = row.icon
        if (swatch != null) {
            paint.color = palette.swatch(swatch)
            canvas.drawOval(slot, paint)
        } else if (icon != null) {
            val ink = palette.rowIcon
            deps.icons.draw(canvas, icon, slot, SLOT_RADIUS, ink, standIn = palette.fill2)
        }
    }

    /** The category's icon, name and count, and the fold mark at the right. */
    private fun drawSection(canvas: Canvas, row: Row, deps: UiDeps, middle: Float) {
        val palette = deps.palette
        val h = height.toFloat()
        var x = PAD
        row.icon?.let { icon ->
            // The drawable is drawn larger than its slot, centred on it, as the design draws it.
            val centre = x + SECTION_ICON / 2
            val half = SECTION_ICON_DRAW / 2
            slot.set(centre - half, middle - half, centre + half, middle + half)
            val ink = palette.sectionIcon
            deps.icons.draw(canvas, icon, slot, SECTION_RADIUS, ink, standIn = palette.fill2)
            x += SECTION_ICON + SECTION_GAP
        }
        // A section header is one line, its name: the kit never splits it.
        val title = row.title.firstOrNull().orEmpty()
        name.draw(canvas, title, x, (h - NAME_SIZE) / 2, 0f, NAME_SIZE)
        row.count?.let {
            x += name.width(title) + SECTION_GAP
            count.draw(canvas, it, x, (h - COUNT_SIZE) / 2, 0f, COUNT_SIZE)
        }
        val open = row.open ?: return
        val mark = if (open) MarkIds.FOLD_OPEN else MarkIds.FOLD_CLOSED
        val foldX = width - PAD - MarkSlot.FOLD.box / 2
        Marks.draw(canvas, deps.icons, mark, MarkSlot.FOLD, foldX, middle, palette.foldMark)
    }

    private companion object {
        /** The line over the row and the one at its bottom. */
        const val LINE = 2f
        const val PAD = 24f
        const val GAP = 18f
        const val SECTION_GAP = 14f
        const val OPAQUE = 255

        const val SLOT = 44f
        const val SLOT_RADIUS = 10f
        const val SECTION_ICON = 28f

        /**
         * The size a header icon's drawable is drawn at, centred on its [SECTION_ICON] slot: the
         * approved design's ink of about 26 px with a 2.6 px line.
         */
        const val SECTION_ICON_DRAW = 33.6f
        const val SECTION_RADIUS = 6f

        /** A band's name: SemiBold, as the Karoo's own section bands. */
        const val NAME_SIZE = 23f
        const val NAME_WEIGHT = 600

        /** In em. */
        const val NAME_TRACKING = 0.02f
        const val COUNT_SIZE = 20f
        const val COUNT_WEIGHT = 500
    }
}

/** The width a chevron takes at the right end of a row or a card: less than its slot. */
internal const val CHEVRON_W = 12f

/**
 * A title with its sub lines under it, one block in the middle of a height: the texts of a row, a
 * switch box, an option and a hint card. One per view. The lines come split: it draws every one
 * and cuts none. A [Tag] stands where it says, after a line or under all of them.
 */
internal class TitleBlock {
    private val titlePen = TextPen()
    private val subPen = TextPen()
    private val tagMark = TagMark()
    private var title: List<String> = emptyList()
    private var sub: List<String> = emptyList()
    private var tagAt: TagAt? = null

    /** Takes the title's lines, the sub lines, their two colours and the block's tag. */
    fun bind(
        title: List<String>,
        sub: List<String>,
        deps: UiDeps,
        ink: Int,
        subInk: Int,
        tag: Tag? = null,
    ) {
        titlePen.set(deps.fonts, TextStyle.TITLE, ink)
        subPen.set(deps.fonts, TextStyle.SUB, subInk)
        tagMark.bind(tag, deps)
        this.title = title
        this.sub = sub
        tagAt = tag?.at
    }

    /** Draws the block from [left], in the middle of [height], or from [from] down. */
    fun draw(canvas: Canvas, left: Float, height: Float, from: Float? = null) {
        val subBlock = if (sub.isEmpty()) 0f else GAP + sub.size * SUB_PITCH
        val tagBlock = if (tagAt == TagAt.BELOW) TAG_LINE else 0f
        var top = from ?: ((height - title.size * TITLE_PITCH - subBlock - tagBlock) / 2)
        for (line in title) {
            titlePen.draw(canvas, line, left, top, 0f, TITLE_PITCH)
            top += TITLE_PITCH
        }
        if (tagAt == TagAt.TITLE) after(titlePen, title, canvas, left, top - TITLE_PITCH / 2)
        top += GAP
        for (line in sub) {
            subPen.draw(canvas, line, left, top, 0f, SUB_PITCH)
            top += SUB_PITCH
        }
        if (tagAt == TagAt.SUB) after(subPen, sub, canvas, left, top - SUB_PITCH / 2)
        if (tagAt == TagAt.BELOW) tagMark.draw(canvas, left, top + TAG_LINE / 2)
    }

    /** The tag after the last of [lines], its middle at [middle]. */
    private fun after(
        pen: TextPen,
        lines: List<String>,
        canvas: Canvas,
        left: Float,
        middle: Float,
    ) {
        val end = left + (lines.lastOrNull()?.let(pen::width) ?: 0f)
        tagMark.draw(canvas, ceil(end) + Tag.GAP.toFloat(), middle)
    }

    private companion object {
        /** Between the title and the sub lines. */
        const val GAP = 2f
        val TITLE_PITCH = TextStyle.TITLE.pitchPx.toFloat()
        val SUB_PITCH = TextStyle.SUB.pitchPx.toFloat()
        const val TAG_LINE = Heights.TAG_LINE.toFloat()
    }
}

/**
 * [text] as it is, or cut at its end with an ellipsis where it is wider than [room]. Only a pill's
 * word is cut: titles wrap.
 */
internal fun TextPen.cut(text: String, room: Float): String {
    if (width(text) <= room) return text
    var end = text.length
    while (end > 0 && width(text.substring(0, end) + ELLIPSIS) > room) end--
    // Never half of a character.
    if (end > 0 && text[end - 1].isHighSurrogate()) end--
    return text.substring(0, end) + ELLIPSIS
}

private const val ELLIPSIS = "…"
