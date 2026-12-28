package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.util.Log
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.home.HomeFrame
import com.alex.karoo.doppio.app.core.home.HomeSpec
import com.alex.karoo.doppio.app.core.home.HomeWorld
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.MotionStage
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
import java.lang.ref.WeakReference
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * The motion of the picture `home`: the rider pedals on the spot while an endless world made by
 * rules passes ([HomeWorld]), made from [seed], another one each time the process starts. Frame 0
 * is the still: the road at its start and the first frame of the crank turn, the same for every
 * seed. The ride starts there again whenever its parts are opened again, as for another colour.
 *
 * Register it under `PictureIds.HOME`, once a process. Its parts are `pic_home_ground`, as large as
 * the picture, the pages and their table, the raw resource `pic_home_art` ([HomeArt]), and the
 * riders' ([HomeRiders]): only the one who rides is opened. The still is put together by
 * [HomeStills].
 *
 * At night the parts are the night's, and the table names what only the night draws: the light a
 * city leaves in the sky behind it, and the bike's lights in `pic_home_lights`, the beam in front
 * and the radar's red behind (KE-176). The ride itself is the same.
 *
 * The world is made, and its opening planned, in [open], off the main thread; after that only
 * [advance] plans, on the main thread, as much as the road moved. In the background the ride only
 * opens the page of the next city, country or place, [AHEAD] s before it comes ([HomePacks]): it
 * asks as the road moves, so a picture that does not move loads nothing.
 *
 * @param cities the cities shown before, so this ride begins with another; `null`: any.
 * @param longCities whether a city passes with every district (`AppSettings.longCities`), read as
 *   the world is made; a change of it makes the ride [stale].
 */
class HomeRide(
    val seed: Int = Random.nextInt(),
    private val cities: HomeCities? = null,
    private val longCities: () -> Boolean = { false },
) : PictureMotion {
    /** How far the road has gone by, in picture px. */
    internal var road = 0.0
        private set

    /** Where the cranks are in their turn, from 0 to 1. */
    internal var turn = 0.0
        private set

    /** Made by the first [open] after a [restart], then read and moved on the main thread only. */
    @Volatile
    private var world: HomeWorld? = null

    /** Whether [world] was made with every district of a city in a passage. */
    @Volatile
    private var madeLong = false

    /** The open stage's packs. Weak: they go with the stage, whoever holds this ride. */
    @Volatile
    private var packs = WeakReference<HomePacks<Bitmap>>(null)

    /** The road at which the ride last looked which packs it needs. */
    private var lookedAt = NEVER

    /**
     * 60, a trial build's `doppio.homeFps`, or a debug launch's `home_fps`; 1 once the ride has
     * stopped ([broken]), as nothing moves then.
     */
    override val framesPerSecond: Int get() = if (broken) 1 else Debug.fps

    /** The rider has asked for longer cities, or for shorter ones, since the world was made. */
    override val stale: Boolean get() = world != null && madeLong != long()

    private fun long(): Boolean = Debug.all ?: longCities()

    /** The world goes too: it has let go of the road behind it, so [open] makes it anew. */
    override fun restart() {
        road = 0.0
        turn = 0.0
        world = null
        packs = WeakReference(null)
        lookedAt = NEVER
        broken = false
    }

    override fun advance(seconds: Double) {
        if (broken) return
        if (road == 0.0) road = Debug.at * ROAD_PX_PER_SECOND
        road += seconds * ROAD_PX_PER_SECOND
        turn = (turn + seconds * CRANK_RPM / 60) % 1
        val w = world ?: return
        try {
            w.advance(road)
            if (road - lookedAt >= ROAD_PX_PER_SECOND) look(w)
        } catch (e: RuntimeException) {
            stop(e)
        }
    }

    /** Once a second of road: which packs come, and which city is here. */
    private fun look(w: HomeWorld) {
        lookedAt = road
        packs.get()?.want(w.packsFor(road, AHEAD))
        w.cityAt(road)?.let { cities?.add(it) }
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

    override fun open(parts: PictureParts, picture: PictureRef): MotionStage? {
        val colour = picture.tint?.name ?: return null
        val riders = HomeRiders.parse(parts.text(HomeRiders.NAME) ?: return null)
        val who = riders.of(picture.version) ?: return null
        val tones = riders.tones(colour) ?: return null
        val bodies = parts.bitmap(who.bodies) ?: return null
        val jerseys = parts.bitmap(who.jerseys) ?: return null
        val art = HomeArt.parse(parts.text("${NAME}_art") ?: return null)
        val rider = RiderPen(bodies, jerseys, riders.cell, riders.jersey, tones)
        val ground = parts.bitmap("${NAME}_ground") ?: return null
        val night = art.night?.let { Night(it, parts.bitmap("${NAME}_lights") ?: return null) }
        val pages = art.pages.map {
            if (it.pack != null) null else parts.bitmap("${NAME}_${it.name}") ?: return null
        }
        val names = art.pages.filter { it.pack != null }.associate { it.pack to it.name }
        val opened = HomePacks(
            names = art.pages.map { it.pack.orEmpty() },
            loader = LOADER,
            load = { parts.bitmap("${NAME}_${names[it]}") },
            // Its pixels go now, not at some later collection; a frame being shown holds its own.
            release = Bitmap::recycle,
            failed = { name, e -> Log.w(TAG, "The Home ride goes on without $name", e) },
        )
        return Stage(worldMade(), art, pages, opened, ground, rider, night).also {
            packs = WeakReference(opened)
        }
    }

    /** The world: made and planned to its opening on the first call after a [restart]. */
    internal fun worldMade(): HomeWorld = world ?: synchronized(this) {
        val long = long()
        val visit = HomeWorld.Visit(
            all = long,
            first = Debug.first?.let { listOf(it) } ?: emptyList(),
            seen = cities?.seen() ?: emptyList(),
        )
        world ?: HomeWorld(HomeSpec.shipped, Debug.seed ?: seed, visit = visit).also {
            // Its opening only: the main thread's next advance() plans on to the road.
            it.advance(0.0)
            madeLong = long
            world = it
            Debug.log("home ride: seed ${it.seed}")
        }
    }

    private inner class Stage(
        val world: HomeWorld,
        val art: HomeArt,
        val pages: List<Bitmap?>,
        val packs: HomePacks<Bitmap>,
        val ground: Bitmap,
        val rider: RiderPen,
        val night: Night?,
    ) : MotionStage {
        private val frame = HomeFrame(world, night?.art?.reach ?: 0)
        private val cells = art.byId(world.spec)
        private val land = world.spec.land

        /**
         * By a piece's id: the middle of a skyline ([HomeArt.middleOf]), which lights the sky behind
         * it; not a number for any other piece. By day `null`.
         */
        private val skylines = night?.let { n ->
            DoubleArray(world.spec.pieces.size) {
                val p = world.spec.pieces[it]
                if (p.key.startsWith(n.art.glow.behind)) HomeArt.middleOf(p) else Double.NaN
            }
        }
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val fading = Paint(Paint.FILTER_BITMAP_FLAG)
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
                    "cityGround" -> flat(canvas, it)
                    "land" -> {
                        fading.alpha = Math.round(it.alpha * 255).toInt()
                        piece(canvas, it.frame, it.x, it.y, it.z, false, fading)
                    }
                    else -> {
                        val x = snapped(it.x)
                        glow(canvas, it, x)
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

        /** The page a cell lies on; `null` while it is not open: the cell is not drawn. */
        private fun pageOf(c: HomeArt.Cell): Bitmap? = pages[c.page] ?: packs.page(c.page)

        /**
         * What lies flat in a city, bent by its depth: the rows of its picture one after another,
         * each as far right as the ground there has gone by ([HomeFrame.Item.bend]). Rows that
         * move together are drawn together.
         */
        private fun flat(canvas: Canvas, it: HomeFrame.Item) {
            val c = cellOf(it.frame, it.z) ?: return
            val page = pageOf(c) ?: return
            val n = land.n
            val top = it.y - c.oy
            var r = 0
            while (r < c.h) {
                val speed = n[depthOf(top + r, n.size)]
                var end = r + 1
                while (end < c.h && n[depthOf(top + end, n.size)] == speed) end++
                val left = (it.x - c.ox + (speed - n[0]) * it.bend / 1000).toFloat()
                if (left < width && left + c.w > 0) {
                    from.set(c.x, c.y + r, c.x + c.w, c.y + end)
                    to.set(left, (top + r).toFloat(), left + c.w, (top + end).toFloat())
                    canvas.drawBitmap(page, from, to, paint)
                }
                r = end
            }
        }

        /** The middle of the row at [y] px (1x) in px (2x) below the horizon, within the table. */
        private fun depthOf(y: Double, size: Int): Int =
            (2 * y + 1 - land.horizon).toInt().coerceIn(0, size - 1)

        /** The light [it] leaves in the sky behind it at [x], when it is a city's skyline. */
        private fun glow(canvas: Canvas, it: HomeFrame.Item, x: Double) {
            val lights = skylines ?: return
            val glow = night?.art?.glow ?: return
            val middle = if (it.keyId >= 0) lights[it.keyId] else Double.NaN
            // Not before the city itself: a light alone would have no reason.
            if (middle.isNaN() || cellOf(it.frame, it.z)?.let(::pageOf) == null) return
            val c = HomeArt.pick(glow.cells, Math.round(it.z * 1000).toInt())
            cell(canvas, c, x + middle * it.z, glow.ground, it.z, false, paint)
        }

        /** A piece with its origin at ([x], [y]), [y] its ground line, at scale [z]. */
        @Suppress("LongParameterList")
        private fun piece(
            canvas: Canvas,
            id: Int,
            x: Double,
            y: Double,
            z: Double,
            flip: Boolean,
            with: Paint = paint,
        ) {
            cell(canvas, cellOf(id, z) ?: return, x, y, z, flip, with)
        }

        @Suppress("LongParameterList")
        private fun cell(
            canvas: Canvas,
            c: HomeArt.Cell,
            x: Double,
            y: Double,
            z: Double,
            flip: Boolean,
            with: Paint,
        ) {
            val page = pageOf(c) ?: return
            val s = z * 1000 / c.zc
            val left = (x - c.ox * s).toFloat()
            val top = (y - c.oy * s).toFloat()
            from.set(c.x, c.y, c.x + c.w, c.y + c.h)
            to.set(left, top, left + (c.w * s).toFloat(), top + (c.h * s).toFloat())
            if (flip) {
                val save = canvas.save()
                canvas.scale(-1f, 1f, x.toFloat(), 0f)
                canvas.drawBitmap(page, from, to, with)
                canvas.restoreToCount(save)
            } else {
                canvas.drawBitmap(page, from, to, with)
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
            val page = pageOf(c) ?: return
            val s = (z * 1000 / c.zc).toFloat()
            val save = canvas.save()
            canvas.translate(x.toFloat(), y.toFloat())
            canvas.rotate(Math.toDegrees(radians).toFloat())
            from.set(c.x, c.y, c.x + c.w, c.y + c.h)
            to.set(-c.ox * s, -c.oy * s, (c.w - c.ox) * s, (c.h - c.oy) * s)
            canvas.drawBitmap(page, from, to, paint)
            canvas.restoreToCount(save)
        }

        /** The rider, at night in the light of the bike. */
        private fun drawRider(canvas: Canvas, x: Float, foot: Float) {
            night?.drawUnder(canvas)
            val r = art.rider
            val f = (turn * r.frames).toInt() % r.frames
            rider.draw(canvas, f % r.cols, f / r.cols, x, foot - r.h)
            night?.drawOver(canvas)
        }
    }

    /**
     * What only the night draws round the rider. Under the rider: the lamp's beam on the road and
     * on all that stands in it, the haze in front of the lamp and the radar's red behind. Over the
     * rider: the red on the back and on the rear tyre. The bike stays where it is on the picture,
     * so its lights do too.
     */
    private class Night(val art: HomeArt.Night, lights: Bitmap) {
        private val beam = Light(art.beam, lights, beamPaint())
        private val under = Light(art.under, lights, Paint(Paint.FILTER_BITMAP_FLAG))
        private val over = Light(art.over, lights, Paint(Paint.FILTER_BITMAP_FLAG))

        fun drawUnder(canvas: Canvas) {
            beam.draw(canvas)
            under.draw(canvas)
        }

        fun drawOver(canvas: Canvas) = over.draw(canvas)
    }

    /** One light of the bike, cut from the picture [lights] and drawn at its place. */
    private class Light(at: HomeArt.Light, val lights: Bitmap, val paint: Paint) {
        private val from = Rect(at.x, at.y, at.x + at.w, at.y + at.h)
        private val to = Rect(at.left, at.top, at.left + at.w, at.top + at.h)

        fun draw(canvas: Canvas) = canvas.drawBitmap(lights, from, to, paint)
    }

    /**
     * Switches a debug build may set from its launch (MainActivity): a seed to rebuild a world
     * someone saw, the frames a second it draws (1 to 60), whole-pixel drawing, the way it visits
     * the cities, how far into its road it begins. Release builds keep the rider's settings and 60
     * frames a second, or a trial build's `doppio.homeFps`.
     */
    object Debug {
        @Volatile
        var seed: Int? = null

        @Volatile
        var fps: Int = BuildConfig.HOME_FPS

        @Volatile
        var snap: Boolean = false

        /** Every district of a city in one passage, or one; `null`: as the rider has set it. */
        @Volatile
        var all: Boolean? = null

        /** How far into its road the ride begins, in seconds; 0: at its still. */
        @Volatile
        var at: Int = 0

        /** The city the ride begins with; `null`: one the rider has not just seen. */
        @Volatile
        var first: String? = null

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

        /** How long before it comes a city's, country's or place's page is opened, in seconds. */
        const val AHEAD = 12

        /** Not looked yet: the first look is due at once. */
        const val NEVER = Double.NEGATIVE_INFINITY

        /** One thread for every page, gone when the ride has asked for none for a while. */
        val LOADER: Executor = ThreadPoolExecutor(
            1, 1, 10, TimeUnit.SECONDS, LinkedBlockingQueue(),
        ) { work ->
            Thread(work, "home-packs").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY + 1
            }
        }.apply { allowCoreThreadTimeOut(true) }

        /** How much of the beam's grey is added to the scene where there is no colour dodge. */
        const val ADDED_BEAM = 112

        /**
         * The beam brightens what is there by how light it is, up to twice: a lane mark or a post
         * flashes up as it passes, the dark stays dark. Colour dodge does that, from Android 10.
         * On an older one the beam's grey is added instead: the road is as light, 2 to 3 levels
         * off, only the marks flash less.
         */
        fun beamPaint() = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                blendMode = BlendMode.COLOR_DODGE
            } else {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                alpha = ADDED_BEAM
            }
        }
    }
}
