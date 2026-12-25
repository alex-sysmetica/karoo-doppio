package com.alex.karoo.doppio.app.ui

import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The pages of the ride's cities: opened before one comes, let go behind it, never in the way. */
class HomePacksTest {
    /** A loader that works when told to. */
    private class Later : Executor {
        val work = ArrayDeque<Runnable>()
        override fun execute(r: Runnable) {
            work.addLast(r)
        }

        fun run() {
            while (work.isNotEmpty()) work.removeFirst().run()
        }
    }

    private val later = Later()
    private val opened = mutableListOf<String>()
    private val gone = mutableListOf<String>()
    private val failed = mutableListOf<String>()
    private val packs = HomePacks(
        names = listOf("", "lviv", "kyiv", "sand"),
        loader = later,
        load = {
            opened += it
            when (it) {
                "sand" -> throw OutOfMemoryError("no room")
                else -> it.uppercase()
            }
        },
        release = { gone += it },
        failed = { name, _ -> failed += name },
    )

    @Test
    fun aPageIsThereOnceTheLoaderHasOpenedIt() {
        packs.want(setOf("lviv"))
        assertNull("late: nothing to draw yet", packs.page(1))
        later.run()
        assertEquals("LVIV", packs.page(1))
        assertNull(packs.page(2))
    }

    @Test
    fun aPageWantedForLongIsOpenedOnce() {
        repeat(5) {
            packs.want(setOf("lviv"))
            later.run()
        }
        assertEquals(listOf("lviv"), opened)
    }

    @Test
    fun whatIsBehindIsLetGo() {
        packs.want(setOf("lviv"))
        later.run()
        packs.want(setOf("kyiv"))
        later.run()
        assertNull(packs.page(1))
        assertEquals("KYIV", packs.page(2))
        assertEquals(listOf("LVIV"), gone)
        packs.want(emptySet())
        assertEquals(listOf("LVIV", "KYIV"), gone)
    }

    @Test
    fun aPageThatIsNoLongerWantedIsNotOpened() {
        packs.want(setOf("lviv"))
        packs.want(emptySet())
        later.run()
        assertEquals(emptyList<String>(), opened)
        assertNull(packs.page(1))
    }

    @Test
    fun aPageLeftAndWantedAgainIsKeptOnce() {
        packs.want(setOf("lviv"))
        packs.want(emptySet())
        packs.want(setOf("lviv"))
        later.run()
        assertEquals("LVIV", packs.page(1))
        assertEquals(listOf("lviv"), opened)
        assertEquals(emptyList<String>(), gone)
    }

    /** Without its page the ride goes on; it is tried again the next time, not all the time. */
    @Test
    fun aPageThatDoesNotOpenIsTriedOnceAPassage() {
        repeat(3) {
            packs.want(setOf("sand"))
            later.run()
        }
        assertNull(packs.page(3))
        assertEquals(listOf("sand"), failed)
        packs.want(emptySet())
        packs.want(setOf("sand"))
        later.run()
        assertEquals(listOf("sand", "sand"), failed)
    }
}
