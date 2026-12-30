package com.simbiri.artnovax.media

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.IOException

internal actual fun openSound(
    path: String,
): Sound? {
    val player = MediaPlayer()
    return try {
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        player.setDataSource(path)
        player.prepare()
        AndroidSound(player)
    } catch (_: IOException) {
        player.release()
        null
    } catch (_: IllegalStateException) {
        player.release()
        null
    }
}

private class AndroidSound(
    private val player: MediaPlayer,
) : Sound {
    override val isPlaying: Boolean get() = player.isPlaying
    override val positionMillis: Long get() = player.currentPosition.toLong()
    override val durationMillis: Long = player.duration.toLong()

    override fun play() = player.start()

    override fun pause() {
        if (player.isPlaying) player.pause()
    }

    override fun seekTo(millis: Long) = player.seekTo(millis.toInt())

    override fun close() = player.release()
}
