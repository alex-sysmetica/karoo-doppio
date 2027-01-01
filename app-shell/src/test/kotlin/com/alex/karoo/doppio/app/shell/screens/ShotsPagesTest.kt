package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.PhoneAsks
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneState
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.QrCode
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `shots`, `shot`, `shotDelete` and `phone` (KE-238): the captures, one of them, and their code. */
class ShotsPagesTest {
    private val line = ScreenFixtures.line(Lang("en"), "field-1__fresh")
    private val at = LocalDateTime.of(2026, 12, 31, 14, 5)
    private val shots = listOf(
        CaptureItem("v7", video = true, at = at, seconds = 15),
        CaptureItem("s12", video = false, at = at.minusMinutes(1)),
        CaptureItem("s3", video = false, at = at.minusDays(1)),
    )

    private fun ctx(
        route: Route,
        asks: PhoneAsks? = null,
        view: ViewState = ViewState(),
        env: (Env) -> Env,
    ): BuildCtx {
        val plain = line.ctx(FakeEditor(line.ui), route = route, view = view)
        return HomeFieldChecks.measuredByLength(plain, PX, env(plain.env), phoneAsks = asks)
    }

    private fun shotsPage(items: List<CaptureItem>, picked: Set<String>? = null) =
        page(Route(ScreenId.SHOTS), items, ViewState(picked = picked))

    /** The page of one of [items]: the one that [link] names, or the one in [view]. */
    private fun shotPage(items: List<CaptureItem>, link: String, view: ViewState = ViewState()) =
        page(Route(ScreenId.SHOT, link = link), items, view)

    private fun page(route: Route, items: List<CaptureItem>, view: ViewState = ViewState()) =
        ctx(route, view = view) { it.copy(captures = items) }
            .let { it to Screens.screen(route).build(it) }

    private fun phonePage(phone: PhoneState, link: String? = null) =
        PhoneScreen.build(ctx(Route(ScreenId.PHONE, link = link)) { it.copy(phone = phone) })

    private fun codeOf(phone: PhoneState, link: String? = null): Qr =
        phonePage(phone, link).elements.filterIsInstance<Qr>().single()

    @Test
    fun thePagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(
            ScreenId.SHOTS,
            ScreenId.SHOT,
            ScreenId.SHOT_DELETE,
            ScreenId.PHONE,
        )
        println("shots, shot, shotDelete, phone: $lines lines equal")
    }

    @Test
    fun theRowIsFirstAndTheCardsAreTwoInARowBelowIt() {
        val (_, frame) = shotsPage(shots)
        val row = frame.elements.filterIsInstance<Row>().single()
        val cards = frame.elements.filterIsInstance<CaptureCard>()
        assertEquals(listOf("v7", "s12", "s3"), cards.map { it.capture })
        assertEquals("a card is one stop", listOf("rQr", "v7", "s12", "s3"), frame.ids())
        assertTrue(cards.all { it.rect.y >= row.rect.y + row.rect.h })
        assertEquals(cards[0].rect.y, cards[1].rect.y, 0.0)
        assertTrue(cards[2].rect.y >= cards[0].rect.y + cards[0].rect.h)
        val gap = Dims.LIST_GAP.toDouble()
        assertEquals(gap, cards[0].rect.x, 0.0)
        assertEquals(Dims.SCREEN_W - gap, cards[1].rect.x + cards[1].rect.w, 0.0)
        assertEquals(listOf("0:15", null, null), cards.map { it.length })
    }

    @Test
    fun theRowOpensTheCodeOfAllAndACardItsOwnPage() {
        val (ctx, frame) = shotsPage(shots)
        val routes = frame.stops.map { it.press(ctx)?.go as Route }
        assertEquals(Route(ScreenId.PHONE, link = "shots"), routes.first())
        assertEquals(List(3) { ScreenId.SHOT }, routes.drop(1).map { it.screen })
        assertEquals(listOf("shots/v7", "shots/s12", "shots/s3"), routes.drop(1).map { it.link })
    }

    /** A held card begins it; nothing on the page moves while cards are marked. */
    @Test
    fun aFingerHeldOnACardBeginsToMarkSeveral() {
        val (ctx, frame) = shotsPage(shots)
        assertEquals(listOf("v7", "s12", "s3"), frame.holds.map { it.element.id })
        assertEquals(setOf("s12"), frame.holds[1].press(ctx)?.view?.picked)

        val (marking, marked) = shotsPage(shots, setOf("s12"))
        assertEquals(frame.elements.rects(), marked.elements.rects())
        val cards = marked.elements.filterIsInstance<CaptureCard>()
        assertEquals(listOf(false, true, false), cards.map { it.picked })
        assertEquals(listOf("rQr", "v7", "s12", "s3", "next"), marked.ids())
        fun press(id: String) = marked.stops.single { it.id.id == id }.press(marking)
        assertEquals(setOf("v7", "s12"), press("v7")?.view?.picked)
        assertEquals("it stays marking", emptySet<String>(), press("s12")?.view?.picked)
        assertEquals(setOf("v7", "s12", "s3"), press("rQr")?.view?.picked)
        assertEquals("shots/s12", (press("next")?.go as Route).link)
        assertEquals("◀ ends it", null, marked.onBack!!(marking).view!!.picked)
        assertTrue(marked.holds.isEmpty())
    }

    @Test
    fun allOfThemCanBeMarkedAndUnmarked() {
        val (ctx, frame) = shotsPage(shots, setOf("v7", "s12", "s3"))
        val all = frame.stops.first().press(ctx)?.view?.picked
        assertEquals(emptySet<String>(), all)
        assertEquals("nothing to delete", "s3", shotsPage(shots, all).second.ids().last())
        val gone = shotsPage(shots, setOf("s99")).second
        assertTrue("the marked ones were deleted", gone.holds.isNotEmpty())
    }

    @Test
    fun theOneThatIsOpenHasTheOthersAtItsSides() {
        val (ctx, frame) = shotPage(shots, "shots/s12")
        assertEquals("2 / 3", frame.elements.filterIsInstance<TitleBar>().single().text)
        val stage = frame.stage()
        assertEquals(listOf("v7", "s12", "s3"), listOf(stage.before, stage.capture, stage.after))
        assertEquals(listOf("before", "after", "share", "delete"), frame.ids())
        assertEquals("after", frame.start?.id)
        assertEquals("s3", frame.swipe?.next?.invoke(ctx)?.view?.example)
        assertEquals("v7", frame.swipe?.previous?.invoke(ctx)?.view?.example)
        assertEquals("s3", frame.stops[1].press(ctx)?.view?.example)
        assertEquals(Dims.SCREEN_H, frame.contentHeight)

        val last = shotPage(shots, "shots/s12", ViewState(example = "s3")).second
        assertEquals("s3" to null, last.stage().capture to last.stage().after)
        assertNull(last.swipe?.next)
        assertEquals("share", last.start?.id)
        assertEquals(listOf(-1), last.stage().parts)
    }

    @Test
    fun aVideoPlaysOnAPressAndStopsWithTheNext() {
        val (ctx, frame) = shotPage(shots, "shots/v7")
        assertEquals(listOf("play", "after", "share", "delete"), frame.ids())
        assertEquals("the stops are its parts", listOf(0, 1), frame.stage().parts)
        val view = frame.stops.first().press(ctx)?.view!!
        val (on, playing) = shotPage(shots, "shots/v7", view)
        assertTrue(!frame.stage().playing && playing.stage().playing)
        assertNull(playing.stops.first().press(on)?.view?.picked)
        assertNull(playing.swipe?.next?.invoke(on)?.view?.picked)
    }

    /** Delete asks first. After it the page shows the next one, or the list when none is left. */
    @Test
    fun deleteAsksFirstAndOnlyDeleteDeletes() {
        val (ctx, frame) = shotPage(shots, "shots/s12")
        val out = frame.stops.single { it.id.id == "delete" }.press(ctx)!!
        val route = out.go as Route
        assertEquals(ScreenId.SHOT_DELETE to "shots/s12", route.screen to route.link)

        val (asks, question) = ask(route, shots)
        assertEquals(Dims.SCREEN_H, question.contentHeight)
        assertEquals("s12", question.elements.filterIsInstance<CaptureCard>().single().capture)
        assertEquals(listOf("keep", "delete"), question.ids())
        assertEquals(1, question.stops[0].press(asks)?.pop)
        assertEquals(emptyList<String>(), deleted)
        val done = question.stops[1].press(asks)!!
        assertEquals(1, done.pop)
        assertEquals("its page stays", false, done.drop?.invoke(Route(ScreenId.SHOT)))
        assertEquals(listOf("s12"), deleted)
        val then = shotPage(shots.filterNot { it.id == "s12" }, "shots/s12", out.view!!).second
        assertEquals("s3", then.stage().capture)

        val (last, one) = ask(route, shots.filter { it.id == "s12" })
        assertEquals(true, one.stops[1].press(last)?.drop?.invoke(Route(ScreenId.SHOT)))
    }

    @Test
    fun severalAreDeletedAfterOneQuestion() {
        val many = List(5) { CaptureItem("s$it", video = false, at = at) }
        val route = Route(ScreenId.SHOT_DELETE, link = PhoneLinks.several(many.map { it.id }))
        val (asks, question) = ask(route, many)
        val cards = question.elements.filterIsInstance<CaptureCard>()
        assertEquals("the first three", listOf("s0", "s1", "s2"), cards.map { it.capture })
        assertTrue(cards.first().rect.x > 0 && cards.last().rect.run { x + w } < Dims.SCREEN_W)
        assertEquals(Dims.SCREEN_H, question.contentHeight)
        question.stops[1].press(asks)
        assertEquals(many.map { it.id }, deleted)
    }

    private val deleted = mutableListOf<String>()

    private fun ask(route: Route, items: List<CaptureItem>): Pair<BuildCtx, Frame> {
        val plain = ctx(route) { it.copy(captures = items) }
        val asks = HomeFieldChecks.measuredByLength(plain, PX, deleteShot = { deleted += it })
        return asks to ShotDeleteScreen.build(asks)
    }

    private fun Frame.ids() = stops.map { it.id.id }

    private fun Frame.stage() = elements.filterIsInstance<CaptureStage>().single()

    private fun List<Element>.rects() =
        filterNot { it is Pill || it is TitleBar }.map { it.id to it.rect }

    @Test
    fun withoutCapturesThereIsNothingToShare() {
        val (_, frame) = shotsPage(emptyList())
        assertTrue(frame.stops.isEmpty())
        assertTrue(frame.elements.any { it.id.id == "empty" })
    }

    @Test
    fun theCodeHoldsTheWholeLink() {
        for (join in listOf(null, WIFI)) for (link in listOf("shots", "shots/s12")) {
            val qr = codeOf(up(PhoneStep.SCAN, join), link)
            assertEquals(QrCode.of(BASE + link), qr.rows)
            assertEquals(Dims.SCREEN_W.toDouble(), 2 * qr.rect.x + qr.rect.w, 0.0)
        }
    }

    /** Two codes, each with its number, and the way from one to the other. */
    @Test
    fun theKaroosOwnWiFiHasACodeOfItsOwnFirst() {
        fun number(phone: PhoneState) =
            phonePage(phone).elements.filterIsInstance<CodeSteps>().singleOrNull()?.current
        val join = up(PhoneStep.JOIN, WIFI)
        assertEquals(QrCode.of(WIFI), codeOf(join).rows)
        assertEquals(1, number(join))
        assertEquals("no phone has joined", emptyList<String>(), stops(join))
        assertEquals(listOf("code2"), stops(join.copy(joined = true)))
        assertEquals(2, number(up(PhoneStep.SCAN, WIFI)))
        assertEquals(listOf("code1"), stops(up(PhoneStep.SCAN, WIFI)))
        assertNull("one code needs no number", number(up(PhoneStep.SCAN)))
        assertEquals(listOf("own"), stops(up(PhoneStep.SCAN)))
    }

    /** After a delete the focus is on the next card, not back at the top of a long list. */
    @Test
    fun theFocusStaysInTheListAfterADelete() {
        val all = shots.map { it.id }
        fun then(view: ViewState?, left: List<CaptureItem>): String? {
            val frame = page(Route(ScreenId.SHOTS), left, checkNotNull(view)).second
            return frame.start?.id
        }
        for ((i, id) in all.withIndex()) {
            val (ctx, frame) = page(Route(ScreenId.SHOTS), shots, ViewState())
            assertEquals("as it opens", "rQr", frame.start?.id ?: frame.stops.first().id.id)
            val view = frame.stops.single { it.id.id == id }.press(ctx)?.view
            val next = all.getOrNull(i + 1) ?: all[i - 1]
            assertEquals(next, then(view, shots.filter { it.id != id }))
        }
        val (ctx, marked) = page(Route(ScreenId.SHOTS), shots, ViewState(picked = all.take(2).toSet()))
        val view = marked.stops.single { it.isNext }.press(ctx)?.view
        assertEquals(all[2], then(view, shots.drop(2)))
    }

    /** From the one code to the Karoo's own two: head and code stay where they are. */
    @Test
    fun theCodeKeepsItsPlaceOnTheKaroosOwnWifi() {
        val one = phonePage(up(PhoneStep.SCAN))
        val head = one.elements.single { it.id.id == "body" } as Text
        assertTrue("in the rider's colour", head.accent)
        for (step in listOf(PhoneStep.JOIN, PhoneStep.SCAN)) {
            val own = phonePage(up(step, WIFI))
            val numbered = own.elements.single { it.id.id == "head" } as Text
            assertEquals(numbered.style, head.style)
            assertEquals(numbered.rect.y, head.rect.y, 0.0)
            val codes = listOf(one, own).map { it.elements.filterIsInstance<Qr>().single().rect.y }
            assertEquals(codes[0], codes[1], 0.0)
        }
    }

    /** Where Android has to be asked, the way on is the one button in the rider's colour. */
    @Test
    fun theWayOnIsInTheRidersColour() {
        fun accents(phone: PhoneState) =
            phonePage(phone).elements.filterIsInstance<Link>().filter { it.accent }.map { it.id.id }
        assertEquals(listOf("ok"), accents(PhoneState.NeedsOk()))
        assertEquals(listOf("ok"), accents(PhoneState.NeedsOk(PhoneRefusal.FOR_GOOD)))
        assertEquals(listOf("location"), accents(PhoneState.LocationOff))
        assertEquals(emptyList<String>(), accents(up(PhoneStep.SCAN)))
        assertEquals(emptyList<String>(), accents(PhoneState.Failed))
    }

    /** ◀ asks before it cuts a phone off, and goes back from the question. */
    @Test
    fun aLinkedPhoneIsNotCutOffWithoutAQuestion() {
        val linked = page(up(PhoneStep.LINKED))
        val back = linked.second.elements.filterIsInstance<Pill>().single { it.id.id == "back" }
        assertEquals(MarkIds.UNPLUG to PillTone.ACCENT, back.icon to back.tone)
        assertNull(linked.second.elements.filterIsInstance<Qr>().firstOrNull())
        assertTrue(linked.second.elements.any { it is LinkMotion })
        assertEquals(0, linked.second.onBack!!(linked.first).pop)

        val (ctx, question) = page(up(PhoneStep.ASK))
        assertEquals(0, question.onBack!!(ctx).pop)
        assertEquals(listOf(null, 1), question.stops.map { it.press(ctx)?.pop })
        assertEquals(listOf("ASK", "LINKED", "LINKED"), asked)
        assertNull("elsewhere ◀ just leaves", phonePage(up(PhoneStep.SCAN)).onBack)
    }

    /** With a code out for a second phone, ◀ must not cut the first one off. */
    @Test
    fun fromACodeShownAgainTheWayBackIsToThePhone() {
        val (ctx, code) = page(up(PhoneStep.SCAN).copy(met = true))
        assertEquals(0, code.onBack!!(ctx).pop)
        assertEquals(listOf("LINKED"), asked)
        val own = up(PhoneStep.JOIN, WIFI).copy(met = true)
        assertNull("nobody is on it any more", phonePage(own).onBack)
        assertTrue(phonePage(own.copy(joined = true)).onBack != null)
    }

    /** No moving picture for a phone that asks for nothing any more. */
    @Test
    fun aPhoneThatFellSilentIsNotCalledConnected() {
        fun words(phone: PhoneState) = phonePage(phone).let { frame ->
            val head = frame.elements.filterIsInstance<Text>().single { it.id.id == "head" }
            head.lines to frame.elements.filterIsInstance<LinkMotion>().single().animated
        }
        val linked = words(up(PhoneStep.LINKED))
        val quiet = words(up(PhoneStep.LINKED).copy(quiet = true))
        assertTrue(linked.first != quiet.first)
        assertEquals(false, quiet.second)
    }

    @Test
    fun aPressGoesToAndroidAndThePageStays() {
        val states = listOf(
            PhoneState.Looking,
            up(PhoneStep.SCAN),
            PhoneState.NeedsOk(),
            PhoneState.LocationOff,
            PhoneState.Ended,
            PhoneState.Dropped,
            PhoneState.Failed,
        )
        states.forEach { phone ->
            val (ctx, frame) = page(phone)
            assertNull(frame.stops.single().press(ctx))
        }
        assertEquals(listOf("own", "own", "allow", "location", "again", "own", "own"), asked)
    }

    @Test
    fun everyStateFitsTheScreen() {
        val long = "http://192.168.100.200:8080/AbCdEfGh1234/"
        val ups = PhoneStep.entries.map { PhoneState.Up(long, it, WIFI, joined = true) } +
            PhoneState.Up(long, PhoneStep.SCAN, ownFailed = true) +
            PhoneState.Up(long, PhoneStep.LINKED, quiet = true)
        val rest = listOf(PhoneState.Looking, PhoneState.Dropped, PhoneState.Ended)
        (ups + NO_CODE + rest).forEach {
            val frame = phonePage(it, "shots/s1234567890")
            assertEquals("$it", Dims.SCREEN_H, frame.contentHeight)
        }
    }

    /** Where no code can come yet the page says why. */
    @Test
    fun withoutALinkThereIsNoCode() {
        NO_CODE.forEach { phone ->
            val frame = phonePage(phone)
            assertNull(frame.elements.filterIsInstance<Qr>().firstOrNull())
            assertTrue("$phone", frame.elements.any { it.id.id == "plain" })
        }
    }

    private val asked = mutableListOf<String>()
    private val asks = object : PhoneAsks {
        override fun ownWifi() = asked.plusAssign("own")

        override fun show(step: PhoneStep) = asked.plusAssign(step.name)

        override fun allow() = asked.plusAssign("allow")

        override fun openLocation() = asked.plusAssign("location")

        override fun again() = asked.plusAssign("again")
    }

    private fun up(step: PhoneStep, join: String? = null) = PhoneState.Up(BASE, step, join)

    private fun page(phone: PhoneState) =
        ctx(Route(ScreenId.PHONE), asks) { it.copy(phone = phone) }
            .let { it to PhoneScreen.build(it) }

    private fun stops(phone: PhoneState) = phonePage(phone).stops.map { it.id.id }

    private companion object {
        val NO_CODE = listOf(
            PhoneState.Making,
            PhoneState.NeedsOk(),
            PhoneState.NeedsOk(PhoneRefusal.ONCE),
            PhoneState.NeedsOk(PhoneRefusal.FOR_GOOD),
            PhoneState.LocationOff,
            PhoneState.WifiOff,
            PhoneState.Failed,
        )

        /** About what a letter of the page's largest text takes. */
        const val PX = 14.0
        const val BASE = "http://192.168.1.20:8080/AbCdEfGh1234/"
        const val WIFI = "WIFI:T:WPA;S:DIRECT-K3-Doppio;P:abcdefgh2345;;"
    }
}

private typealias Frame = ScreenFrame<BuildCtx>
