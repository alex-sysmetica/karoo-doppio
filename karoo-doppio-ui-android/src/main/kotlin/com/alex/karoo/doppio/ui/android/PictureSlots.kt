package com.alex.karoo.doppio.ui.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
 * With a tint: `pic_<name>_<tint>` first, then `pic_<name>`. Without one: `pic_<name>`. A missing
 * picture draws a plain box in its reserved place.
 *
 * It also holds the app's [PictureMotion]s, one per picture name. Build one for the app's life
 * and register the motions once: a motion keeps its place here while its view is gone, until
 * the stage of another picture is opened. Main thread only.
 */
class PictureSlots(context: Context) {
    private val resources = NamedResources(context)
    private val stills = HashMap<String, Still>()
    private val motions = HashMap<String, PictureMotion>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val stages = StageKeeper(
        loader = Executors.newSingleThreadExecutor { work ->
            Thread(work, "pictures").apply { isDaemon = true }
        },
        main = Handler(Looper.getMainLooper()).let { main -> Executor { main.post(it) } },
    )

    /** Gives the picture [name] its motion. A picture with none stands still. */
    fun register(name: String, motion: PictureMotion) {
        motions[name] = motion
    }

    /** The motion of the picture [name]; `null`: a still picture. */
    fun motion(name: String): PictureMotion? = motions[name]

    /** The still of [picture], its tint's version first; `null` when the app has none. */
    fun drawable(picture: PictureRef): Drawable? {
        stills[picture.name]?.takeIf { it.picture == picture }?.let { return it.drawable }
        val drawable = names(picture).firstNotNullOfOrNull { resources.drawable(it) }
        stills[picture.name] = Still(picture, drawable)
        return drawable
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
        stages.open(picture, motion.stale, motion::restart, { stage(motion, picture) }, ready)
    }

    /** The stage of [motion]; `null` when it does not open. Runs on the loader. */
    private fun stage(motion: PictureMotion, picture: PictureRef): MotionStage? = try {
        motion.open(parts, picture.tint)
    } catch (e: Exception) {
        // A broken or unreadable part leaves the picture still: it never breaks the screen.
        Log.w(TAG, "The motion of the picture ${picture.name} did not open", e)
        null
    } catch (e: OutOfMemoryError) {
        // So does a picture too large for the memory left.
        Log.w(TAG, "The motion of the picture ${picture.name} did not fit in memory", e)
        null
    }

    private fun names(picture: PictureRef): List<String> = listOfNotNull(
        picture.tint?.let { "pic_${picture.name}_${it.name}" },
        "pic_${picture.name}",
    )

    private val parts = object : PictureParts {
        override fun bitmap(name: String): Bitmap? {
            val id = resources.drawableId("pic_$name")
            if (id == 0) return null
            val options = BitmapFactory.Options().apply { inScaled = false }
            // No density: a canvas then draws it pixel for pixel, whatever its own density.
            return BitmapFactory.decodeResource(resources.resources, id, options)
                ?.apply {
                    density = Bitmap.DENSITY_NONE
                    // Its upload starts here, off the main thread, not on its first frame.
                    prepareToDraw()
                }
        }

        override fun text(name: String): String? {
            val id = resources.rawId("pic_$name")
            if (id == 0) return null
            return resources.resources.openRawResource(id).bufferedReader().use { it.readText() }
        }
    }

    private class Still(val picture: PictureRef, val drawable: Drawable?)

    companion object {
        /** The ground of an action pill in tone `PICTURE`, over the role `pillPicture`. */
        val PILL_PICTURE = PictureRef("pill_picture")

        private const val TAG = "PictureSlots"
    }
}
