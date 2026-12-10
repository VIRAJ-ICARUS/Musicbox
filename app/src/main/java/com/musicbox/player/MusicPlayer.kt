
package com.musicbox.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

class MusicPlayer(context: Context) {

    private val player = ExoPlayer.Builder(context).build()

    fun play(uri: Uri) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun resume() {
        player.play()
    }

    fun seekTo(seconds: Int) {
        player.seekTo(seconds.coerceAtLeast(0) * 1000L)
    }

    fun isPlaying(): Boolean = player.isPlaying

    fun currentPosition(): Int =
        (player.currentPosition.coerceAtLeast(0L) / 1000L).toInt()

    fun duration(): Int {
        val duration = player.duration
        return if (duration == C.TIME_UNSET) 0
        else (duration / 1000L).toInt()
    }

    fun release() {
        player.release()
    }
}
