package com.alex.karoo.doppio.app.debug.fieldapp

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.PathParser
import androidx.core.view.children
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.PlexFamily
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The colours of the design rounds' review pages, light and dark: the field app looks like the
 * pages the fields were designed on.
 */
data class Chrome(
    val bg: Int,
    val surface: Int,
    val ink: Int,
    val muted: Int,
    val line: Int,
    val chip: Int,
    val accent: Int,
    val accentInk: Int,
    val warn: Int,
    val sel: Int,
    val selInk: Int,
) {
    companion object {
        val LIGHT = Chrome(
            bg = 0xFFF2F4F3.toInt(),
            surface = 0xFFFFFFFF.toInt(),
            ink = 0xFF131715.toInt(),
            muted = 0xFF56605B.toInt(),
            line = 0xFFD4DAD7.toInt(),
            chip = 0xFFE6EBE8.toInt(),
            accent = 0xFF0F7A4A.toInt(),
            accentInk = 0xFFFFFFFF.toInt(),
            warn = 0xFFA1460B.toInt(),
            sel = 0xFF3C423F.toInt(),
            selInk = 0xFFFFFFFF.toInt(),
        )
        val DARK = Chrome(
            bg = 0xFF0E1110.toInt(),
            surface = 0xFF171B19.toInt(),
            ink = 0xFFE8ECEA.toInt(),
            muted = 0xFF9BA5A0.toInt(),
            line = 0xFF2A312E.toInt(),
            chip = 0xFF212825.toInt(),
            accent = 0xFF32E09A.toInt(),
            accentInk = 0xFF062014.toInt(),
            warn = 0xFFF0A26B.toInt(),
            sel = 0xFFD6DCD9.toInt(),
            selInk = 0xFF111413.toInt(),
        )
    }
}

/** The kinds of text of the review pages, by face, size in dp, case and spacing. */
enum class Type(val size: Float, val caps: Boolean = false, val spacing: Float = 0f) {
    EYEBROW(13f, caps = true, spacing = 0.08f),
    H1(30f),
    H2(20f),
    H3(15f),
    BODY(15f),
    LEDE(14f),
    LABEL(12.5f),
    CHIP(12.5f),
    NOTE(11.5f),
    CAPTION(12f),
    GROUP(13f, caps = true, spacing = 0.08f),
    MONO(12f),
}

/**
 * Builds the field app's views in the review pages' look. One per screen build: [dark] follows
 * the board's theme, [heading] is the rider colour the group headings take.
 */
class Look(private val context: Context, fonts: FontBook, val dark: Boolean, val heading: Int) {
    val c: Chrome = if (dark) Chrome.DARK else Chrome.LIGHT
    private val density = context.resources.displayMetrics.density

    private val sans = fonts.plex(PlexFamily.SANS, REGULAR)
    private val sansMedium = fonts.plex(PlexFamily.SANS, MEDIUM)
    private val condensed = fonts.plex(PlexFamily.CONDENSED, SEMIBOLD)
    private val condensedBold = fonts.plex(PlexFamily.CONDENSED, BOLD)
    private val mono = fonts.plex(PlexFamily.MONO, MEDIUM)

    fun dp(v: Float): Int = (v * density).roundToInt()

    fun dp(v: Int): Int = dp(v.toFloat())

    // Text.

    fun text(value: CharSequence, type: Type, colour: Int = colourOf(type)): TextView =
        TextView(context).apply {
            text = value
            setTextColor(colour)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, type.size)
            typeface = faceOf(type)
            isAllCaps = type.caps
            letterSpacing = type.spacing
            includeFontPadding = false
            setLineSpacing(0f, if (type == Type.BODY || type == Type.LEDE) 1.35f else 1.15f)
        }

    private fun faceOf(type: Type): Typeface = when (type) {
        Type.EYEBROW, Type.H1, Type.H2, Type.H3 -> condensed
        Type.GROUP -> condensedBold
        Type.LABEL, Type.CHIP, Type.CAPTION -> sansMedium
        Type.BODY, Type.LEDE, Type.NOTE -> sans
        Type.MONO -> mono
    }

    private fun colourOf(type: Type): Int = when (type) {
        Type.EYEBROW -> c.accent
        Type.GROUP -> heading
        Type.LEDE, Type.LABEL, Type.NOTE, Type.CAPTION -> c.muted
        else -> c.ink
    }

    // Surfaces.

    fun round(fill: Int, radius: Float, stroke: Int? = null, width: Float = 1f) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            stroke?.let { setStroke(dp(width), it) }
        }

    /** A panel card: the surface colour, a hairline edge, round corners. */
    fun card(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = round(c.surface, CARD_RADIUS, c.line)
        setPadding(dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD))
    }

    /** A Karoo page under fields: its ground, round corners, the cells in rows. */
    fun board(ground: Int): Flow = Flow(context, dp(BOARD_GAP), dp(BOARD_GAP)).apply {
        background = round(ground, CARD_RADIUS)
        setPadding(dp(BOARD_GAP), dp(BOARD_GAP), dp(BOARD_GAP), dp(BOARD_GAP))
    }

    fun gap(w: Int, h: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(w), dp(h))
    }

    fun rule(): View = View(context).apply {
        setBackgroundColor(c.line)
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(1)).apply {
            topMargin = dp(10)
            bottomMargin = dp(2)
        }
    }

    // Glyphs and buttons.

    fun glyph(glyph: Glyph, colour: Int, size: Int): ImageView = ImageView(context).apply {
        setImageDrawable(GlyphDrawable(glyph, colour))
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    /** A group heading: its glyph and its name, in the rider's colour. */
    fun group(glyph: Glyph, name: String): View = row(
        glyph(glyph, heading, GROUP_GLYPH),
        text(name, Type.GROUP).apply { setPadding(dp(8), 0, 0, 0) },
    ).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(GROUP_TOP), 0, dp(4))
    }

    /** A chip button; [primary] fills it with the accent. */
    fun button(
        label: String?,
        glyph: Glyph? = null,
        primary: Boolean = false,
        onTap: () -> Unit,
    ): View {
        val fill = if (primary) c.accent else c.chip
        val ink = if (primary) c.accentInk else c.ink
        return row().apply {
            gravity = Gravity.CENTER_VERTICAL
            glyph?.let { addView(glyph(it, ink, BUTTON_GLYPH)) }
            if (label != null) {
                addView(
                    text(label, Type.CHIP, ink).apply {
                        if (glyph != null) setPadding(dp(6), 0, 0, 0)
                    },
                )
            }
            val padX = if (label == null) 8 else 12
            setPadding(dp(padX), dp(7), dp(padX), dp(7))
            background = pressable(round(fill, CHIP_RADIUS))
            isClickable = true
            setOnClickListener { onTap() }
        }
    }

    private fun pressable(content: Drawable): Drawable {
        val press = if (dark) 0x33FFFFFF else 0x22000000
        return RippleDrawable(ColorStateList.valueOf(press), content, null)
    }

    /**
     * A segmented switch, as wide as its options; past [width] it wraps. The selected option is
     * filled; a greyed switch takes no tap.
     */
    fun seg(
        options: List<String>,
        selected: Int,
        enabled: Boolean,
        width: Int = Int.MAX_VALUE,
        glyphs: List<Glyph?>? = null,
        onPick: (Int) -> Unit,
    ): Flow {
        val flow = Flow(context, 0, 0, width).apply {
            background = round(c.chip, CHIP_RADIUS)
            setPadding(dp(2), dp(2), dp(2), dp(2))
            alpha = if (enabled) 1f else GREYED
        }
        options.forEachIndexed { i, option ->
            val on = i == selected
            val ink = if (on) c.selInk else c.ink
            val item = row().apply {
                gravity = Gravity.CENTER_VERTICAL
                glyphs?.getOrNull(i)?.let { addView(glyph(it, ink, BUTTON_GLYPH)) }
                addView(
                    text(option, Type.CHIP, ink).apply {
                        maxLines = 1
                        if (glyphs?.getOrNull(i) != null) setPadding(dp(6), 0, 0, 0)
                    },
                )
                setPadding(dp(SEG_PAD_X), dp(SEG_PAD_Y), dp(SEG_PAD_X), dp(SEG_PAD_Y))
                if (on) background = round(c.sel, CHIP_RADIUS - 2)
                if (enabled && !on) {
                    isClickable = true
                    setOnClickListener { onPick(i) }
                }
            }
            flow.addView(item)
        }
        return flow
    }

    /**
     * A drop-down: the chosen option in a chip, its list in a pop-up. [dots] gives an option a
     * colour dot: its light and dark tone.
     */
    fun dropdown(
        options: List<String>,
        selected: Int,
        enabled: Boolean,
        dots: List<Pair<Int, Int>>? = null,
        onPick: (Int) -> Unit,
    ): View {
        val chip = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            dots?.getOrNull(selected)?.let { addView(dot(it, DOT)) }
            addView(
                text(options.getOrElse(selected) { "" }, Type.CHIP).apply {
                    maxLines = 1
                    setPadding(dp(if (dots != null) 7 else 2), 0, dp(4), 0)
                },
            )
            addView(glyph(Glyph.DOWN, c.muted, DOWN_GLYPH))
            setPadding(dp(6), dp(SEG_PAD_Y + 2), dp(6), dp(SEG_PAD_Y + 2))
            background = pressable(round(c.chip, CHIP_RADIUS))
            alpha = if (enabled) 1f else GREYED
        }
        if (enabled) chip.setOnClickListener { open(chip, options, selected, dots, onPick) }
        return chip
    }

    private fun open(
        anchor: View,
        options: List<String>,
        selected: Int,
        dots: List<Pair<Int, Int>>?,
        onPick: (Int) -> Unit,
    ) {
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val popup = PopupWindow(context)
        options.forEachIndexed { i, option ->
            val on = i == selected
            list.addView(
                row().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    dots?.getOrNull(i)?.let { addView(dot(it, DOT)) }
                    addView(
                        text(option, Type.CHIP, if (on) c.selInk else c.ink).apply {
                            setPadding(dp(if (dots != null) 8 else 0), 0, 0, 0)
                        },
                    )
                    setPadding(dp(10), dp(7), dp(16), dp(7))
                    background = if (on) round(c.sel, CHIP_RADIUS - 2) else null
                    isClickable = true
                    setOnClickListener {
                        popup.dismiss()
                        if (!on) onPick(i)
                    }
                },
            )
        }
        val scroll = ScrollView(context).apply {
            addView(list)
            background = round(c.surface, CHIP_RADIUS + 2, c.line)
        }
        popup.apply {
            contentView = scroll
            width = ViewGroup.LayoutParams.WRAP_CONTENT
            val tall = context.resources.displayMetrics.heightPixels * 2 / 3
            scroll.measure(UNSPECIFIED, UNSPECIFIED)
            height = minOf(scroll.measuredHeight, tall)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = dp(POPUP_LIFT).toFloat()
            isOutsideTouchable = true
            isFocusable = true
            showAsDropDown(anchor, 0, dp(4))
        }
    }

    /** A colour dot as the review pages draw a swatch: the dark tone left, the light right. */
    fun dot(tones: Pair<Int, Int>, size: Int): View = View(context).apply {
        background = SwatchDrawable(tones.first, tones.second)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    /**
     * A settings row: its name on the left and its switch against the right edge; when the
     * switch does not fit beside the name in [width], it goes under it.
     */
    fun settingRow(label: String, control: View, note: String?, greyed: Boolean, width: Int): View {
        val name = text(label, Type.LABEL).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            alpha = if (greyed) GREYED else 1f
        }
        control.measure(UNSPECIFIED, UNSPECIFIED)
        name.measure(UNSPECIFIED, UNSPECIFIED)
        val natural = (control as? Flow)?.naturalWidth() ?: control.measuredWidth
        val beside = name.measuredWidth + dp(LABEL_GAP) + natural <= width
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(ROW_GAP / 2), 0, dp(ROW_GAP / 2))
        }
        if (beside) {
            box.addView(
                row().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
                    addView(control)
                },
            )
        } else {
            box.addView(name)
            box.addView(
                control,
                LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) },
            )
        }
        note?.let { box.addView(text(it, Type.NOTE).apply { setPadding(0, dp(3), 0, 0) }) }
        return box
    }

    fun row(vararg views: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEach { addView(it) }
    }

    fun column(vararg views: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach { addView(it) }
    }

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        val UNSPECIFIED = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)

        const val CARD_RADIUS = 12f
        const val CARD_PAD = 14
        const val CHIP_RADIUS = 8f
        const val BOARD_GAP = 6
        const val SEG_PAD_X = 8
        const val SEG_PAD_Y = 4
        const val ROW_GAP = 4
        const val GROUP_TOP = 10
        const val LABEL_GAP = 10
        const val GROUP_GLYPH = 16
        const val BUTTON_GLYPH = 15
        const val DOWN_GLYPH = 13
        const val DOT = 16
        const val POPUP_LIFT = 8
        const val GREYED = 0.38f

        private const val REGULAR = 400
        private const val MEDIUM = 500
        private const val SEMIBOLD = 600
        private const val BOLD = 700
    }
}

/**
 * Lays its children left to right and wraps them onto a new line past its width, or past [limit]
 * px. A child with a fixed width gets exactly it; any other child at most the line's width. Each
 * line is as tall as its tallest child; children sit at the line's top.
 */
class Flow(
    context: Context,
    private val hGap: Int,
    private val vGap: Int,
    private val limit: Int = Int.MAX_VALUE,
) : ViewGroup(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val mode = MeasureSpec.getMode(widthSpec)
        val given = MeasureSpec.getSize(widthSpec)
        val outer = if (mode == MeasureSpec.UNSPECIFIED) limit else minOf(limit, given)
        val inner = if (outer == Int.MAX_VALUE) outer else outer - paddingLeft - paddingRight
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val upTo = if (inner == Int.MAX_VALUE) {
            any
        } else {
            MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST)
        }
        var x = 0
        var y = 0
        var line = 0
        var widest = 0
        children.filter { it.visibility != GONE }.forEach { child ->
            val fixed = child.layoutParams?.width?.takeIf { it >= 0 }
            val w = fixed?.let { MeasureSpec.makeMeasureSpec(it, MeasureSpec.EXACTLY) } ?: upTo
            child.measure(w, any)
            if (x > 0 && x + child.measuredWidth > inner) {
                x = 0
                y += line + vGap
                line = 0
            }
            x += child.measuredWidth
            widest = max(widest, x)
            x += hGap
            line = max(line, child.measuredHeight)
        }
        val w = widest + paddingLeft + paddingRight
        val h = y + line + paddingTop + paddingBottom
        setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec))
    }

    /** As wide as the children on one line, unwrapped; after a measure. */
    fun naturalWidth(): Int {
        val shown = children.filter { it.visibility != GONE }.toList()
        val gaps = hGap * (shown.size - 1).coerceAtLeast(0)
        return shown.sumOf { it.measuredWidth } + gaps + paddingLeft + paddingRight
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val inner = r - l - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var line = 0
        children.filter { it.visibility != GONE }.forEach { child ->
            if (x > 0 && x + child.measuredWidth > inner) {
                x = 0
                y += line + vGap
                line = 0
            }
            val left = paddingLeft + x
            val top = paddingTop + y
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            x += child.measuredWidth + hGap
            line = max(line, child.measuredHeight)
        }
    }

    override fun generateDefaultLayoutParams(): LayoutParams =
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
}

/** A [Glyph] stroked in one colour, scaled to its bounds, with round ends and joins. */
class GlyphDrawable(glyph: Glyph, colour: Int) : Drawable() {
    private val path: Path = paths.getOrPut(glyph) { PathParser.createPathFromPathData(glyph.d) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = colour
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val scale = minOf(b.width(), b.height()) / GRID
        paint.strokeWidth = STROKE
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.scale(scale, scale)
        canvas.drawPath(path, paint)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val GRID = 24f
        const val STROKE = 2f
        val paths = HashMap<Glyph, Path>()
    }
}

/** A round swatch: the [dark] tone on the left half, the [light] tone on the right, a soft rim. */
class SwatchDrawable(private val dark: Int, private val light: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()

    override fun draw(canvas: Canvas) {
        oval.set(bounds)
        paint.style = Paint.Style.FILL
        paint.color = dark
        canvas.drawArc(oval, HALF_START, HALF, true, paint)
        paint.color = light
        canvas.drawArc(oval, -HALF_START, HALF, true, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = RIM
        oval.inset(0.5f, 0.5f)
        canvas.drawOval(oval, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val HALF_START = 90f
        const val HALF = 180f
        const val RIM = 0x737F7F7F
    }
}

/** A frame of a fixed size that keeps its child at the top-left: a tile's picture with a ring. */
fun framed(context: Context, child: View, ring: Drawable?, pad: Int): FrameLayout =
    FrameLayout(context).apply {
        setPadding(pad, pad, pad, pad)
        background = ring
        addView(child)
    }
