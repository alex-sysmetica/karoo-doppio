package com.alex.karoo.doppio.ui.android

import android.graphics.Canvas
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.PictureRef
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** How the stages of moving pictures are opened and kept. Its threads run by hand here. */
class StageKeeperTest {
    private val loader = ByHand()
    private val main = ByHand()
    private val keeper = StageKeeper<PictureRef>(loader, main)

    /** Each picture loaded, in order. */
    private val loads = mutableListOf<PictureRef>()

    /** Each picture whose motion went back to its still, in order. */
    private val restarts = mutableListOf<PictureRef>()

    /** Each stage handed over, in order. */
    private val given = mutableListOf<MotionStage?>()

    @Test
    fun aPictureAskedForAgainWhileItOpensIsLoadedOnce() {
        open(HOME)
        open(HOME)
        finish()
        assertEquals(listOf(HOME), loads)
        assertEquals("both get it", 2, given.size)
        assertSame("the same stage", given[0], given[1])
    }

    @Test
    fun aKeptStageIsHandedOverAtOnce() {
        open(HOME)
        finish()
        open(HOME)
        assertEquals(listOf(HOME), loads)
        assertEquals(2, given.size)
        assertSame(given[0], given[1])
    }

    @Test
    fun aMotionStartsAtItsStillWheneverItsStageIsOpened() {
        open(HOME)
        assertEquals("before its load, which reads it", listOf(HOME), restarts)
        assertEquals(emptyList<PictureRef>(), loads)
        open(HOME)
        finish()
        open(HOME)
        assertEquals("asked again and kept, it goes on where it was", listOf(HOME), restarts)
        open(HONEY)
        finish()
        open(WELCOME)
        finish()
        open(HONEY)
        assertEquals(listOf(HOME, HONEY, WELCOME, HONEY), restarts)
    }

    @Test
    fun aStageThatDidNotOpenIsTriedAgain() {
        open(HOME, makes = false)
        finish()
        assertNull(given.single())
        open(HOME)
        finish()
        assertEquals(listOf(HOME, HOME), loads)
        assertEquals(2, given.size)
        assertEquals("opened now", STAGE, given[1]?.width)
    }

    @Test
    fun oneStageIsKept() {
        open(HOME)
        finish()
        open(WELCOME)
        finish()
        open(HOME)
        finish()
        assertEquals(listOf(HOME, WELCOME, HOME), loads)
    }

    @Test
    fun anotherColourIsAnotherStage() {
        open(HOME)
        open(HONEY)
        finish()
        assertEquals(listOf(HOME, HONEY), loads)
    }

    @Test
    fun theLastPictureAskedForIsTheOneKept() {
        open(HOME)
        // Its load is done, but the main thread has not heard of it when Welcome is asked for.
        loader.run()
        open(WELCOME)
        finish()
        assertEquals("each asker is answered", 2, given.size)
        open(WELCOME)
        assertEquals("kept: Welcome", listOf(HOME, WELCOME), loads)
        assertEquals(3, given.size)
    }

    @Test
    fun aPictureAskedForAgainAfterAnotherIsStillLoadedOnce() {
        open(HOME)
        open(WELCOME)
        open(HOME)
        finish()
        assertEquals(listOf(HOME, WELCOME), loads)
        assertEquals("each asker is answered", 3, given.size)
        open(HOME)
        assertEquals("kept: Home, the last asked for", listOf(HOME, WELCOME), loads)
        assertEquals(4, given.size)
    }

    /** Its motion was made for a choice that has changed: what is kept is no use any more. */
    @Test
    fun aStaleStageIsOpenedAnew() {
        open(HOME)
        finish()
        open(HOME, stale = true)
        assertEquals("back to its still first", listOf(HOME, HOME), restarts)
        finish()
        assertEquals(listOf(HOME, HOME), loads)
        assertNotSame(given[0], given[1])
        open(HOME)
        assertSame("the new one is kept", given[1], given[2])
        assertEquals(listOf(HOME, HOME), loads)
    }

    private fun open(
        picture: PictureRef,
        makes: Boolean = true,
        stale: Boolean = false,
    ) = keeper.open(
        picture,
        stale = stale,
        restart = { restarts += picture },
        load = {
            loads += picture
            if (makes) Stage() else null
        },
        ready = { given += it },
    )

    private fun finish() {
        loader.run()
        main.run()
    }

    /** An executor that runs its work when told to. */
    private class ByHand : Executor {
        private val work = ArrayDeque<Runnable>()

        override fun execute(command: Runnable) {
            work += command
        }

        fun run() {
            while (work.isNotEmpty()) work.removeFirst().run()
        }
    }

    private class Stage : MotionStage {
        override val width = STAGE
        override val height = STAGE

        override fun draw(canvas: Canvas) = Unit
    }

    private companion object {
        const val STAGE = 10
        val HOME = PictureRef("home", ColourRef("forest"))
        val HONEY = PictureRef("home", ColourRef("honey"))
        val WELCOME = PictureRef("welcome")
    }
}
