package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.Mismatch
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.kit.Column
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Doppio's blocks against the fixture: each block, built inside the context of a line, gives the
 * same elements and stops as that part of the line, on every screen and state that uses it, in the
 * five languages. Through them the kit's blocks they lay out with are proven on the fixtures too.
 */
class DoppioBlocksTest {
    @Test
    fun firstRunPageGivesTheScaffoldOfTheTwelveFirstRunPages() {
        compareAll("firstRunPage", linesOf(*FIRST_RUN.toTypedArray())) { line ->
            val ctx = line.ctx()
            val screen = line.screen
            val next = line.stop("next")
            val frame = firstRunPage(
                ctx,
                skip = when (screen) {
                    in INTRO -> SkipKind.INTRO
                    ScreenId.WELCOME, ScreenId.DONE -> null
                    else -> SkipKind.SETUP
                },
                next = NextPill(next.spoken.label, MarkIds.NEXT) { null },
                start = line.start,
                back = when (screen) {
                    ScreenId.WELCOME -> !ctx.root
                    ScreenId.LANG -> false
                    else -> true
                },
            ) {}
            val nextStop = frame.stops.last()
            val nextIsLast = nextStop.id.id == "next" && nextStop.isNext && nextStop.pill == null
            line.compareParts(SCAFFOLD, frame.elements, frame.stops, stopIds = listOf("skip")) +
                listOfNotNull(
                differ(line, "next", "stop", "the last, static", nextStop.id.id)
                    .takeUnless { nextIsLast },
                differ(line, "next", "spoken", next.spoken, nextStop.spoken)
                    .takeUnless { next.spoken == nextStop.spoken },
            )
        }
    }

    @Test
    fun languageListGivesTheLanguagesAndTheSwitch() {
        compareAll("languageList", linesOf(ScreenId.LANG, ScreenId.LANG_SET)) { line ->
            val col = column(line, "L0")
            languageList(col, wizard = line.screen == ScreenId.LANG)
            line.compareParts(LANGUAGE, col.elements, col.stops) + line.compareTouch(col.targets)
        }
    }

    @Test
    fun swatchGridGivesThePreviewAndTheColours() {
        compareAll("swatchGrid", linesOf(ScreenId.TINT, ScreenId.COLOUR)) { line ->
            val col = column(line, "pv")
            swatchGrid(col, wizard = line.screen == ScreenId.TINT)
            line.compareParts(listOf("pv") + (0..11).map { "c$it" }, col.elements, col.stops)
        }
    }

    /** A reserved colour is stored as it is; no list names it, so the example speaks its id. */
    @Test
    fun aReservedColourDoesNotBreakTheColourPage() {
        val line = ScreenFixtures.line(Lang("en"), "colour__fresh")
        val reserved = ColourTableGen.rows.first { !it.offered }.id
        val editor = FakeEditor(line.ui.copy(style = line.ui.style.copy(colour = reserved)))
        val col = Column<BuildCtx>(line.ctx(editor), line.element("pv").rect.y.toInt())
        swatchGrid(col, wizard = false)
        val label = col.elements.first { it.id.id == "pv" }.spoken?.label.orEmpty()
        assertTrue(label, reserved.value in label)
        assertTrue(col.stops.none { it.pill == null })
    }

    @Test
    fun presetGridGivesTheSixCardsAndStartsOnTheMatch() {
        compareAll("presetGrid", linesOf(ScreenId.SETUP1, ScreenId.PRESETS)) { line ->
            val col = column(line, "p0")
            presetGrid(col, wizard = line.screen == ScreenId.SETUP1)
            line.compareParts((0..5).map { "p$it" }, col.elements, col.stops) +
                listOfNotNull(
                    differ(line, "frame", "start", line.start?.id, col.start?.id)
                        .takeUnless { line.start == col.start },
                )
        }
    }

    @Test
    fun howToStepsGivesTheThreeSteps() {
        compareAll("howToSteps", linesOf(ScreenId.DONE, ScreenId.HOWTO)) { line ->
            val col = column(line, "s1")
            howToSteps(col)
            line.compareParts(listOf("s1", "s2", "s3"), col.elements, col.stops)
        }
    }

    /** The whole page: the picker is all of `blends` and `pickValue`. Items come from the line. */
    @Test
    fun categoryPickerGivesThePickerPages() {
        compareAll("categoryPicker", linesOf(ScreenId.BLENDS, ScreenId.PICK_VALUE)) { line ->
            ScreenParity.compare(line, Screen { pickerOf(line, it) })
        }
    }

    @Test
    fun settingBlockGivesEverySettingOfStyle() {
        compareAll("settingBlock", linesOf(ScreenId.STYLE)) { line ->
            val ctx = line.ctx()
            val replayed = Replayed(line, ctx)
            line.elements.filter { it.id.id.startsWith("l-") }.flatMap { label ->
                val key = label.id.id.removePrefix("l-")
                val cards = line.elements
                    .filter { it.id.id.startsWith("$key-") && it.type.startsWith("preset") }
                val col = Column<BuildCtx>(ctx, label.rect.y.toInt())
                settingBlock(
                    col,
                    key,
                    name = idOf(ctx, label.text.joinToString(" ")),
                    help = line.elements.firstOrNull { it.id.id == "d-$key" }
                        ?.let { idOf(ctx, joined(it.text)) },
                    options = cards.map { card ->
                        val stop = line.stop(card.id.id)
                        SettingOption(
                            id = StopId(card.id.id),
                            fields =
                                (replayed.elements.getValue(card.id.id) as FieldOptionCard).fields,
                            caption = joined(card.text),
                            selected = card.selected == true,
                            pick = { editor ->
                                stop.outcome.ui?.let { StateJson.replay(editor, line.ui, it) }
                            },
                        )
                    },
                    columns = cards.count { it.rect.y == cards.first().rect.y },
                )
                val ids = listOf("l-$key", "d-$key") + cards.map { it.id.id }
                val bottom = cards.maxOf { it.rect.y + it.rect.h }
                val after = line.elements.filter { !it.fixed && it.rect.y > bottom }
                    .minOfOrNull { it.rect.y }
                line.compareParts(ids, col.elements, col.stops) + listOfNotNull(
                    after?.takeUnless { it == col.y }
                        ?.let { differ(line, "d-$key", "the column's y after", it, col.y) },
                )
            }
        }
    }

    private fun differ(line: ScreenLine, id: String, field: String, expected: Any?, got: Any?) =
        Mismatch(line.where, id, field, "$expected", "$got")

    /** A column at the y of the line's element [first], as the screen leaves it for the block. */
    private fun column(line: ScreenLine, first: String) =
        Column<BuildCtx>(line.ctx(), line.element(first).rect.y.toInt())

    /** The picker page of a line: the items are the line's, else stand-ins never laid out. */
    private fun pickerOf(line: ScreenLine, ctx: BuildCtx) = run {
        val replayed = Replayed(line, ctx)
        fun item(id: String) = PickerItem(
            replayed.elements[id] ?: Text(
                ElementId(id), RectPx(0.0, 0.0, 0.0, 1.0), style = TextStyle.BODY,
                lines = emptyList(),
            ),
            replayed.stops[id] ?: Stop(
                StopId(id), ElementId(id), pill = null,
                spoken = Spoken(id, null, SpokenRole.TEXT),
            ) { null },
        )
        val lead = listOf("intro", "none").firstNotNullOfOrNull { id ->
            replayed.elements[id]?.let { PickerItem(it, replayed.stops[id]) }
        }
        if (line.screen == ScreenId.BLENDS) {
            categoryPicker(
                ctx, StringIds.BAR_HOUSE_BLENDS, ctx.catalogue.blendCategories, PluralIds.N_BLENDS,
                lead, leadGap = 14,
                items = { g ->
                    ctx.catalogue.blends.withIndex()
                        .filter { it.value.category == g.id }
                        .map { item("b${it.index}") }
                },
                itemGap = 12, closing = null, start = listOf(line.start),
            )
        } else {
            val role = line.route.role ?: PickRole.MAIN
            val groups = ctx.catalogue.groups
            fun k(g: GroupDef) = groups.indexOf(g)
            categoryPicker(
                ctx,
                if (role == PickRole.MAIN) StringIds.BAR_MAIN_VALUE else StringIds.BAR_SECOND_VALUE,
                groups, PluralIds.N_VALUES, lead, leadGap = 16,
                items = { g ->
                    ctx.catalogue.inGroup(g.id, role).indices.map { item("v-${k(g)}-$it") }
                },
                itemGap = 8,
                tagged = { filter, other ->
                    ctx.catalogue.tagged(filter.id, role).filter { it.group == other.id }.indices
                        .map { item("v-${k(other)}-$it") }
                },
                closing = replayed.elements["note"],
                start = listOf(line.start),
            )
        }
    }

    /** The string id whose text in the app language is [text]. */
    private fun idOf(ctx: BuildCtx, text: String): StringId =
        StringIds.SHIPS.firstOrNull { ctx.t[it] == text } ?: error("no string id for \"$text\"")

    /** A text split by the line breaker, joined again: CJK lines join without a space. */
    private fun joined(lines: List<String>): String =
        lines.joinToString(if (lines.any { CJK.containsMatchIn(it) }) "" else " ")

    private companion object {
        val CJK = Regex("[぀-ヿ㐀-鿿]")
        val INTRO = setOf(ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4)
        val FIRST_RUN = listOf(
            ScreenId.WELCOME, ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4,
            ScreenId.LANG, ScreenId.TINT, ScreenId.SETUP2, ScreenId.SETUP1, ScreenId.SETUP_ZONES,
            ScreenId.SETUP_ICONS, ScreenId.DONE,
        )
        val SCAFFOLD = listOf("dots", "skip", "appver", "back", "next")
        val LANGUAGE = (0..4).map { "L$it" } + listOf("sEn", "sEnH")
    }
}
