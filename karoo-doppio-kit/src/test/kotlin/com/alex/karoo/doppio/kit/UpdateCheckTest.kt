package com.alex.karoo.doppio.kit

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the update check looks, what it makes of each answer and what it keeps. The time is the
 * test's own: the wall clock starts at [Rig.epoch] and can be put off from the time that passes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckTest {
    // When it looks.

    @Test
    fun itLooksAMinuteAfterEachStartWhateverTimeWasKept() = check { rig ->
        rig.memory.past = UpdatePast(ADDRESS, nextAt = rig.epoch + DAY, shownCode = 0)
        rig.start()
        advance(59_999)
        assertEquals(0, rig.looks.size)
        advance(1)
        assertEquals(listOf(60_000L), rig.looks)
    }

    @Test
    fun thenItLooksOnceADay() = check { rig ->
        rig.start()
        advance(60_000 + 3 * DAY)
        assertEquals(listOf(0, 1, 2, 3).map { 60_000 + it * DAY }, rig.looks)
    }

    @Test
    fun aRideHoldsTheFirstLookBackAndTheMinuteStartsAfterIt() = check { rig ->
        rig.riding.value = true
        rig.start()
        advance(5 * HOUR)
        assertEquals(0, rig.looks.size)
        rig.riding.value = false
        advance(59_999)
        assertEquals(0, rig.looks.size)
        advance(1)
        assertEquals(listOf(5 * HOUR + 60_000), rig.looks)
    }

    @Test
    fun aRideDuringTheMinuteStartsItAnew() = check { rig ->
        rig.start()
        advance(50_000)
        rig.riding.value = true
        advance(HOUR)
        rig.riding.value = false
        advance(60_000)
        assertEquals(listOf(50_000 + HOUR + 60_000), rig.looks)
    }

    @Test
    fun aRideThatStartsStopsALookAndNothingIsKept() = check { rig ->
        rig.memory.past = UpdatePast(ADDRESS, nextAt = 7, shownCode = 3)
        rig.answer = { awaitCancellation() }
        rig.start()
        advance(61_000)
        assertEquals(1, rig.looks.size)
        rig.riding.value = true
        advance(2 * HOUR)
        // The one write is the start's own: a look is owed.
        assertEquals(listOf(UpdatePast(ADDRESS, nextAt = 0, shownCode = 3)), rig.memory.writes)
        // The look is made up for once the ride is over.
        rig.answer = { UpdateAnswer(404, "") }
        rig.riding.value = false
        advance(60_000)
        assertEquals(2, rig.looks.size)
    }

    @Test
    fun aRideOverTheDayPutsTheLookOffUntilAfterIt() = check { rig ->
        rig.start()
        advance(60_000 + DAY - HOUR)
        rig.riding.value = true
        advance(3 * HOUR)
        rig.riding.value = false
        advance(60_000)
        assertEquals(listOf(60_000L, 60_000 + DAY + 2 * HOUR + 60_000), rig.looks)
    }

    @Test
    fun aRideBetweenTwoLooksAddsNone() = check { rig ->
        rig.start()
        advance(HOUR)
        rig.riding.value = true
        advance(HOUR)
        rig.riding.value = false
        advance(DAY - 3 * HOUR)
        assertEquals(1, rig.looks.size)
        advance(2 * HOUR)
        assertEquals(listOf(60_000L, 60_000 + DAY), rig.looks)
    }

    @Test
    fun aClockSetAheadBringsTheLookWithinTheHour() = check { rig ->
        rig.start()
        advance(60_000)
        rig.clockOff = 2 * DAY
        advance(HOUR)
        assertEquals(listOf(60_000L, 60_000 + HOUR), rig.looks)
    }

    @Test
    fun aClockSetBackDoesNotPutTheLookOffForDays() = check { rig ->
        rig.start()
        advance(60_000)
        rig.clockOff = -30 * DAY
        advance(HOUR)
        assertEquals(2, rig.looks.size)
        advance(DAY)
        assertEquals(3, rig.looks.size)
    }

    @Test
    fun theWaitIsShortByTheClockAndNeverOverAnHour() {
        val now = 1_778_335_407_081L
        assertEquals(0, UpdateCheck.msToLook(nextAt = 0, now))
        assertEquals(0, UpdateCheck.msToLook(now, now))
        assertEquals(1, UpdateCheck.msToLook(now + 1, now))
        assertEquals(HOUR, UpdateCheck.msToLook(now + HOUR, now))
        assertEquals(HOUR, UpdateCheck.msToLook(now + DAY, now))
        assertEquals("kept by a clock that ran ahead", 0, UpdateCheck.msToLook(now + DAY + 1, now))
    }

    // The switch.

    @Test
    fun switchedOffItAsksAndKeepsNothingAndLooksWithinAnHourOnceOn() = check { rig ->
        rig.wanted = false
        rig.start()
        advance(2 * DAY + 60_000)
        assertEquals(0, rig.looks.size)
        assertEquals(0L, rig.memory.past.nextAt)
        rig.wanted = true
        advance(HOUR)
        assertEquals(1, rig.looks.size)
    }

    // The answers.

    @Test
    fun aNewerReleasePutsUpOneCard() = check { rig ->
        rig.answer = { UpdateAnswer(200, manifest(code = 56, name = "1.1.0")) }
        rig.start()
        advance(60_000)
        assertEquals(listOf("1.1.0 over 1.0.0"), rig.cards)
        val kept = UpdatePast(ADDRESS, nextAt = rig.epoch + 60_000 + DAY, shownCode = 56)
        assertEquals(kept, rig.memory.past)
        advance(3 * DAY)
        assertEquals(1, rig.cards.size)
        // The next release has a card of its own.
        rig.answer = { UpdateAnswer(200, manifest(code = 57, name = "1.2.0")) }
        advance(DAY)
        assertEquals(listOf("1.1.0 over 1.0.0", "1.2.0 over 1.0.0"), rig.cards)
    }

    @Test
    fun aCardShownBeforeTheStartIsNotShownAgain() = check { rig ->
        rig.memory.past = UpdatePast(ADDRESS, nextAt = 0, shownCode = 56)
        rig.answer = { UpdateAnswer(200, manifest(code = 56)) }
        rig.start()
        advance(60_000 + DAY)
        assertEquals(2, rig.looks.size)
        assertEquals(0, rig.cards.size)
    }

    @Test
    fun theSameOrAnOlderReleaseIsNoNews() = check { rig ->
        for (code in listOf(55, 54)) {
            rig.answer = { UpdateAnswer(200, manifest(code = code, name = "9.9.9")) }
            rig.start()
            advance(60_000)
            assertEquals(DAY, rig.nextIn())
        }
        assertEquals(0, rig.cards.size)
        assertEquals(0L, rig.memory.past.shownCode)
    }

    @Test
    fun aCardTheKarooDoesNotTakeIsTriedAgainInAnHour() = check { rig ->
        rig.answer = { UpdateAnswer(200, manifest(code = 56, name = "1.1.0")) }
        rig.takes = { false }
        rig.start()
        advance(60_000)
        assertEquals(0L, rig.memory.past.shownCode)
        assertEquals(HOUR, rig.nextIn())
        rig.takes = { throw IOException("dead") }
        advance(HOUR)
        assertEquals(0L, rig.memory.past.shownCode)
        rig.takes = { true }
        advance(HOUR)
        assertEquals(56L, rig.memory.past.shownCode)
        assertEquals(3, rig.looks.size)
        assertEquals(3, rig.cards.size)
    }

    @Test
    fun noReleaseYetIsAnAnswerForTheDay() = check { rig ->
        rig.answer = { UpdateAnswer(404, "Not Found") }
        rig.start()
        advance(60_000)
        assertEquals(DAY, rig.nextIn())
    }

    @Test
    fun whatIsNoAnswerIsAskedAgainInAnHour() {
        val answers = mapOf<String, suspend () -> UpdateAnswer>(
            "a server error" to { UpdateAnswer(503, "") },
            "a redirect" to { UpdateAnswer(302, "") },
            "no network" to { UpdateAnswer(0, "") },
            "nothing in it" to { UpdateAnswer(200, "") },
            "a sign-in page" to { UpdateAnswer(200, "<html>hello</html>") },
            "a list" to { UpdateAnswer(200, "[]") },
            "no code" to { UpdateAnswer(200, """{"packageName":"a.b","latestVersion":"2"}""") },
            "a code in words" to { UpdateAnswer(200, manifest(code = "new")) },
            "another app" to { UpdateAnswer(200, manifest(code = 99, app = "c.d")) },
            "a dead service" to { throw IOException("dead") },
        )
        for ((what, answer) in answers) {
            check { rig ->
                rig.answer = answer
                rig.start()
                advance(60_000)
                assertEquals(what, HOUR, rig.nextIn())
                assertEquals(what, 0, rig.cards.size)
                advance(HOUR)
                assertEquals(what, 2, rig.looks.size)
            }
        }
    }

    @Test
    fun anAnswerThatDoesNotComeIsGivenUpAfter45Seconds() = check { rig ->
        rig.answer = { awaitCancellation() }
        rig.start()
        advance(60_000 + 44_999)
        assertEquals(0L, rig.memory.past.nextAt)
        advance(1)
        assertEquals(HOUR, rig.nextIn())
    }

    @Test
    fun aLateAnswerWithinTheTimeCounts() = check { rig ->
        val answer = CompletableDeferred<UpdateAnswer>()
        rig.answer = { answer.await() }
        rig.start()
        advance(100_000)
        answer.complete(UpdateAnswer(200, manifest(code = 56)))
        advance(1)
        assertEquals(1, rig.cards.size)
    }

    // The address.

    @Test
    fun anotherAddressStartsAfresh() = check { rig ->
        rig.memory.past = UpdatePast("https://example.org/old.json", nextAt = 9, shownCode = 56)
        rig.answer = { UpdateAnswer(200, manifest(code = 56)) }
        rig.start()
        runCurrent()
        assertEquals(UpdatePast(ADDRESS), rig.memory.past)
        advance(60_000)
        assertEquals(1, rig.cards.size)
    }

    @Test
    fun anAppWithNoAddressNeverAsks() = check(address = null) { rig ->
        rig.start()
        advance(2 * DAY)
        assertEquals(0, rig.looks.size)
        assertTrue(rig.memory.writes.isEmpty())
        assertFalse(rig.running)
    }

    // The frozen names: a Karoo in use holds them.

    @Test
    fun theNamesOnTheKarooStayAsTheyAre() {
        assertEquals("update_check", UpdateNames.FILE)
        assertEquals("manifest_url", UpdateNames.KEY_ADDRESS)
        assertEquals("next_check", UpdateNames.KEY_NEXT_AT)
        assertEquals("notified_code", UpdateNames.KEY_SHOWN_CODE)
        assertEquals(".update", UpdateNames.CARD_ID)
        assertEquals(".UPDATE", UpdateNames.TAP_ACTION)
    }

    // The rig.

    private class Memory : UpdateMemory {
        var past = UpdatePast()
        val writes = mutableListOf<UpdatePast>()

        override fun read() = past

        override fun write(past: UpdatePast) {
            this.past = past
            writes += past
        }
    }

    /** One check of the app `a.b`, 1.0.0 (55), with everything around it in the test's hand. */
    private class Rig(private val scope: TestScope, address: String?) {
        val epoch = 1_778_335_407_081L
        var clockOff = 0L
        val memory = Memory()
        val riding = MutableStateFlow(false)
        var wanted = true
        var answer: suspend () -> UpdateAnswer = { UpdateAnswer(200, manifest(code = 55)) }
        var takes: () -> Boolean = { true }

        /** When it looked, in ms since the test began. */
        val looks = mutableListOf<Long>()

        /** The cards it tried to put up. */
        val cards = mutableListOf<String>()

        private var job: Job? = null
        val running get() = job?.isActive == true

        private val link = object : UpdateLink {
            override suspend fun fetch(address: String): UpdateAnswer {
                assertEquals(ADDRESS, address)
                looks += scope.currentTime
                return answer()
            }

            override fun show(card: UpdateCardText): Boolean {
                cards += card.message
                return takes()
            }
        }

        private val check = UpdateCheck(
            InstalledApp("a.b", "1.0.0", 55, address),
            memory,
            link,
            riding,
            wanted = { wanted },
            text = { latest, installed ->
                UpdateCardText("h", message = "$latest over $installed", "d", "b")
            },
            clock = ::now,
        )

        private fun now() = epoch + clockOff + scope.currentTime

        /** Starts the check, in place of one that runs: a new start of the app. */
        fun start() {
            job?.cancel()
            job = scope.backgroundScope.launch { check.run() }
        }

        /** How long from now until the kept time. */
        fun nextIn() = memory.past.nextAt - now()
    }

    private fun check(
        address: String? = ADDRESS,
        test: suspend TestScope.(Rig) -> Unit,
    ) = runTest { test(Rig(this, address)) }

    /** Lets [ms] pass, with everything that is due at its end. */
    private fun TestScope.advance(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private companion object {
        const val ADDRESS = "https://example.org/manifest.json"
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR

        /** A manifest as the release tool writes it. A [code] that is no number is in quotes. */
        fun manifest(code: Any, name: String = "1.1.0", app: String = "a.b"): String {
            val number = if (code is Int) "$code" else "\"$code\""
            return """
                {
                  "label": "A",
                  "packageName": "$app",
                  "latestApkUrl": "https://example.org/a.apk",
                  "latestVersion": "$name",
                  "latestVersionCode": $number,
                  "tags": ["performance"]
                }
            """.trimIndent()
        }
    }
}
