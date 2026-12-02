/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [UpdateCheck] through its plain-value constructor, with a fake port, in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckTest {
    private val pkg = "com.example.field"
    private val url = "https://example.com/releases/latest/download/manifest.json"
    private val second = 1_000L
    private val settle = 60 * second
    private val hour = 60 * 60 * second
    private val day = 24 * hour

    /** Wall-clock time at virtual time 0, so stored times look like real ones. */
    private val wall = 1_800_000_000_000L

    private fun manifest(code: Long, name: String = "1.$code.0", packageName: String = pkg) =
        """{"packageName":"$packageName","latestVersionCode":$code,"latestVersion":"$name"}"""

    private class Card(val id: String, val texts: UpdateTexts, val actionIntent: String)

    private class FakePort(private val clock: () -> Long) : UpdatePort {
        override val idle = MutableStateFlow(true)
        var answer: () -> String? = { null }
        val gets = mutableListOf<Long>()
        val cards = mutableListOf<Card>()

        override suspend fun get(url: String): String? {
            gets += clock()
            return answer()
        }

        override fun notify(id: String, texts: UpdateTexts, actionIntent: String) {
            cards += Card(id, texts, actionIntent)
        }
    }

    private class MemoryStore(
        override var nextCheck: Long = 0,
        override var notifiedCode: Long = 0,
        override var manifestUrl: String? = null,
    ) : UpdateCheck.Store {
        override fun forget(manifestUrl: String) {
            this.manifestUrl = manifestUrl
            nextCheck = 0
            notifiedCode = 0
        }
    }

    private val texts = UpdateTexts.Provider { latest, installed ->
        UpdateTexts("header", "latest $latest", "installed $installed", "action")
    }

    private fun TestScope.updateCheck(
        port: UpdatePort,
        store: UpdateCheck.Store = MemoryStore(),
        installedCode: Long = 5,
        packageName: String = pkg,
        manifestUrl: String? = url,
        enabled: () -> Boolean = { true },
    ) = UpdateCheck(
        port = port,
        enabled = enabled,
        texts = texts,
        now = { wall + currentTime },
        store = store,
        installedCode = installedCode,
        installedName = "1.5.0",
        packageName = packageName,
        manifestUrl = manifestUrl,
    )

    private fun TestScope.port() = FakePort { currentTime }

    // Schedule

    @Test fun `checks at start after the settle time, whatever the stored next check`() = runTest {
        val port = port()
        val store = MemoryStore(nextCheck = wall + 10 * day, manifestUrl = url)
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle - 1)
        runCurrent()
        assertEquals(emptyList<Long>(), port.gets)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(settle), port.gets)
    }

    @Test fun `checks again once a day`() = runTest {
        val port = port()
        val store = MemoryStore()
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle + 3 * day)
        runCurrent()
        assertEquals(listOf(settle, settle + day, settle + 2 * day, settle + 3 * day), port.gets)
        assertEquals(wall + settle + 4 * day, store.nextCheck)
    }

    @Test fun `a failed check tries again after an hour`() = runTest {
        val port = port()
        port.answer = { error("offline") }
        val store = MemoryStore()
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle + 2 * hour)
        runCurrent()
        assertEquals(listOf(settle, settle + hour, settle + 2 * hour), port.gets)
        assertEquals(wall + settle + 3 * hour, store.nextCheck)
    }

    @Test fun `a request that times out tries again after an hour`() = runTest {
        val port = port()
        port.answer = { error("unused") }
        val timingOut = object : UpdatePort by port {
            override suspend fun get(url: String): String? {
                port.gets += currentTime
                return withTimeout(45 * second) { awaitCancellation() }
            }
        }
        val store = MemoryStore()
        updateCheck(timingOut, store).start(backgroundScope)
        advanceTimeBy(settle + 45 * second + hour)
        runCurrent()
        assertEquals(listOf(settle, settle + 45 * second + hour), port.gets)
        assertEquals(0, port.cards.size)
    }

    @Test fun `a card that cannot be shown is tried again after an hour`() = runTest {
        val port = port()
        port.answer = { manifest(6) }
        var connected = false
        val flaky = object : UpdatePort by port {
            override fun notify(id: String, texts: UpdateTexts, actionIntent: String) {
                check(connected) { "Karoo not connected" }
                port.notify(id, texts, actionIntent)
            }
        }
        val store = MemoryStore()
        updateCheck(flaky, store).start(backgroundScope)
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(0, port.cards.size)
        assertEquals(0L, store.notifiedCode)
        assertEquals(wall + settle + hour, store.nextCheck)
        connected = true
        advanceTimeBy(hour)
        runCurrent()
        assertEquals(1, port.cards.size)
        assertEquals(6L, store.notifiedCode)
    }

    @Test fun `switched off it sends no request and still moves the next check on`() = runTest {
        val port = port()
        val store = MemoryStore()
        updateCheck(port, store, enabled = { false }).start(backgroundScope)
        advanceTimeBy(settle + 2 * day)
        runCurrent()
        assertEquals(emptyList<Long>(), port.gets)
        assertEquals(wall + settle + 3 * day, store.nextCheck)
    }

    // Idle only

    @Test fun `waits while a ride records`() = runTest {
        val port = port()
        port.idle.value = false
        updateCheck(port).start(backgroundScope)
        advanceTimeBy(5 * hour)
        runCurrent()
        assertEquals(emptyList<Long>(), port.gets)
        port.idle.value = true
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(listOf(5 * hour + settle), port.gets)
    }

    @Test fun `a ride start cancels a check that waits`() = runTest {
        val port = port()
        updateCheck(port).start(backgroundScope)
        advanceTimeBy(30 * second)
        port.idle.value = false
        advanceTimeBy(hour)
        runCurrent()
        assertEquals(emptyList<Long>(), port.gets)
        port.idle.value = true
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(listOf(30 * second + hour + settle), port.gets)
    }

    @Test fun `a ride start cancels a check that runs, and it runs again after the ride`() =
        runTest {
            val store = MemoryStore()
            val reply = CompletableDeferred<String?>()
            val port = object : UpdatePort {
                override val idle = MutableStateFlow(true)
                val gets = mutableListOf<Long>()
                val cards = mutableListOf<String>()
                override suspend fun get(url: String): String? {
                    gets += currentTime
                    return reply.await()
                }
                override fun notify(id: String, texts: UpdateTexts, actionIntent: String) {
                    cards += id
                }
            }
            updateCheck(port, store).start(backgroundScope)
            advanceTimeBy(settle + 10 * second)
            runCurrent()
            assertEquals(listOf(settle), port.gets)
            port.idle.value = false
            runCurrent()
            reply.complete(manifest(6))
            advanceTimeBy(hour)
            runCurrent()
            assertEquals(emptyList<String>(), port.cards)
            assertEquals(0L, store.nextCheck)
            port.idle.value = true
            advanceTimeBy(settle)
            runCurrent()
            assertEquals(listOf(settle, settle + 10 * second + hour + settle), port.gets)
            assertEquals(listOf("$pkg.update"), port.cards)
        }

    // The card

    @Test fun `a newer version gives one card with the app's texts`() = runTest {
        val port = port()
        port.answer = { manifest(6, name = "1.6.0") }
        val store = MemoryStore()
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle)
        runCurrent()
        val card = port.cards.single()
        assertEquals("$pkg.update", card.id)
        assertEquals("$pkg.UPDATE", card.actionIntent)
        assertEquals(UpdateTexts("header", "latest 1.6.0", "installed 1.5.0", "action"), card.texts)
        assertEquals(6L, store.notifiedCode)
    }

    @Test fun `the installed version or an older one gives no card`() = runTest {
        val port = port()
        val codes = mutableListOf(5L, 4L)
        port.answer = { manifest(codes.removeAt(0)) }
        updateCheck(port, installedCode = 5).start(backgroundScope)
        advanceTimeBy(settle + day)
        runCurrent()
        assertEquals(2, port.gets.size)
        assertEquals(0, port.cards.size)
    }

    @Test fun `one card per version`() = runTest {
        val port = port()
        val codes = mutableListOf(6L, 6L, 6L, 7L, 7L)
        port.answer = { manifest(codes.removeAt(0)) }
        updateCheck(port).start(backgroundScope)
        advanceTimeBy(settle + 4 * day)
        runCurrent()
        assertEquals(5, port.gets.size)
        assertEquals(listOf("latest 1.6.0", "latest 1.7.0"), port.cards.map { it.texts.message })
    }

    @Test fun `a card already shown before a restart is not shown again`() = runTest {
        val port = port()
        port.answer = { manifest(6) }
        val store = MemoryStore(notifiedCode = 6, manifestUrl = url)
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(1, port.gets.size)
        assertEquals(0, port.cards.size)
    }

    @Test fun `a manifest for another package gives no card`() = runTest {
        val port = port()
        port.answer = { manifest(6, packageName = "com.example.other") }
        val store = MemoryStore()
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(0, port.cards.size)
        assertEquals(0L, store.notifiedCode)
        assertEquals(wall + settle + hour, store.nextCheck)
    }

    @Test fun `no manifest gives no card and the next check a day later`() = runTest {
        val port = port()
        port.answer = { null }
        val store = MemoryStore()
        updateCheck(port, store).start(backgroundScope)
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(1, port.gets.size)
        assertEquals(0, port.cards.size)
        assertEquals(wall + settle + day, store.nextCheck)
    }

    @Test fun `a changed manifest URL forgets the last check`() = runTest {
        val port = port()
        port.answer = { manifest(6) }
        val store = MemoryStore(
            nextCheck = wall + 10 * day,
            notifiedCode = 6,
            manifestUrl = "https://example.com/test/manifest.json",
        )
        updateCheck(port, store).start(backgroundScope)
        runCurrent()
        assertEquals(url, store.manifestUrl)
        assertEquals(0L, store.nextCheck)
        assertEquals(0L, store.notifiedCode)
        advanceTimeBy(settle)
        runCurrent()
        assertEquals(1, port.cards.size)
        assertEquals(6L, store.notifiedCode)
    }

    @Test fun `no manifest URL means no check at all`() = runTest {
        val port = port()
        val job = updateCheck(port, manifestUrl = null).start(backgroundScope)
        advanceTimeBy(2 * day)
        runCurrent()
        assertEquals(emptyList<Long>(), port.gets)
        assertTrue(job.isCompleted)
    }
}
