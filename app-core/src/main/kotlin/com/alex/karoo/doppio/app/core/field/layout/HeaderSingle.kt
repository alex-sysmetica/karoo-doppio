package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.MainText
import kotlin.math.min

/**
 * A single in Header under Main size Same for all: its main the size its Header neighbours' mains
 * are, at most, and its header as a single's. Without Same for all a single is [SingleLayout].
 */
internal object HeaderSingle : FieldLayout {
    private const val NO_NUMBER = "--"

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val values = spec.content
        require(values is FieldContent.Values && values.second == null) {
            "HeaderSingle plans a main value alone, not $values"
        }
        val main = values.main
        val fitText = when (main) {
            is MainText.Text -> main.text
            MainText.Dashes -> values.nameProbe?.main ?: NO_NUMBER
            is MainText.Words -> throw IllegalArgumentException("words are EmptyLayout's: $main")
        }
        val cell = spec.cell
        val same = HeaderLayout.sameMain(cell, spec.style, spec.env, le)
        val size = min(ValueRun.aloneSize(cell, fitText, le), same)
        val role =
            if (main is MainText.Text && !main.live) ColourRole.IdleIcon else ColourRole.SingleIcon
        val header = NameLines.header(
            cell = cell,
            name = values.name,
            icons = values.icons.map { HeaderIcon(it, role) },
            options = HeaderOptions(
                NameMode.of(spec.style.longNames),
                spec.style.secondaryRules.iconPairGap,
                noOverflow = true,
                iconDx = NameLines.inkDx(cell, spec.style.secondaryRules, le),
                byShape = spec.style.secondaryRules.baselineIconsByShape,
            ),
            le = le,
        )
        val value = ValueRun.place(
            text = if (main is MainText.Text) main.text else NO_NUMBER,
            size = size,
            anchor = Anchor.RIGHT,
            x = cell.valueRight,
            baseline = cell.baseline.toDouble(),
            role = ColourRole.Text,
            le = le,
        )
        return FieldPlan(
            w = cell.m.w,
            h = cell.m.h,
            ops = header.ops + value,
            fit = FitInfo(
                main = size,
                second = 0,
                secondText = null,
                step = 0,
                stepDown = 0,
                name = header.name.text,
                nameSize = header.name.size,
                sameSize = same,
                cellExact = cell.exact,
                secondBaseline = null,
                labelTop = null,
                iconY = null,
            ),
            headerBandPx = 0,
        )
    }
}
