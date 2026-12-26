package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle

/**
 * The tag Auto-switch (KE-184) of a value that switches by itself: in the lists of values, on the
 * page of a Blend and on the house blends. It is in the rider's theme colour.
 */
object AutoTag {
    /**
     * The tag [at] the title or the second line, after the last of its [lines], when the line, the
     * gap and the tag fit in [room]; else under every line.
     */
    fun beside(ctx: BuildCtx, lines: List<String>, at: TagAt, room: Double): Tag {
        val style = if (at == TagAt.TITLE) TextStyle.TITLE else TextStyle.SUB
        val word = ctx.t[StringIds.AUTO_SWITCH]
        val line = lines.lastOrNull()?.let { ctx.measure.width(it, style) } ?: 0.0
        val tag = Tag.width(ctx.measure.width(word, Tag.STYLE))
        val fits = line + Tag.GAP + tag <= room
        return Tag(MarkIds.AUTO_SWITCH, word, if (fits) at else TagAt.BELOW)
    }

    /** The tag under every line of a card. */
    fun below(ctx: BuildCtx): Tag =
        Tag(MarkIds.AUTO_SWITCH, ctx.t[StringIds.AUTO_SWITCH], TagAt.BELOW)

    /** [name], the name of [value], as a screen reader says it: with the tag's word after it. */
    fun spoken(ctx: BuildCtx, value: ValueDef, name: String): String =
        if (value.auto) ctx.texts.joinComma(name, ctx.t[StringIds.AUTO_SWITCH]) else name
}
