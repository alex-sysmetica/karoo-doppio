package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Who rides on Home (KE-204): the page against every fixture line of it, what each card shows and
 * stores, and the row of Settings that opens it.
 */
class HomeRiderScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.HOME_RIDER)
        println("homeRider: $lines fixture lines equal")
    }

    /** A row for each rider, the road bike on the left and the gravel bike on the right. */
    @Test
    fun theFourCardsStandTwoByTwo() {
        val frame = HomeRiderScreen.build(ctx())
        assertEquals("WHO RIDES ON HOME", frame.elements.filterIsInstance<TitleBar>().single().text)
        val cards = HomeRider.entries.map { frame.element(it.id) as PictureCard }
        assertEquals(listOf(12.0, 244.0, 12.0, 244.0), cards.map { it.rect.x })
        assertEquals(cards[0].rect.y, cards[1].rect.y, 0.0)
        assertEquals(cards[2].rect.y, cards[3].rect.y, 0.0)
        assertEquals(cards[0].rect.y + cards[0].rect.h + 8, cards[2].rect.y, 0.0)
        assertEquals(1, cards.map { it.rect.w to it.rect.h }.distinct().size)
        assertEquals(listOf("Road", "Gravel", "Road", "Gravel"), cards.map { it.name.single() })
    }

    /** Each card's picture is the rider it stands for, in the jersey of the colour in use. */
    @Test
    fun theCardsShowTheirRidersInTheColourInUse() {
        val ctx = ctx { it.copy(style = it.style.copy(colour = ColourId("cobalt"))) }
        val frame = HomeRiderScreen.build(ctx)
        for (rider in HomeRider.entries) {
            val picture = (frame.element(rider.id) as PictureCard).picture
            assertEquals(PictureRef("home_card", ColourRef("cobalt"), rider.id), picture)
        }
    }

    /** One card is ticked, the focus starts on it, and it has no Select: it is picked already. */
    @Test
    fun theRiderInUseIsTickedAndTheFocusStartsOnIt() {
        for (rider in HomeRider.entries) {
            val frame = HomeRiderScreen.build(ctx(rider))
            assertEquals(StopId(rider.id), frame.start)
            for (other in HomeRider.entries) {
                val on = other == rider
                assertEquals(on, (frame.element(other.id) as PictureCard).selected)
                assertEquals(PillWord.SELECT.takeUnless { on }, frame.stop(other.id).pill)
            }
        }
    }

    @Test
    fun aPickIsStoredAtOnceAndThePageStays() {
        for (rider in HomeRider.entries) {
            val ctx = ctx(HomeRider.entries.first { it != rider })
            val before = ctx.stored
            assertNull(HomeRiderScreen.build(ctx).stop(rider.id).press(ctx))
            assertEquals(before.copy(app = before.app.copy(homeRider = rider)), ctx.stored)
        }
    }

    /** No two cards sound alike: who rides, which only the picture shows, is read out loud. */
    @Test
    fun noTwoCardsReadOutLoudSoundAlike() {
        val frame = HomeRiderScreen.build(ctx())
        assertEquals(
            listOf("Him, road bike", "Him, gravel bike", "Her, road bike", "Her, gravel bike"),
            HomeRider.entries.map { frame.stop(it.id).spoken?.label },
        )
    }

    /** With each language's own texts and their recorded widths, in either voice. */
    @Test
    fun thePageFitsTheScreenInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            for (state in listOf("fresh", "mechanic")) {
                val line = ScreenFixtures.line(lang, "homeRider__$state")
                val frame = HomeRiderScreen.build(line.ctx())
                val cards = frame.elements.filterIsInstance<PictureCard>()
                assertEquals(line.where, List(4) { 1 }, cards.map { it.name.size })
                assertEquals(line.where, 1, (frame.element("desc") as Text).lines.size)
                assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
            }
        }
    }

    /** The row on Settings names the rider in use on one line and opens the page. */
    @Test
    fun theRowOnSettingsNamesTheRiderInUse() {
        for (lang in ScreenFixtures.langs) {
            for (rider in HomeRider.entries) {
                val ctx = ScreenFixtures.line(lang, "settings__fresh").let { line ->
                    line.ctx(FakeEditor(line.ui.copy(app = line.ui.app.copy(homeRider = rider))))
                }
                val frame = SettingsScreen.build(ctx)
                val row = frame.element("rRider") as Row
                val where = "${lang.value} ${rider.id}"
                assertEquals(where, listOf(ctx.t[StringIds.HOME_RIDER]), row.title)
                assertEquals(where, listOf(ctx.t[HomeRiderScreen.nameOf(rider)]), row.sub)
                val opened = frame.stop("rRider").press(ctx)
                assertEquals(where, Outcome(go = Route(ScreenId.HOME_RIDER)), opened)
            }
        }
    }

    private fun ctx(rider: HomeRider): BuildCtx =
        ctx { it.copy(app = it.app.copy(homeRider = rider)) }

    /** A fresh install's page in English, its records changed by [change]. */
    private fun ctx(change: (UiState) -> UiState = { it }): BuildCtx {
        val line = ScreenFixtures.line(Lang("en"), "homeRider__fresh")
        return line.ctx(FakeEditor(change(line.ui)))
    }

    /** The records as the presses left them. */
    private val BuildCtx.stored get() = (editor as FakeEditor).ui

    private fun ScreenFrame<BuildCtx>.stop(id: String) = stops.single { it.id == StopId(id) }
}
