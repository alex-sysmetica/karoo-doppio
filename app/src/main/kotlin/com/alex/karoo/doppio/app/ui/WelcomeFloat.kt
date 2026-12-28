package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.MotionStage
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * The motion of the picture `welcome`: its ten props drift over a ground that stays, each on its
 * own path, a few pixels at most. Frame 0 is the still: every prop at rest.
 *
 * Register it under `PictureIds.WELCOME`. Its parts are `pic_welcome_ground`, as large as the
 * picture, and one `pic_welcome_<prop>` per prop: any size with even sides, the prop in the middle.
 */
class WelcomeFloat : PictureMotion {
    private var time = 0.0

    override fun restart() {
        time = 0.0
    }

    override fun advance(seconds: Double) {
        time += seconds
    }

    /** How far the prop [i] is from its resting place now, in picture px. */
    internal fun dx(i: Int): Double = PROPS[i].dx(time) * lead()

    internal fun dy(i: Int): Double = PROPS[i].dy(time) * lead()

    /** The drift grows out of the still, so its first frames do not jump. */
    private fun lead(): Double = easeInOut(min(1.0, time / LEAD_SECONDS))

    override fun open(parts: PictureParts, picture: PictureRef): MotionStage? {
        val ground = parts.bitmap("${NAME}_ground") ?: return null
        val props = PROPS.map { parts.bitmap("${NAME}_${it.name}") ?: return null }
        return Stage(ground, props)
    }

    private inner class Stage(val ground: Bitmap, val props: List<Bitmap>) : MotionStage {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        override val width get() = ground.width
        override val height get() = ground.height

        override fun draw(canvas: Canvas) {
            canvas.drawBitmap(ground, 0f, 0f, paint)
            for (i in props.indices) {
                val prop = props[i]
                val x = PROPS[i].x + dx(i) - prop.width / 2.0
                val y = PROPS[i].y + dy(i) - prop.height / 2.0
                canvas.drawBitmap(prop, x.toFloat(), y.toFloat(), paint)
            }
        }
    }

    /**
     * One prop: its resting place ([x], [y]), the middle of the prop in picture px, and its path,
     * a closed curve through that place. The path, its pace and where on it the prop starts come
     * from the prop's place [i] in the list, so every start looks the same.
     */
    internal class Prop(i: Int, val name: String, val x: Double, val y: Double) {
        private val right = (2 + 1.4 * chance(i, 1)) * sign(i, 5)
        private val down = (4.5 + 1.7 * chance(i, 2)) * sign(i, 6)
        private val from = 12 * chance(i, 4)

        /** The time of one way round its path, in seconds. */
        val cycle = 7 + 6 * chance(i, 3)

        fun dx(time: Double) = along(time, 0.7 * right, -right, 0.3 * right)

        fun dy(time: Double) = along(time, -down, 0.4 * down, 0.9 * down)

        /** From 0 through [a], [b] and [c] back to 0, a quarter of the cycle each, eased. */
        private fun along(time: Double, a: Double, b: Double, c: Double): Double {
            val quarters = (time + from) % cycle / cycle * 4
            val part = easeInOut(quarters - floor(quarters))
            return when (quarters.toInt()) {
                0 -> a * part
                1 -> a + (b - a) * part
                2 -> b + (c - b) * part
                else -> c * (1 - part)
            }
        }
    }

    internal companion object {
        private val NAME = PictureIds.WELCOME.value

        /** How long the drift takes to grow to its full size. */
        private const val LEAD_SECONDS = 2.0

        /** Back to front, as they are drawn. */
        val PROPS: List<Prop> = listOf(
            Triple("banana", 73.0, 75.0),
            Triple("croissant", 235.0, 36.0),
            Triple("chainring", 150.0, 347.0),
            Triple("cassette", 413.0, 186.0),
            Triple("bar", 434.0, 257.5),
            Triple("bottle", 56.0, 235.0),
            Triple("gel", 420.0, 334.0),
            Triple("heart", 395.0, 62.0),
            Triple("beans", 75.0, 400.0),
            Triple("cap", 238.0, 418.0),
        ).mapIndexed { i, (name, x, y) -> Prop(i, name, x, y) }

        /** A fixed number from 0 to 1 for the prop [i] and its trait [k]. */
        private fun chance(i: Int, k: Int): Double {
            val v = sin(i * 12.9898 + k * 78.233) * 43758.5453
            return v - floor(v)
        }

        private fun sign(i: Int, k: Int): Int = if (chance(i, k) < 0.5) -1 else 1

        /** The curve `ease-in-out`: the cubic Bézier (0.42, 0) (0.58, 1), solved for its time. */
        internal fun easeInOut(p: Double): Double {
            var u = p
            var steps = 0
            do {
                val off = ((0.52 * u - 0.78) * u + 1.26) * u - p
                u -= off / ((1.56 * u - 1.56) * u + 1.26)
            } while (abs(off) > 1e-9 && ++steps < 8)
            return u * u * (3 - 2 * u)
        }
    }
}
