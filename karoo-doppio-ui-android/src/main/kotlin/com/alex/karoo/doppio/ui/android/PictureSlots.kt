package com.alex.karoo.doppio.ui.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.graphics.withSave
import com.alex.karoo.doppio.ui.PictureRef
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * The picture seam of the UI kit: a [PictureRef] drawn as a drawable of the app found by name.
 * With a tint: `pic_<name>_<tint>` first, then `pic_<name>`. Without one: `pic_<name>`. Before
 * them all goes what the app's [PictureMaker] for that name puts together. A missing picture
 * draws a plain box in its reserved place.
 *
 * A picture may exist in another look, a night for example: [inLook] gives the slots that look for
 * `pic_<name>_<look>` before the names above, so a picture the look has no version of shows its
 * plain one.
 *
 * It also holds the app's [PictureMotion]s, one per picture name. Build one for the app's life
 * and register the makers and motions once: a motion keeps its place here while its view is gone,
 * until the stage of another picture, or of the same one in another look, is opened. Every look
 * shares the makers, the motions and the one stage. Main thread only.
 */
class PictureSlots private constructor(
    private val shared: Shared,
    private val look: String?,
) {
    constructor(context: Context) : this(Shared(context), null)

    private val resources get() = shared.resources
    private val stills get() = shared.stills
    private val makers get() = shared.makers
    private val motions get() = shared.motions
    private val stages get() = shared.stages
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()

    /** The same pictures in [look]; the slots themselves when they are in it already. */
    fun inLook(look: String?): PictureSlots =
        if (look == this.look) this else PictureSlots(shared, look)

    /** Gives the picture [name] its motion. A picture with none stands still. */
    fun register(name: String, motion: PictureMotion) {
        motions[name] = motion
    }

    /** Has [maker] put together the still of the picture [name]. */
    fun register(name: String, maker: PictureMaker) {
        makers[name] = maker
    }

    /** The motion of the picture [name]; `null`: a still picture. */
    fun motion(name: String): PictureMotion? = motions[name]

    /** The still of [picture], the one in its tint first; `null` when the app has none. */
    fun drawable(picture: PictureRef): Drawable? {
        val maker = makers[picture.name]
        // A picture that moves is alone on its page.
        val alone = picture.name in motions
        return stills.get(Asked(picture, look), alone, maker?.let { { made(it, picture) } }) {
            names(picture).firstNotNullOfOrNull { resources.drawable(it) }
        }
    }

    /** What [maker] puts together; `null` when a part is missing or does not open. */
    private fun made(maker: PictureMaker, picture: PictureRef): Drawable? =
        guarded(picture, "still") {
            maker.make(Parts(moving = false), picture)?.let {
                it.prepareToDraw()
                BitmapDrawable(resources.resources, it)
            }
        }

    /**
     * Draws the still of [picture] to fill [box] with corners of [radius]; a missing one as a box
     * in [standIn].
     */
    fun draw(canvas: Canvas, picture: PictureRef, box: RectF, radius: Float, standIn: Int) {
        val drawable = drawable(picture)
        if (drawable == null) {
            paint.color = standIn
            canvas.drawRoundRect(box, radius, radius, paint)
            return
        }
        canvas.withSave {
            clipCorners(this, box, radius)
            translate(box.left, box.top)
            drawable.setBounds(0, 0, box.width().roundToInt(), box.height().roundToInt())
            drawable.draw(this)
        }
    }

    /** Clips [canvas] to [box] with corners of [radius]. */
    fun clipCorners(canvas: Canvas, box: RectF, radius: Float) {
        if (radius <= 0f) {
            canvas.clipRect(box)
            return
        }
        clip.rewind()
        clip.addRoundRect(box, radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)
    }

    /**
     * Opens the stage of [picture]'s motion and hands it to [ready] on the main thread: at once
     * when it is open already, else when its parts are decoded: the motion then starts at its
     * still, which shows until then. `null`: the picture has no motion, or a part of it is missing
     * or did not fit in memory. One stage is kept, the last, until its motion is
     * [stale][PictureMotion.stale].
     */
    fun open(picture: PictureRef, ready: (MotionStage?) -> Unit) {
        val motion = motions[picture.name] ?: return ready(null)
        val asked = Asked(picture, look)
        stages.open(asked, motion.stale, motion::restart, { stage(motion, picture) }, ready)
    }

    /** The stage of [motion]; `null` when it does not open. Runs on the loader. */
    private fun stage(motion: PictureMotion, picture: PictureRef): MotionStage? =
        guarded(picture, "motion") { motion.open(Parts(moving = true), picture) }

    /** What [open] gives; `null` when it fails, with [what] of [picture] it was in the log. */
    private inline fun <T : Any> guarded(picture: PictureRef, what: String, open: () -> T?): T? =
        try {
            open()
        } catch (e: Exception) {
            // A broken or unreadable part leaves the picture still: it never breaks the screen.
            Log.w(TAG, "The $what of the picture ${picture.name} did not open", e)
            null
        } catch (e: OutOfMemoryError) {
            // So does a picture too large for the memory left.
            Log.w(TAG, "The $what of the picture ${picture.name} did not fit in memory", e)
            null
        }

    private fun names(picture: PictureRef): List<String> = PictureNames.of(
        listOfNotNull(picture.tint?.let { "${picture.name}_${it.name}" }, picture.name),
        look,
    )

    /**
     * The parts of a [moving] picture, or those a still is put together from, each in the look
     * where the look has it.
     */
    private inner class Parts(private val moving: Boolean) : PictureParts {
        override val look: String? get() = this@PictureSlots.look

        private fun id(name: String, find: (String) -> Int): Int =
            PictureNames.of(listOf(name), look).firstNotNullOfOrNull { found ->
                find(found).takeIf { it != 0 }
            } ?: 0

        override fun bitmap(name: String): Bitmap? {
            val id = id(name, resources::drawableId)
            if (id == 0) return null
            val options = BitmapFactory.Options().apply { inScaled = false }
            // No density: a canvas then draws it pixel for pixel, whatever its own density.
            return BitmapFactory.decodeResource(resources.resources, id, options)
                ?.apply {
                    density = Bitmap.DENSITY_NONE
                    // A moving picture's part is drawn on screen: its upload starts here, off the
                    // main thread, not on its first frame. A still's is drawn into the still.
                    if (moving) prepareToDraw()
                }
        }

        override fun text(name: String): String? {
            val id = id(name, resources::rawId)
            if (id == 0) return null
            return resources.resources.openRawResource(id).bufferedReader().use { it.readText() }
        }
    }

    /** What the slots of every look have in common. */
    private class Shared(context: Context) {
        val resources = NamedResources(context)
        val stills = StillKeeper<Drawable>()
        val makers = HashMap<String, PictureMaker>()
        val motions = HashMap<String, PictureMotion>()
        val stages = StageKeeper<Asked>(
            loader = Executors.newSingleThreadExecutor { work ->
                Thread(work, "pictures").apply { isDaemon = true }
            },
            main = Handler(Looper.getMainLooper()).let { main -> Executor { main.post(it) } },
        )
    }

    companion object {
        /** The ground of an action pill in tone `PICTURE`, over the role `pillPicture`. */
        val PILL_PICTURE = PictureRef("pill_picture")

        private const val TAG = "PictureSlots"
    }
}

/** The drawables a picture or a part of one may be, in the order they are looked for. */
internal object PictureNames {
    /**
     * [names], the most special first, with the ending of [look], then as they are: so a look's own
     * version always goes before a plain one.
     */
    fun of(names: List<String>, look: String?): List<String> =
        (if (look == null) emptyList() else names.map { "pic_${it}_$look" }) +
            names.map { "pic_$it" }
}
