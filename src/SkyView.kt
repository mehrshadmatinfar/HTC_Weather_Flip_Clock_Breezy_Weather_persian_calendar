package com.htc.widget.weatherclock.openmeteo

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView

/** The still backdrop remains visible until the first decoded frame. */
internal class SkyView(ctx: Context, private val scene: String) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private var video: MediaPlayer? = null
    init {
        alpha = 0f
        surfaceTextureListener = this
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        release()
        val surface = Surface(texture)
        try {
            val player = MediaPlayer()
            video = player
            player.setSurface(surface)
            context.assets.openFd("weather_video/$scene.mp4").use {
                player.setDataSource(it.fileDescriptor,it.startOffset,it.length)
            }
            player.isLooping = true
            player.setVolume(0f,0f)
            player.setOnErrorListener { _,_,_ -> release(); true }
            player.setOnPreparedListener {
                if (video === it && isAttachedToWindow) {
                    fit(it)
                    it.start()
                }
            }
            player.setOnInfoListener { _,what,_ ->
                if (what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) animate().alpha(1f).setDuration(440).start()
                false
            }
            player.prepareAsync()
        } catch (_: Exception) {
            release()
        } finally {
            surface.release()
        }
    }

    private fun fit(player: MediaPlayer) {
        if (height==0 || width==0 || player.videoHeight==0 || player.videoWidth==0) return
        val ratio = (width.toFloat()/height)/(player.videoWidth.toFloat()/player.videoHeight)
        setTransform(Matrix().apply {
            setScale(maxOf(1f,1f/ratio),maxOf(1f,ratio),width/2f,height/2f)
        })
    }

    fun release() {
        animate().cancel()
        video?.release()
        video = null
        alpha = 0f
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) { video?.let(::fit) }
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { release(); return true }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {}
}
