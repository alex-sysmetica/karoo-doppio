package com.alex.karoo.doppio.ui.android.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.toPx
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import kotlin.math.roundToInt

/**
 * The view of [Option]: a card with its flag or its inner element in front, the title and the sub
 * lines, the sample at the right, and the tick. A language option has its one sub on the title's
 * line, at the right before the tick. An unavailable one is faded, its inner element once more
 * ([drawChild]). A note ([OptionVariant.NOTE]) is filled grey with its words grey, and has no
 * border and no tick; on grey ([Option.onGrey]) it has an outline and no fill. A warning
 * ([OptionVariant.WARNING]) is filled in the warning colour, with a chevron in the tick's place.
 * An option's icon is drawn as a row's, in the row icon colour (grey on a note). The factory makes
 * it; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class OptionView(context: Context, factory: ElementViewFactory) : ElementView<Option>(context) {
    private val lead = InnerElement(this, factory)
    private val chrome = CardChrome()
    private val texts = TitleBlock()
    private val samplePen = TextPen()
    private val asidePen = TextPen()
    private val flagBox = RectF()
    private val iconBox = RectF()
    private val tick = RectF()
    private var option: Option? = null
    private var deps: UiDeps? = null
    private var textLeft = 0f
    private var radius = CardChrome.RADIUS

    /** The ring follows the card's own corner. */
    override val focus: FocusLook
        get() = FocusLook.Ring(radius.toInt() + Dims.RING_GAP + Dims.RING)

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun bind(e: Option, deps: UiDeps) {
        speakOrHide(e.spoken)
        option = e
        this.deps = deps
        val palette = deps.palette
        radius = if (e.onGrey) CardChrome.LIST_RADIUS else CardChrome.RADIUS
        chrome.fade(this, e.enabled)
        lead.show(e.lead, e.rect, deps)

        val inner = e.lead
        textLeft = when {
            e.icon != null -> ICON_X + ICON + ICON_GAP
            inner != null -> {
                val gap = if (e.onGrey) Dims.LIST_LEAD_GAP.toFloat() else GAP
                (inner.rect.toPx().right - e.rect.toPx().left) + gap
            }
            e.flag != null -> LEFT + FLAG_W + GAP
            else -> LEFT
        }
        samplePen.set(
            deps.fonts,
            TextFamily.CONDENSED,
            SAMPLE_WEIGHT,
            SAMPLE_SIZE,
            palette.sample,
            SAMPLE_TRACKING,
        )
        val grey = when {
            warns(e) -> palette.onWarning
            e.enabled -> chrome.subColour(palette, e.selected)
            else -> palette.unavailableSub
        }
        val language = e.variant == OptionVariant.LANGUAGE
        val ink = when {
            warns(e) -> palette.onWarning
            note(e) -> palette.muted
            else -> palette.text
        }
        texts.bind(e.title, if (language) emptyList() else e.sub, deps, ink, grey, e.tag)
        asidePen.set(deps.fonts, TextStyle.SMALL, grey)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val option = option ?: return
        val deps = deps ?: return
        val palette = deps.palette
        val w = width.toFloat()
        val h = height.toFloat()
        val note = note(option)
        val warns = warns(option)
        if (warns) chrome.drawWarning(canvas, w, h, palette)
        else if (note && option.onGrey) chrome.drawNoteOnGrey(canvas, w, h, palette)
        else if (note) chrome.drawNote(canvas, w, h, palette)
        else chrome.drawCard(canvas, w, h, palette, option.selected, radius)
        option.icon?.let {
            iconBox.set(ICON_X, (h - ICON) / 2, ICON_X + ICON, (h + ICON) / 2)
            val ink = when {
                warns -> palette.onWarning
                note -> palette.muted
                else -> palette.rowIcon
            }
            deps.icons.draw(canvas, it, iconBox, 0f, ink, standIn = palette.fill2)
        }
        if (note || warns) {
            texts.draw(canvas, textLeft, h)
            if (warns) {
                val x = w - CHEVRON_RIGHT - CHEVRON_W / 2
                val slot = MarkSlot.CHEVRON
                val ink = palette.onWarning
                Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, slot, x, h / 2, ink)
            }
            return
        }
        option.flag?.let { flag ->
            flagBox.set(LEFT, (h - FLAG_H) / 2, LEFT + FLAG_W, (h + FLAG_H) / 2)
            // A flag is a bitmap in its own colours: the ink is never used.
            val ink = palette.text
            deps.icons.draw(canvas, flag, flagBox, FLAG_RADIUS, ink, standIn = palette.fill2)
        }
        // A title alone stays in the middle.
        val padded = option.onGrey && option.sub.isNotEmpty()
        val from = if (padded) Heights.LIST_OPTION_PAD_TOP.toFloat() else null
        texts.draw(canvas, textLeft, h, from)
        if (option.variant == OptionVariant.LANGUAGE) {
            option.sub.firstOrNull()?.let { aside ->
                val top = (h - ASIDE_PITCH) / 2
                asidePen.draw(canvas, aside, 0f, top, w - RIGHT, ASIDE_PITCH, TextAlign.END)
            }
        }
        val lines = option.sample
        val top = (h - lines.size * SAMPLE_PITCH) / 2
        for (i in lines.indices) {
            val y = top + i * SAMPLE_PITCH
            samplePen.draw(canvas, lines[i], 0f, y, w - RIGHT, SAMPLE_PITCH, TextAlign.END)
        }
        if (option.onGrey) chrome.optionTickBox(w, h, tick, Dims.LIST_PAD.toFloat())
        else chrome.optionTickBox(w, h, tick)
        chrome.drawTick(canvas, tick, palette, deps.icons, option.selected)
    }

    /**
     * The inner element of an unavailable option, faded in a layer as large as the option. A view's
     * own alpha would cut it at its bounds, and an icon's marks are drawn past them.
     */
    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (option?.enabled != false) return super.drawChild(canvas, child, drawingTime)
        val alpha = (LEAD_UNAVAILABLE * OPAQUE).roundToInt()
        val save = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), alpha)
        val more = super.drawChild(canvas, child, drawingTime)
        canvas.restoreToCount(save)
        return more
    }

    private fun note(e: Option): Boolean = e.variant == OptionVariant.NOTE

    private fun warns(e: Option): Boolean = e.variant == OptionVariant.WARNING

    private companion object {
        /** The border and the padding in front of the content. */
        const val LEFT = CardChrome.BORDER + 18f

        /** The border and the padding behind it: the tick's place. */
        const val RIGHT = CardChrome.BORDER + 54f
        const val GAP = 16f

        /** A row's icon: 44 px, its ink starting about where the words would. */
        const val ICON = 44f
        const val ICON_X = 12f
        const val ICON_GAP = 14f

        /** Behind the chevron of a warning. */
        const val CHEVRON_RIGHT = 20f

        const val FLAG_W = 52f
        const val FLAG_H = 36f
        const val FLAG_RADIUS = 4f

        /** A language option's sub, on the title's line: one line of [TextStyle.SMALL]. */
        val ASIDE_PITCH = TextStyle.SMALL.pitchPx.toFloat()

        const val SAMPLE_SIZE = 18f
        const val SAMPLE_WEIGHT = 600
        const val SAMPLE_PITCH = SAMPLE_SIZE * 1.1f

        /** In em. */
        const val SAMPLE_TRACKING = 0.03f

        /** The opacity of an unavailable option's inner element, on top of the option's own. */
        const val LEAD_UNAVAILABLE = 0.4f
        const val OPAQUE = 255
    }
}
