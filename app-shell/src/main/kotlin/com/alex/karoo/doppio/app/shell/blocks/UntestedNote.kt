package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines

/**
 * The [items] of one section of a list, made of [of], with a sentence in front of the first that
 * is [untested]: why it has that tag (KE-240). It is no stop. Without such an item there is none.
 */
internal fun <T> withUntestedNote(
    ctx: BuildCtx,
    section: String,
    of: List<T>,
    items: List<PickerItem<BuildCtx>>,
    untested: (T) -> Boolean,
): List<PickerItem<BuildCtx>> {
    val first = of.indexOfFirst(untested)
    if (first < 0) return items
    val lines = Lines.split(
        ctx.t[StringIds.UNTESTED_NOTE],
        TextStyle.SMALL,
        Dims.COL_W.toDouble(),
        ctx.measure,
    )
    val note = Text(
        id = ElementId("untested-$section"),
        rect = Column.rect(Heights.text(TextStyle.SMALL, lines.size)),
        style = TextStyle.SMALL,
        lines = lines,
    )
    return items.take(first) + PickerItem(note, stop = null) + items.drop(first)
}
