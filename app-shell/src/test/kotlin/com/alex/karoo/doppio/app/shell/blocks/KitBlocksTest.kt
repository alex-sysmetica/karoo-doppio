package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ElementLine
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.blocks.textPage
import com.alex.karoo.doppio.ui.kit.Column
import org.junit.Test

/**
 * The kit's blocks that Doppio's screens call directly, against the fixture, built inside the
 * context of a line. The screen's own parts come from the line; the block adds what it owns.
 */
class KitBlocksTest {
    /** The title bar, the back pill and the page: the line's other parts stand in for the body. */
    @Test
    fun menuPageGivesTheTitleBarPages() {
        val screens = arrayOf(
            ScreenId.FIELDS, ScreenId.FIELD, ScreenId.STYLE, ScreenId.SETTINGS, ScreenId.LANG_SET,
            ScreenId.COLOUR, ScreenId.PRESETS,
        )
        compareAll("menuPage", linesOf(*screens)) { line ->
            ScreenParity.compare(
                line,
                Screen { ctx ->
                    menuPage(ctx, line.element("bar").text.single(), top = 0) { body(line, ctx) }
                },
            )
        }
    }

    @Test
    fun textPageGivesTheTextPages() {
        val lines = linesOf(ScreenId.WHATS_NEW, ScreenId.CONTRIB, ScreenId.LICENCES)
        compareAll("textPage", lines) { line ->
            ScreenParity.compare(
                line,
                Screen { ctx ->
                    textPage(ctx, line.element("bar").text.single()) { body(line, ctx) }
                },
            )
        }
    }

    /**
     * Each run of rows one under the other, from the line: a switch row without its word and its
     * stop without its pill, so the block must give both. The app's switches have no On / Off
     * word: the block gives the empty one.
     */
    @Test
    fun rowListGivesTheRowsOfHomeFieldSettingsDeveloperAndStyle() {
        val screens = arrayOf(
            ScreenId.HOME, ScreenId.FIELD, ScreenId.SETTINGS, ScreenId.DEVELOPER, ScreenId.STYLE,
        )
        compareAll("rowList", linesOf(*screens)) { line ->
            val ctx = line.ctx()
            val replayed = Replayed(line, ctx)
            runsOfRows(line).flatMap { run ->
                val col = Column<BuildCtx>(ctx, run.first().rect.y.toInt())
                rowList(
                    col,
                    run.map { e ->
                        val row = replayed.elements.getValue(e.id.id) as Row
                        val switch = row.kind == RowKind.SWITCH
                        PickerItem(
                            if (switch) row.copy(toggleWord = null) else row,
                            replayed.stops[e.id.id]
                                ?.let { if (switch) it.copy(pill = null) else it },
                        )
                    },
                    gap = 0,
                    toggleWords = false,
                )
                line.compareParts(run.map { it.id.id }, col.elements, col.stops)
            }
        }
    }

    /** The line's elements but the bar and the back pill, where they are; its stops, targets. */
    private fun Column<BuildCtx>.body(line: ScreenLine, ctx: BuildCtx) {
        val replayed = Replayed(line, ctx)
        line.elements.filter { it.type != "segopt" && it.id.id !in CHROME }
            .forEach { put(replayed.elements.getValue(it.id.id)) }
        line.stops.forEach { stop(replayed.stops.getValue(it.id.id)) }
        replayed.touch.forEach(::touch)
        start = line.start
    }

    /** The rows of a line in runs: each row starts where the one above it ends. */
    private fun runsOfRows(line: ScreenLine) = line.elements
        .filter {
            it.type == "row" || it.type == "switch.srow" || (it.type == "sect" && it.open == null)
        }
        .sortedBy { it.rect.y }
        .fold(mutableListOf<MutableList<ElementLine>>()) { runs, e ->
            val last = runs.lastOrNull()?.last()
            if (last != null && last.rect.y + last.rect.h == e.rect.y) {
                runs.last() += e
            } else {
                runs += mutableListOf(e)
            }
            runs
        }

    private companion object {
        val CHROME = setOf("bar", "back")
    }
}
