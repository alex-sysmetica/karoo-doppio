package com.alex.karoo.doppio.app.field.paint

import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath

/**
 * One part of an icon as [IconMark] draws it: path data [d] in the units of the 38-unit box, and
 * how to paint it. [paint] is never [IconPaint.Union]: a union icon is split into filled parts.
 */
data class IconPart(val d: String, val paint: IconPaint)

/**
 * How an [IconPath] splits into the parts [IconMark] draws. Plain Kotlin, so it is tested on the
 * JVM.
 *
 * - [IconPaint.Fill]: one part, the whole path with its fill rule.
 * - [IconPaint.Stroke]: one part, with its width in units and its cap. Joins are always round.
 * - [IconPaint.Union]: one part per subpath, split before each `M`, each filled non-zero.
 *   [IconMark] unites them: the subpaths wind against each other, so one non-zero fill of the
 *   whole path would cancel them.
 */
object IconParts {
    private val beforeEachMove = Regex("(?=M)")

    fun of(path: IconPath): List<IconPart> = when (val paint = path.paint) {
        is IconPaint.Fill, is IconPaint.Stroke -> listOf(IconPart(path.d, paint))
        IconPaint.Union -> path.d.split(beforeEachMove)
            .filter { it.isNotBlank() }
            .map { IconPart(it, IconPaint.Fill(evenOdd = false)) }
    }
}
