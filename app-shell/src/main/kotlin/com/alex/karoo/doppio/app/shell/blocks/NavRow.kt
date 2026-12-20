package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * A row across the screen that opens something, for the kit's [rowList]: [title], the second line
 * [sub] under it (`null`: none), with [icon] or the colour tile [swatch] in front, or neither.
 * [label] is what a screen reader says, and ● answers with [press]. The row is a row's height, or
 * as high as its title and its line need ([Heights.row]). [tag] stands after its title where it
 * fits, else under its lines. With [action] it opens nothing: ● does what it says, and it has no
 * chevron.
 */
fun navItem(
    ctx: BuildCtx,
    id: String,
    title: String,
    sub: String?,
    label: String,
    icon: IconRef? = null,
    swatch: ColourRef? = null,
    tag: FieldTag? = null,
    action: Boolean = false,
    press: (BuildCtx) -> Outcome?,
): PickerItem<BuildCtx> {
    val titleLines = Lines.split(title, TextStyle.TITLE, Dims.ROW_SUB_W, ctx.measure)
    val subLines =
        sub?.let { Lines.split(it, TextStyle.SUB, Dims.ROW_SUB_W, ctx.measure) }.orEmpty()
    val drawn = tag?.beside(ctx, titleLines, TagAt.TITLE, TAG_ROOM)
    val element = ElementId(id)
    return PickerItem(
        Row(
            id = element,
            rect = Column.rect(
                Heights.row(titleLines.size, subLines.size, drawn),
                x = 0.0,
                w = Dims.SCREEN_W.toDouble(),
            ),
            kind = if (action) RowKind.ACTION else RowKind.NAV,
            icon = icon,
            swatch = swatch,
            title = titleLines,
            sub = subLines,
            on = null,
            toggleWord = null,
            count = null,
            open = null,
            tag = drawn,
        ),
        Stop(
            id = StopId(id),
            element = element,
            pill = if (action) PillWord.SELECT else PillWord.OPEN,
            spoken = Speak.button(label),
            press = press,
        ),
    )
}

/**
 * Where a row's tag ends at the most: 8 px before the chevron, the least between a line and the
 * chevron, where the row's own texts keep 18.
 */
private const val TAG_ROOM = Dims.ROW_SUB_W + 10
