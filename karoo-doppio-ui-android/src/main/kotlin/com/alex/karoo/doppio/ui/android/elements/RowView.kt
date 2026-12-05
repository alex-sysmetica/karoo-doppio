package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.UiFonts
import kotlin.math.roundToInt

/**
 * The view of [Row], in its four kinds. A line over the row and one inside its bottom edge, both
 * edge to edge: rows stack without a gap, so two lines fall on each other.
 *
 * The focus is a fill of the whole row, which the host draws under this view. A focused row is
 * `isActivated`: it then draws no ground of its own, and its grey words and marks turn darker.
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

    /** Takes the texts in their colours: darker greys on the focus fill. */
    private fun dress(row: Row, deps: UiDeps) {
        val palette = deps.palette
        when (row.kind) {
            RowKind.NAV, RowKind.STATIC -> {
                val room = row.rect.w.toFloat() - PAD - CHEVRON_W - GAP - textLeft(row)
                texts.bind(row.title, row.sub, room, deps.fonts, palette.text, grey(deps))
            }
            RowKind.SWITCH -> {
                toggle.bind(row.on == true, row.toggleWord.orEmpty(), deps, onGrey = isActivated)
                val room = row.rect.w.toFloat() - 2 * PAD - toggle.width - SWITCH_GAP
                texts.bind(row.title, row.sub, room, deps.fonts, palette.text, grey(deps))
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
            paint.color = if (row.kind == RowKind.SECTION) palette.sectionBand else palette.page
            canvas.drawRect(0f, 0f, w, h, paint)
        }
        // On a whole px, so that an icon and a mark stay sharp on a row of 103.
        val middle = ((height + 1) / 2).toFloat()
        when (row.kind) {
            RowKind.NAV, RowKind.STATIC -> {
                drawSlot(canvas, row, deps, middle)
                texts.draw(canvas, textLeft(row), h)
                val ink = if (isActivated) palette.mutedOnGrey else palette.chevron
                val x = w - PAD - CHEVRON_W / 2
                val mark = MarkSlot.CHEVRON
                Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, mark, x, middle, ink)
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
            slot.set(x, middle - SECTION_ICON / 2, x + SECTION_ICON, middle + SECTION_ICON / 2)
            val ink = palette.sectionIcon
            deps.icons.draw(canvas, icon, slot, SECTION_RADIUS, ink, standIn = palette.fill2)
            x += SECTION_ICON + SECTION_GAP
        }
        name.draw(canvas, row.title, x, (h - NAME_SIZE) / 2, 0f, NAME_SIZE)
        row.count?.let {
            x += name.width(row.title) + SECTION_GAP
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
        const val SWITCH_GAP = 16f
        const val SECTION_GAP = 14f
        const val OPAQUE = 255

        const val SLOT = 44f
        const val SLOT_RADIUS = 10f
        const val SECTION_ICON = 28f
        const val SECTION_RADIUS = 6f

        const val NAME_SIZE = 20f
        const val NAME_WEIGHT = 700

        /** In em. */
        const val NAME_TRACKING = 0.02f
        const val COUNT_SIZE = 17f
        const val COUNT_WEIGHT = 400
    }
}

/** The width a chevron takes at the right end of a row or a card: less than its slot. */
internal const val CHEVRON_W = 12f

/**
 * A title with its sub lines under it, one block in the middle of a height: the texts of a row, a
 * switch box, an option and a hint card. One per view.
 */
internal class TitleBlock {
    private val titlePen = TextPen()
    private val subPen = TextPen()
    private var title = ""
    private var sub: List<String> = emptyList()

    /** Takes the texts and their two colours. A [title] wider than [room] is cut at the end. */
    fun bind(
        title: String,
        sub: List<String>,
        room: Float,
        fonts: UiFonts,
        ink: Int,
        subInk: Int,
    ) {
        titlePen.set(fonts, TextStyle.TITLE, ink)
        subPen.set(fonts, TextStyle.SUB, subInk)
        this.title = titlePen.cut(title, room)
        this.sub = sub
    }

    /** Draws the block from [left], in the middle of [height]. */
    fun draw(canvas: Canvas, left: Float, height: Float) {
        val block = TITLE_PITCH + if (sub.isEmpty()) 0f else GAP + sub.size * SUB_PITCH
        var top = (height - block) / 2
        titlePen.draw(canvas, title, left, top, 0f, TITLE_PITCH)
        top += TITLE_PITCH + GAP
        for (i in sub.indices) {
            subPen.draw(canvas, sub[i], left, top + i * SUB_PITCH, 0f, SUB_PITCH)
        }
    }

    private companion object {
        /** Between the title and the sub lines. */
        const val GAP = 2f
        val TITLE_PITCH = TextStyle.TITLE.pitchPx
        val SUB_PITCH = TextStyle.SUB.pitchPx
    }
}

/** The height of one line, in px. */
internal val TextStyle.pitchPx: Float get() = (sizePx * pitch).toFloat()

/** [text] as it is, or cut at its end with an ellipsis where it is wider than [room]. */
internal fun TextPen.cut(text: String, room: Float): String {
    if (width(text) <= room) return text
    var end = text.length
    while (end > 0 && width(text.substring(0, end) + ELLIPSIS) > room) end--
    // Never half of a character.
    if (end > 0 && text[end - 1].isHighSurrogate()) end--
    return text.substring(0, end) + ELLIPSIS
}

private const val ELLIPSIS = "…"
