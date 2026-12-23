package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.home.HomeFrame
import com.alex.karoo.doppio.app.core.home.HomeSpec
import com.alex.karoo.doppio.app.core.home.HomeWorld
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.android.MotionStage
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
import kotlin.random.Random

/**
 * The motion of the picture `home`: the rider pedals on the spot while an endless world made by
 * rules passes ([HomeWorld]), made from [seed], another one each time the process starts. Frame 0
 * is the still: the road at its start and the first frame of the crank turn, the same for every
 * seed. The ride starts there again whenever its parts are opened again, as for another colour.
 *
 * Register it under `PictureIds.HOME`, once a process. Its parts are `pic_home_ground`, as large as
 * the picture, the pages `pic_home_world_<n>` and their table, the raw resource `pic_home_art`
 * ([HomeArt]), and `pic_home_rider_<colour>` per rider colour; only the shown colour's rider is
 * opened.
 *
 * The world is made, and its opening planned, in [open], off the main thread; after that only
 * [advance] plans, on the main thread, as much as the road moved: nothing runs in the background.
 */
class HomeRide(val seed: Int = Random.nextInt()) : PictureMotion {
    /** How far the road has gone by, in picture px. */
    internal var road = 0.0
        private set

    /** Where the cranks are in their turn, from 0 to 1. */
    internal var turn = 0.0
        private set

    /** Made by the first [open] after a [restart], then read and moved on the main thread only. */
    @Volatile
    private var world: HomeWorld? = null

    /**
     * 60, a trial build's `doppio.homeFps`, or a debug launch's `home_fps`; 1 once the ride has
     * stopped ([broken]), as nothing moves then.
     */
    override val framesPerSecond: Int get() = if (broken) 1 else Debug.fps

    /** The world goes too: it has let go of the road behind it, so [open] makes it anew. */
    override fun restart() {
        road = 0.0
        turn = 0.0
        world = null
        broken = false
    }

    override fun advance(seconds: Double) {
        if (broken) return
        road += seconds * ROAD_PX_PER_SECOND
        turn = (turn + seconds * CRANK_RPM / 60) % 1
        val w = world ?: return
        try {
            w.advance(road)
        } catch (e: RuntimeException) {
            stop(e)
        }
    }

    /**
     * Set when the world failed to plan or to draw: the picture then stands where it was, as a
     * part that does not open leaves it still; it never breaks the screen.
     */
    @Volatile
    private var broken = false

    private fun stop(e: RuntimeException) {
        if (broken) return
        broken = true
        Log.w(TAG, "The Home ride stopped", e)
    }

    override fun open(parts: PictureParts, tint: ColourRef?): MotionStage? {
        val colour = tint?.name ?: return null
        val rider = parts.bitmap("${NAME}_rider_$colour") ?: return null
        val art = HomeArt.parse(parts.text("${NAME}_art") ?: return null)
        val ground = parts.bitmap("${NAME}_ground") ?: return null
        val pages = (0 until art.pages).map { parts.bitmap("${NAME}_world_$it") ?: return null }
        return Stage(worldMade(), art, pages, ground, rider)
    }

    /** The world: made and planned to its opening on the first call after a [restart]. */
    internal fun worldMade(): HomeWorld = world ?: synchronized(this) {
        world ?: HomeWorld(HomeSpec.shipped, Debug.seed ?: seed).also {
            // Its opening only: the main thread's next advance() plans on to the road.
            it.advance(0.0)
            world = it
            Debug.log("home ride: seed ${it.seed}")
        }
    }

    private inner class Stage(
        val world: HomeWorld,
        val art: HomeArt,
        val pages: List<Bitmap>,
        val ground: Bitmap,
        val rider: Bitmap,
    ) : MotionStage {
        private val frame = HomeFrame(world)
        private val cells = art.byId(world.spec)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val from = Rect()
        private val to = RectF()

        override val width get() = world.spec.w
        override val height get() = world.spec.h

        override fun draw(canvas: Canvas) {
            // A rotor's angle from the road mod 36 s, a common period of every rotor and swing.
            val seconds = (road / ROAD_PX_PER_SECOND) % ROTOR_PERIOD
            val items = try {
                frame.visible(road)
            } catch (e: RuntimeException) {
                stop(e)
                canvas.drawBitmap(ground, 0f, 0f, paint)
                drawRider(canvas, art.rider.x.toFloat(), (art.rider.y + art.rider.h).toFloat())
                return
            }
            for (i in items.indices) {
                val it = items[i]
                when (it.layer) {
                    "ground" -> canvas.drawBitmap(ground, 0f, 0f, paint)
                    "rider" -> drawRider(canvas, it.x.toFloat(), it.y.toFloat())
                    else -> {
                        val x = snapped(it.x)
                        piece(canvas, it.frame, x, it.y, it.z, it.flip)
                        val dx = x - it.x
                        it.rotors?.let { rs ->
                            for (r in rs) {
                                val a = HomeFrame.angle(r.law, seconds)
                                rotor(canvas, r.keyId, r.x + dx, r.y, it.z, a)
                            }
                        }
                        it.front?.let { f -> piece(canvas, f.keyId, f.x + dx, f.y, it.z, it.flip) }
                    }
                }
            }
        }

        private fun snapped(x: Double) = if (Debug.snap) Math.round(x).toDouble() else x

        private fun cellOf(id: Int, z: Double): HomeArt.Cell? {
            val list = if (id >= 0) cells[id] else null
            return list?.let { HomeArt.pick(it, Math.round(z * 1000).toInt()) }
        }

        /** A piece with its origin at ([x], [y]), [y] its ground line, at scale [z]. */
        private fun piece(canvas: Canvas, id: Int, x: Double, y: Double, z: Double, flip: Boolean) {
            val c = cellOf(id, z) ?: return
            val s = z * 1000 / c.zc
            val left = (x - c.ox * s).toFloat()
            val top = (y - c.oy * s).toFloat()
            from.set(c.x, c.y, c.x + c.w, c.y + c.h)
            to.set(left, top, left + (c.w * s).toFloat(), top + (c.h * s).toFloat())
            if (flip) {
                val save = canvas.save()
                canvas.scale(-1f, 1f, x.toFloat(), 0f)
                canvas.drawBitmap(pages[c.page], from, to, paint)
                canvas.restoreToCount(save)
            } else {
                canvas.drawBitmap(pages[c.page], from, to, paint)
            }
        }

        /** A rotor turned by [radians] about its hub ([x], [y]). */
        private fun rotor(
            canvas: Canvas,
            id: Int,
            x: Double,
            y: Double,
            z: Double,
            radians: Double,
        ) {
            val c = cellOf(id, z) ?: return
            val s = (z * 1000 / c.zc).toFloat()
            val save = canvas.save()
            canvas.translate(x.toFloat(), y.toFloat())
            canvas.rotate(Math.toDegrees(radians).toFloat())
            from.set(c.x, c.y, c.x + c.w, c.y + c.h)
            to.set(-c.ox * s, -c.oy * s, (c.w - c.ox) * s, (c.h - c.oy) * s)
            canvas.drawBitmap(pages[c.page], from, to, paint)
            canvas.restoreToCount(save)
        }

        private fun drawRider(canvas: Canvas, x: Float, foot: Float) {
            val r = art.rider
            val f = (turn * r.frames).toInt() % r.frames
            val ax = f % r.cols * r.w
            val ay = f / r.cols * r.h
            from.set(ax, ay, ax + r.w, ay + r.h)
            to.set(x, foot - r.h, x + r.w, foot)
            canvas.drawBitmap(rider, from, to, paint)
        }
    }

    /**
     * Switches a debug build may set from its launch (MainActivity): a seed to rebuild a world
     * someone saw, the frames a second it draws (1 to 60), whole-pixel drawing. Release builds
     * keep the build's own rate (60, or a trial build's `doppio.homeFps`).
     */
    object Debug {
        @Volatile
        var seed: Int? = null

        @Volatile
        var fps: Int = BuildConfig.HOME_FPS

        @Volatile
        var snap: Boolean = false

        /** Where a debug build logs; release builds leave it empty. */
        @Volatile
        var log: (String) -> Unit = {}
    }

    private companion object {
        val NAME = PictureIds.HOME.value
        const val TAG = "HomeRide"
        const val ROAD_PX_PER_SECOND = 200.0
        const val CRANK_RPM = 80.0
        const val ROTOR_PERIOD = 36.0
    }
}
