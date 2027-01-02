package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.trims
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle

/**
 * The tags of a field and of its values, in the colour the page wears; on a card of Fields and of
 * Specialty fields, where they stand under one another in this order, in the field's own.
 */
enum class FieldTag(private val mark: MarkId, private val word: StringId) {
    /**
     * A value that switches by itself (KE-184): in the lists of values, on the page of a Blend and
     * of a Trio's card, on the house blends, and on the card of the field that has it.
     */
    AUTO_SWITCH(MarkIds.AUTO_SWITCH, StringIds.AUTO_SWITCH),

    /**
     * A value nobody could try, for want of its sensor (KE-240): wherever [AUTO_SWITCH] stands for
     * one that switches.
     */
    UNTESTED(MarkIds.UNTESTED, StringIds.UNTESTED),

    /**
     * A field whose temperatures leave the warm time indoors out (KE-240): on its row Trim the
     * peaks and on its card.
     */
    TRIMMED(MarkIds.TRIMMED, StringIds.TRIMMED),

    /** A field with a style of its own (KE-199, KE-209): on its Style row and on its card. */
    CUSTOM_STYLE(MarkIds.PAINT, StringIds.CUSTOM_STYLE),

    /**
     * A field whose tap captures the screen, after the rider said no to it (KE-216): on its On tap
     * row and on its card, until they allow it. It is filled in the warning colour.
     */
    NEEDS_OK(MarkIds.WARNING, StringIds.TAP_NEEDS_OK),
    ;

    /**
     * The tag [at] the title or the second line, after the last of its [lines], when the line, the
     * gap and the tag fit in [room]; else under every line.
     */
    fun beside(ctx: BuildCtx, lines: List<String>, at: TagAt, room: Double): Tag {
        val style = if (at == TagAt.TITLE) TextStyle.TITLE else TextStyle.SUB
        val text = ctx.t[word]
        val line = lines.lastOrNull()?.let { ctx.measure.width(it, style) } ?: 0.0
        val tag = Tag.width(ctx.measure.width(text, Tag.STYLE))
        val fits = line + Tag.GAP + tag <= room
        return Tag(mark, text, if (fits) at else TagAt.BELOW, warns = this == NEEDS_OK)
    }

    /** The tag under every line of a card, in the [own] colour of its field if that has one. */
    fun below(ctx: BuildCtx, own: ColourId? = null): Tag =
        Tag(mark, ctx.t[word], TagAt.BELOW, own?.ref(), warns = this == NEEDS_OK)

    /** [text] as a screen reader says it: with the tag's word after it. */
    fun spoken(ctx: BuildCtx, text: String): String = ctx.texts.joinComma(text, ctx.t[word])

    companion object {
        /**
         * The tags on the card of a field that shows [values] and has a style of its [own] or not,
         * in their order. [tap]: the field's On tap.
         */
        fun ofField(
            ctx: BuildCtx,
            values: List<FieldConfig>,
            own: Boolean,
            tap: TapId = TapIds.NONE,
        ): List<FieldTag> {
            val all = values.flatMap { listOfNotNull(it.main, it.second) }
            return ofValues(ctx, all) + listOfNotNull(
                TRIMMED.takeIf { values.any { it.trims } },
                CUSTOM_STYLE.takeIf { own },
                of(ctx, tap),
            )
        }

        /** The tags of a pair of values, each once, in their order. */
        fun ofPair(ctx: BuildCtx, main: ValueId, second: ValueId): List<FieldTag> =
            ofValues(ctx, listOf(main, second))

        private fun ofValues(ctx: BuildCtx, values: List<ValueId>): List<FieldTag> =
            values.mapNotNull { of(ctx.catalogue.byId(it)) }.distinct().sorted()

        /** The tag of a field's [tap]: [NEEDS_OK] while the capture it asks for is not allowed. */
        fun of(ctx: BuildCtx, tap: TapId): FieldTag? =
            NEEDS_OK.takeIf { ctx.env.captureDeclined && tap in TapIds.CAPTURES }

        /**
         * The tag of [value]: [AUTO_SWITCH] for one that switches by itself, [UNTESTED] for one
         * nobody could try, else none.
         */
        fun of(value: ValueDef?): FieldTag? = when {
            value == null -> null
            value.auto -> AUTO_SWITCH
            value.untested -> UNTESTED
            else -> null
        }

        /** [name], the name of [value], as a screen reader says it. */
        fun spoken(ctx: BuildCtx, value: ValueDef, name: String): String =
            of(value)?.spoken(ctx, name) ?: name
    }
}
