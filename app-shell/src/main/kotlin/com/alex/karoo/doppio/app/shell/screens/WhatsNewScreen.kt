package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Release
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.ref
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
 * The screen `whatsnew`: the release notes, newest first. Each release is a block: its version,
 * its tagline, its picture and its bullets. A page of text without stops; it writes nothing, as
 * the press that opens it clears the badge.
 */
object WhatsNewScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = page(ctx, ReleasesGen.all)

    /** The page for [releases], newest first: one block per release, in the list's order. */
    internal fun page(ctx: BuildCtx, releases: List<Release>): ScreenFrame<BuildCtx> =
        textPage(ctx, ctx.t[StringIds.BAR_WHATS_NEW]) {
            releases.forEachIndexed { i, release -> block(ctx, release, i + 1) }
        }

    /**
     * Block [n] of [release]. Block 1 keeps the design's ids `h-v1`, `d1`, `ill` and `b1`; block
     * `n` takes `h-v<n>`, `d<n>`, `ill<n>` and `b<n>`, with the gaps of block 1.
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
                rect = Column.rect(PICTURE_H),
                // Untinted, as the design draws it: whether it takes the page's colour is
                // decided with the picture, and the lookup serves either.
                picture = release.picture.ref(),
                radius = PICTURE_RADIUS,
                animated = false,
            ),
            PICTURE_GAP,
        )
        // Each bullet key holds several lines: `Lines` breaks at its line breaks first.
        add(
            Text(
                id = ElementId("b$n"),
                rect = Column.rect(BULLETS_H),
                style = TextStyle.BODY,
                lines = release.bullets.flatMap {
                    Lines.split(ctx.t[it], TextStyle.BODY, WIDTH, ctx.measure)
                },
            ),
            BLOCK_GAP,
        )
    }

    /** The column's width: every text of a block wraps at it. */
    private val WIDTH = Dims.COL_W.toDouble()

    /**
     * A block from the top: the version, the tagline, the picture and the bullets, each with its
     * box and the gap under it.
     */
    private const val HEADING_H = 40.0
    private const val HEADING_GAP = 4
    private const val TAGLINE_H = 30.0
    private const val TAGLINE_GAP = 12
    private const val PICTURE_H = 180.0
    private const val PICTURE_RADIUS = 16
    private const val PICTURE_GAP = 14
    private const val BULLETS_H = 130.0
    private const val BLOCK_GAP = 16
}
