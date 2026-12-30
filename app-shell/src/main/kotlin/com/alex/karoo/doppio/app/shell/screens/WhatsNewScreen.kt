package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Release
import com.alex.karoo.doppio.app.shell.blocks.tickList
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Divider
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.textPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `whatsnew`: the release notes, newest first, with a line between two of them. Each
 * release is a block: its version, its tagline, its picture and what it brought. A page of text
 * without stops; it writes nothing, as the press that opens it clears the badge.
 */
object WhatsNewScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = page(ctx, ReleasesGen.all)

    /** The page for [releases], newest first: one block per release, in the list's order. */
    internal fun page(ctx: BuildCtx, releases: List<Release>): ScreenFrame<BuildCtx> =
        textPage(ctx, ctx.t[StringIds.BAR_WHATS_NEW]) {
            releases.forEachIndexed { i, release ->
                if (i > 0) add(Divider(ElementId("line${i + 1}"), Column.rect(LINE_H)), UNDER_LINE)
                block(ctx, release, i + 1)
            }
        }

    /**
     * Block [n] of [release]. Block 1 keeps the design's ids `h-v1`, `d1` and `ill`; block `n`
     * takes `h-v<n>`, `d<n>` and `ill<n>`, with the gaps of block 1. The lines of its list are
     * `b<n>-0` and so on.
     */
    private fun Column<BuildCtx>.block(ctx: BuildCtx, release: Release, n: Int) {
        val version = release.version
        add(
            Text(
                id = ElementId("h-v$n"),
                rect = Column.rect(HEADING_H),
                style = TextStyle.H2,
                lines = Lines.split(version, TextStyle.H2, WIDTH, ctx.measure),
                spoken = Speak.heading(version),
            ),
            HEADING_GAP,
        )
        val tagline = ctx.t[release.tagline]
        add(
            Text(
                id = ElementId("d$n"),
                rect = Column.rect(TAGLINE_H),
                style = TextStyle.SMALL,
                lines = Lines.split(tagline, TextStyle.SMALL, WIDTH, ctx.measure),
            ),
            TAGLINE_GAP,
        )
        add(
            Picture(
                id = ElementId(if (n == 1) "ill" else "ill$n"),
                rect = Column.rect(release.pictureH.toDouble()),
                picture = release.picture.ref(ctx.ui.style.colour),
                radius = Dims.PICTURE_RADIUS,
                animated = false,
            ),
            PICTURE_GAP,
        )
        val items = release.bullets.flatMap { ctx.t[it].split('\n') }
        tickList(ctx, "b$n-", items.map { it.removePrefix(BULLET) }, after = BLOCK_GAP)
    }

    /** The column's width: every text of a block wraps at it. */
    private val WIDTH = Dims.COL_W.toDouble()

    /**
     * A block from the top: the version, the tagline, the picture and the list, each with its box
     * and the gap under it.
     */
    private const val HEADING_H = 40.0
    private const val HEADING_GAP = 4
    private const val TAGLINE_H = 30.0
    private const val TAGLINE_GAP = 12
    private const val PICTURE_GAP = 14
    private const val BLOCK_GAP = 24

    /** The line over every release but the newest, and the gap under it. */
    private const val LINE_H = 2.0
    private const val UNDER_LINE = 20

    /** What a line of [Release.bullets] can begin with: the list has its ticks in its place. */
    private const val BULLET = "• "
}
