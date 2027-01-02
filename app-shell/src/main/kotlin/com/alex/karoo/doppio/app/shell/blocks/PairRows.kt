package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.canTrim
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.tapOf
import com.alex.karoo.doppio.app.core.model.trims
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.app.shell.screens.OnTapScreen
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.kit.Column

/** The two values of a [Cup]; both `null` where it holds one this build does not know. */
internal class PairShown(ctx: BuildCtx, val cup: Cup) {
    private val config = cup.of(ctx.ui)
    private val known = config.known(ctx.catalogue)
    val main: ValueDef? = config.main?.takeIf { known }?.let(ctx.catalogue::byId)
    val second: ValueDef? = config.second?.takeIf { known }?.let(ctx.catalogue::byId)
}

/**
 * The rows that fill a pair: House blend, Main value and Second value, each opening its picker for
 * [pair]'s cup. The page of a Blend and the page of a card of a specialty field have them. First
 * comes Trim the peaks while the pair has one of the temperatures it is about (KE-240).
 */
internal fun pairRows(ctx: BuildCtx, pair: PairShown): List<PickerItem<BuildCtx>> = listOfNotNull(
    trimRow(ctx, pair.cup).takeIf { pair.main != null && pair.cup.of(ctx.ui).canTrim },
    blendRow(ctx, pair),
    mainRow(ctx, pair),
    secondRow(ctx, pair),
)

/** Trim the peaks: Off, or On with its tag. It opens the page that says what it does. */
private fun trimRow(ctx: BuildCtx, cup: Cup): PickerItem<BuildCtx> {
    val tag = FieldTag.TRIMMED.takeIf { cup.of(ctx.ui).trims }
    val sub = ctx.t[if (tag == null) StringIds.OFF else StringIds.ON]
    val title = ctx.t[StringIds.TRIM_PEAKS]
    return openRow(
        ctx, "rTrim", RowSlots.TRIM, StringIds.TRIM_PEAKS, sub,
        ctx.texts.joinPeriod(tag?.spoken(ctx, title) ?: title, sub),
        cup.route(ScreenId.TRIM), tag = tag,
    )
}

/** House blend: the pair's category and line when it is one, else Pour a ready pair. */
private fun blendRow(ctx: BuildCtx, pair: PairShown): PickerItem<BuildCtx> {
    val blend = pair.main?.let { ctx.catalogue.blendOf(it.id, pair.second?.id) }
    val sub: String
    val spoken: String
    if (blend == null) {
        sub = ctx.t[StringIds.FIELD_HOUSE_BLEND_SUB]
        spoken = ctx.t[StringIds.FIELD_HOUSE_BLEND_LABEL_EMPTY]
    } else {
        val category = ctx.t[ctx.catalogue.blendCategories.first { it.id == blend.category }.name]
        val line = ctx.t[blend.line]
        sub = ctx.t.format(StringIds.JOIN_DOT, category, line)
        spoken = ctx.t.format(StringIds.FIELD_HOUSE_BLEND_LABEL, category, line)
    }
    return openRow(
        ctx, "rBlend", RowSlots.HOUSE_BLEND, StringIds.ROW_HOUSE_BLEND, sub, spoken,
        pair.cup.route(ScreenId.BLENDS),
    )
}

/** Main value: the value's name, else Empty. An auto-switch value has its tag. */
private fun mainRow(ctx: BuildCtx, pair: PairShown): PickerItem<BuildCtx> {
    val main = pair.main
    val sub = main?.let { ctx.valueNames[it.name] } ?: ctx.t[StringIds.EMPTY]
    val said = main?.let { FieldTag.spoken(ctx, it, sub) } ?: sub
    return openRow(
        ctx, "rMain", RowSlots.MAIN_VALUE, StringIds.MAIN_VALUE, sub,
        ctx.t.format(StringIds.FIELD_MAIN_LABEL, said),
        pair.cup.route(ScreenId.PICK_VALUE, PickRole.MAIN),
        tag = FieldTag.of(main),
    )
}

/**
 * Second value: the value's name, else Single shot after a main value, else Empty. An auto-switch
 * value has its tag.
 */
private fun secondRow(ctx: BuildCtx, pair: PairShown): PickerItem<BuildCtx> {
    val second = pair.second
    val (sub, said) = when {
        second != null -> ctx.valueNames[second.name].let { it to FieldTag.spoken(ctx, second, it) }
        pair.main != null ->
            ctx.t[StringIds.SINGLE_SHOT] to ctx.t[StringIds.FIELD_SECOND_SINGLE_LABEL]
        else -> ctx.t[StringIds.EMPTY].let { it to it }
    }
    return openRow(
        ctx, "rSec", RowSlots.SECOND_VALUE, StringIds.SECOND_VALUE, sub,
        ctx.t.format(StringIds.FIELD_SECOND_LABEL, said),
        pair.cup.route(ScreenId.PICK_VALUE, PickRole.SECOND),
        tag = FieldTag.of(second),
    )
}

/**
 * Style (KE-199): Default style, or for a field with a style of its [own] that style [short],
 * with the tag. It opens the field's own Style page, [to].
 */
internal fun styleRow(
    ctx: BuildCtx,
    own: Boolean,
    short: String,
    to: Route,
): PickerItem<BuildCtx> {
    val tag = FieldTag.CUSTOM_STYLE.takeIf { own }
    val sub = if (own) short else ctx.t[StringIds.STYLE_SAME]
    val title = ctx.t[StringIds.STYLE]
    return openRow(
        ctx, "rStyle", RowSlots.STYLE, StringIds.STYLE, sub,
        ctx.texts.joinPeriod(tag?.spoken(ctx, title) ?: title, sub), to, tag = tag,
    )
}

/**
 * On tap: what a tap on the field of [cup] does, and that it is the default while it is Settings'
 * (KE-238). It opens the On tap picker (KE-38), with a tag while the rider has not allowed the
 * capture it asks for (KE-216).
 */
internal fun tapRow(ctx: BuildCtx, cup: Cup): PickerItem<BuildCtx> {
    val config = cup.of(ctx.ui)
    val tap = config.tapOf(ctx.ui.app)
    val name = ctx.t[OnTapScreen.nameOf(tap)]
    // None is none, whoever says so.
    val isDefault = config.tap == TapIds.DEFAULT && tap != TapIds.NONE
    val sub = if (isDefault) ctx.t.format(StringIds.TAP_DEFAULT_IS, name) else name
    val tag = FieldTag.of(ctx, tap)
    val title = ctx.t[StringIds.ON_TAP]
    return openRow(
        ctx, "rTap", RowSlots.ON_TAP, StringIds.ON_TAP, sub,
        ctx.texts.joinPeriod(tag?.spoken(ctx, title) ?: title, sub),
        cup.route(ScreenId.ON_TAP), tag = tag,
    )
}

/** A row that opens [to]. */
internal fun openRow(
    ctx: BuildCtx,
    id: String,
    icon: IconSlot,
    title: StringId,
    sub: String,
    spoken: String,
    to: Route,
    tag: FieldTag? = null,
): PickerItem<BuildCtx> =
    navItem(ctx, id, ctx.t[title], sub.ifEmpty { null }, spoken, icon.ref(), tag = tag) {
        Outcome(go = to)
    }

/**
 * Clear: [empty] empties the field, the page stays and says so, [next] being where. Gone after it,
 * so the focus falls back. A pill with its mark and its words ([buttonLink]), a look chosen on the
 * Karoo itself.
 */
internal fun clearPill(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    next: Outcome,
    empty: (BuildCtx) -> Unit,
) = buttonLinks(
    col, listOf(clearButton(ctx, ctx.t[StringIds.CLEAR_THIS_FIELD], next, empty)),
)

/** The pill Clear with [text] on it, or Clear alone where that has no room: [empty], then [next]. */
internal fun clearButton(
    ctx: BuildCtx,
    text: String,
    next: Outcome,
    empty: (BuildCtx) -> Unit,
) = PageButton("clear", text, PillWord.CLEAR, MarkIds.CLEAR, ctx.t[StringIds.CLEAR]) { c ->
    empty(c)
    next.copy(say = Said(StringIds.SAID_CLEARED))
}

/**
 * The pill Delete (KE-221): [free] frees the field's place, then [next], which leaves the page. It
 * says Delete this field where it stands [alone], as Clear does on a Blend's page, and Delete field
 * beside Clear, or Delete where that has no room.
 */
internal fun deleteButton(
    ctx: BuildCtx,
    alone: Boolean,
    next: Outcome,
    free: (BuildCtx) -> Unit,
): PageButton {
    val text = ctx.t[if (alone) StringIds.DELETE_THIS_FIELD else StringIds.DELETE_FIELD]
    return PageButton("delete", text, PillWord.DELETE, MarkIds.BIN, ctx.t[StringIds.DELETE]) { c ->
        free(c)
        next.copy(say = Said(StringIds.SAID_DELETED))
    }
}
