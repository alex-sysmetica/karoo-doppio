package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FitKey
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.isMain
import com.alex.karoo.doppio.app.core.field.isZone
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A row of cards in a cell without room for it, told by its name ([RowSign]): one card under a
 * stripe. The whole row in small is a [SmallRow], in the Karoo's list on a [PagePiece].
 */
internal object RowSigns {
    // The stripe lies between the lines x + y = FROM and x + y = TO: it starts 32.5 px from the
    // corner and is 27 px wide, clear of the card's round corner and of the main value. Only a
    // number as long as 1000.0 reaches it in the lowest cells, and is drawn over it.
    private const val FROM = 46.0
    private const val TO = 84.0

    /** The width of its darker edges. */
    private const val RIM = 1.5

    /** How far the field's own ink stays from it. */
    private const val CLEAR = 3.0

    /** The name's size on the stripe, and the room it leaves at the stripe's two ends. */
    private const val STRIPE_TEXT = 24.0
    private const val STRIPE_PAD = 5.0

    /** The room the field's own ink has: right of the line x + y = this. */
    private val INK_FROM = TO + CLEAR * sqrt(2.0)

    /**
     * The [card] with [sign] on a stripe across its top left corner, by [one]. The stripe is where
     * the icons are, so they are left out. A name that would touch it takes its next short step,
     * and one that has none left gets smaller. A second value as wide as a zone with its tenth
     * gets smaller too, where it would reach the stripe. A zone bar starts further right instead,
     * so far that its corner is clear (KE-206). The rest stands where it stands without the
     * stripe, within a few pixels, and the number is no larger.
     *
     * All of this is chosen for the card's texts with a 0 for every digit, and for the second
     * value the card is fitted with ([fitSecond]): so nothing moves while a value counts, nor when
     * it goes for a moment and comes back. One digit more can move the second value by a few
     * pixels, as it does in every Header field.
     *
     * The header band is the whole card, as for a row of cards ([CardRow.plan]): cut at a band,
     * the stripe would break in a cell that gets lower.
     */
    fun striped(
        sign: String,
        card: FieldSpec,
        le: LayoutEnv,
        one: (FieldSpec) -> FieldPlan,
    ): FieldPlan {
        val values = card.content as FieldContent.Values
        val still = still(values)
        val steps = listOf(values.name.full) + values.name.shorts

        /** The share of its native size the number has without the stripe: it never gets more. */
        var most = 1.0

        /** The same of a main of one digit, which a zone bar's line follows. */
        var oneDigit = 1.0

        /** The widest a zone bar may be. */
        var bar = card.style.secondaryRules.barMost

        /** [of] with its name's step [step], its second value [down] steps smaller. */
        fun plan(of: FieldContent.Values, down: Int, step: Int): FieldPlan {
            val name = FieldName(steps[step], steps.drop(step + 1))
            val rules =
                SecondaryRules.smaller(card.style.secondaryRules, down, most, bar, oneDigit)
            val plan = one(
                card.copy(
                    content = of.copy(name = name),
                    style = card.style.copy(secondaryRules = rules),
                    tapIcon = null,
                ),
            )
            return plan.copy(ops = plan.ops.filter { it !is DrawOp.Icon })
        }

        /** The longest step of the name that is clear, else its last. */
        fun stepAt(down: Int): Int = steps.indices.firstOrNull { step ->
            plan(still, down, step).ops.all { !isName(it, values) || clear(it, le) }
        } ?: steps.lastIndex
        val free = plan(still, 0, 0)
        // Half a pixel more, as the size is cut to a whole one.
        fun share(of: FieldPlan) = (of.fit.main + 0.5) / card.cell.m.valueSize
        val digit = still.copy(main = MainText.Text("0", live = true))
        val one = if (card.style.zoneBar) plan(digit, 0, 0) else free
        most = share(free)
        oneDigit = share(one)
        // The top left corner of the bar's first part is what is nearest to the stripe.
        val corner = free.ops.filterIsInstance<DrawOp.Box>().firstOrNull { it.role.isZone }
        if (corner != null && card.style.zoneBar) {
            bar = JsMath.floor(card.cell.inkRight - (INK_FROM - corner.t))
        }
        val whole = stepAt(0)
        val downs = 0..card.style.secondarySize - SecondarySize.MINUS_3.step
        val (down, step) = downs.asSequence().map { it to if (it == 0) whole else stepAt(it) }
            .firstOrNull { (down, step) ->
                plan(still, down, step).ops.all { !isSecond(it) || clear(it, le) }
            } ?: (0 to whole)
        val plan = plan(values, down, step)
        val ops = plan.ops.map { if (isName(it, values)) shrunk(it as DrawOp.Line, le) else it }
        return plan.copy(ops = stripe(sign, le) + ops, headerBandPx = plan.h)
    }

    /** [values] as the card is fitted, with a 0 for every digit of its numbers. */
    private fun still(values: FieldContent.Values): FieldContent.Values {
        val main = values.main
        val second = fitSecond(values)
        return values.copy(
            main = if (main is MainText.Text) main.copy(text = FitKey.shapeOf(main.text)) else main,
            second = if (second is Second.Text) {
                second.copy(text = FitKey.shapeOf(second.text))
            } else {
                second
            },
        )
    }

    /** The words in place of a number are in the name's face too: No Sensor. */
    private fun isName(op: DrawOp, values: FieldContent.Values) =
        op is DrawOp.Line && op.face == Face.LABEL &&
            op.text != (values.main as? MainText.Words)?.text

    /** A part of the second value: its texts, or its chip. */
    private fun isSecond(op: DrawOp) =
        if (op is DrawOp.Glyph) !op.role.isMain
        else !(op is DrawOp.Line && op.face == Face.LABEL)

    private fun stripe(sign: String, le: LayoutEnv): List<DrawOp> {
        val rim = RIM * sqrt(2.0)
        return listOf(
            band(FROM, TO, ColourRole.SignRim),
            band(FROM + rim, TO - rim, ColourRole.Sign),
            slanted(sign, le),
        )
    }

    /** What lies between the lines x + y = [from] and x + y = [to]. */
    private fun band(from: Double, to: Double, role: ColourRole) =
        DrawOp.Poly(listOf(0.0, from, from, 0.0, to, 0.0, 0.0, to), role)

    /** [sign] along the stripe, reading upwards, its ink in the stripe's middle. */
    private fun slanted(sign: String, le: LayoutEnv): DrawOp.Line {
        val whole = le.metrics.text(Face.CHIP, STRIPE_TEXT, sign)
        val wide = whole.inkLeft + whole.inkRight
        val high = whole.ascent + whole.descent
        // The stripe is shortest where the letters' tops are: there it is √2 × s px long, with s
        // the line's x + y, which falls by √2 / 2 px with each px of the letters' height.
        val size = STRIPE_TEXT *
            min(1.0, (sqrt(2.0) * (FROM + TO) / 2 - 2 * STRIPE_PAD) / (wide + high))
        val box = le.metrics.text(Face.CHIP, size, sign)
        // From the ink's middle to the text's origin, before the turn and after it.
        val dx = -(box.inkRight - box.inkLeft) / 2
        val dy = (box.ascent - box.descent) / 2
        val middle = (FROM + TO) / 4
        val turn = sqrt(0.5)
        return DrawOp.Line(
            text = sign,
            x = middle + turn * (dx + dy),
            baseline = middle + turn * (dy - dx),
            size = size,
            face = Face.CHIP,
            role = ColourRole.SignInk,
            turnDeg = -45.0,
        )
    }

    /** Whether the ink of [op] is clear of the stripe: its top left corner is the nearest. */
    private fun clear(op: DrawOp, le: LayoutEnv): Boolean {
        val corner = if (op is DrawOp.Line) {
            val box = le.metrics.text(op.face, op.size, op.text)
            op.x - box.inkLeft + op.baseline - box.ascent
        } else if (op is DrawOp.Glyph) {
            val box = le.metrics.text(op.face, op.size, op.ch.toString())
            val outline = op.stroke * (1 + op.scaleY) / 2
            op.x - box.inkLeft + op.baseline - box.ascent * op.scaleY - outline
        } else if (op is DrawOp.Box) {
            op.l + op.t
        } else {
            return true
        }
        return corner >= INK_FROM
    }

    /** A name that reaches the stripe, as much smaller as it takes, its right end in its place. */
    private fun shrunk(op: DrawOp.Line, le: LayoutEnv): DrawOp.Line {
        if (clear(op, le)) return op
        val box = le.metrics.text(op.face, op.size, op.text)
        val right = op.x + box.advance
        val share = (right + op.baseline - INK_FROM) / (box.advance + box.inkLeft + box.ascent)
        return op.copy(x = right - box.advance * share, size = op.size * share)
    }
}
