package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.view.isVisible
import java.io.IOException

/**
 * Plays a video of the page Screenshots in its place on the page, again and again, until it is told
 * another one or none. It is seen only once the first frame is there, so the picture under it never
 * gives way to a black one. A video that cannot be played leaves that picture. While the window is
 * out of sight nothing plays; it begins anew after that. [uri]: where it is.
 */
@SuppressLint("ViewConstructor")
internal class FilmView(
    context: Context,
    private val uri: (String) -> Uri?,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var id: String? = null
    private var player: MediaPlayer? = null

    init {
        surfaceTextureListener = this
        isVisible = false
        isOpaque = false
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, CapturePainter.CORNER)
        }
    }

    /** Plays the video [id]; `null`: none. */
    fun show(id: String?) {
        if (id == this.id) return
        end()
        this.id = id
        alpha = 0f
        isVisible = id != null
        if (id != null && isAvailable) surfaceTexture?.let(::begin)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) end()
        else if (player == null && isAvailable) surfaceTexture?.let(::begin)
    }

    private fun begin(on: SurfaceTexture) {
        val at = id?.let(uri) ?: return
        val player = MediaPlayer().also { player = it }
        try {
            player.setSurface(Surface(on))
            player.setDataSource(context, at)
            player.isLooping = true
            player.setVolume(0f, 0f)
            player.setOnPreparedListener { it.start() }
            player.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) alpha = 1f
                false
            }
            // true: it is told, so no other listener hears of it.
            player.setOnErrorListener { _, _, _ -> true.also { end() } }
            player.prepareAsync()
        } catch (_: IOException) {
            end()
        } catch (_: IllegalStateException) {
            end()
        } catch (_: SecurityException) {
            end()
        }
    }

    private fun end() {
        alpha = 0f
        player?.release()
        player = null
    }

    override fun onSurfaceTextureAvailable(on: SurfaceTexture, w: Int, h: Int) = begin(on)

    override fun onSurfaceTextureSizeChanged(on: SurfaceTexture, w: Int, h: Int) = Unit

    override fun onSurfaceTextureUpdated(on: SurfaceTexture) = Unit

    override fun onSurfaceTextureDestroyed(on: SurfaceTexture): Boolean {
        end()
        return true
    }
}
