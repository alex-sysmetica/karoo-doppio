package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.field.paint.IconMark
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [IconLeads]: the value icons in front of a value option, as the field draws them,
 * each in the colour of its role in the element's palette, the palette the previews use. Each
 * icon is a square as high as the view, 4 px apart, in the middle of the height.
 *
 * A Baseline drawing reaches up to 4.75 units above its 38-unit box, 3.12 right of it and 2 below
 * it (KE-145), and a Header drawing's legend up to 13 past its right edge (KE-141): the view
 * draws it whole, past its own bounds, and its option does not clip it. The option's view makes
 * this view through the registry, with the field deps.
 */
@SuppressLint("ViewConstructor")
class IconLeadsView(context: Context, fieldDeps: FieldDeps) : ElementView<IconLeads>(context) {
    private val marks = IconMark(fieldDeps.paths)
    private val box = RectF()
    private var leads: IconLeads? = null
    private var inks = IntArray(0)

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: IconLeads, deps: UiDeps) {
        speakOrHide(e.spoken)
        leads = e
        val palette = FieldPalette.of(e.palette, ColourTableGen, FieldTokensGen)
        inks = IntArray(e.icons.size) { argbOf(palette, e.icons[it].role) }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val leads = leads ?: return
        val side = height.toFloat()
        leads.icons.forEachIndexed { i, lead ->
            val left = i * (side + GAP)
            box.set(left, 0f, left + side, side)
            marks.draw(canvas, lead.id, box, inks[i])
        }
    }

    private companion object {
        /** Between two icons. */
        const val GAP = 4f
    }
}

/** The colour [palette] gives [role]: the colour the field draws that role in. */
internal fun argbOf(palette: FieldPalette, role: ColourRole): Int =
    when (val fill = palette.fill(role)) {
        is Fill.Solid -> fill.argb
    }
