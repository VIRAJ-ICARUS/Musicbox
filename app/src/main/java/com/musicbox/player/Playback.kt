
package com.musicbox.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

class Playback(context: Context) {

    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private var controllerFuture:
            com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    private var pendingQueue: List<Track> = emptyList()
    private var pendingIndex = 0
    private var pendingPosition = 0L
    private var pendingPlay = true
    private var desiredPlay = false

    var onEnded: () -> Unit = {}
    var onError: (String) -> Unit = {}
    var onTrackChanged: (Int) -> Unit = {}

    private val listener = object : Player.Listener {

        override fun onMediaItemTransition(
            mediaItem: MediaItem?,
            reason: Int
        ) {
            val index = controller?.currentMediaItemIndex ?: -1
            if (index >= 0) onTrackChanged(index)
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) {
                desiredPlay = false
                onEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            desiredPlay = false
            onError("Can't play this file: ${error.errorCodeName}")
        }
    }

    init {
        val token = SessionToken(
            appContext,
            ComponentName(appContext, MusicPlaybackService::class.java)
        )

        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future

        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)

                if (pendingQueue.isNotEmpty()) {
                    applyQueue(
                        c,
                        pendingQueue,
                        pendingIndex,
                        pendingPosition,
                        pendingPlay
                    )
                }
            } catch (e: Exception) {
                onError("Could not connect to playback service.")
            }
        }, appContext.mainExecutor)
    }

    val wantsPlay: Boolean
        get() = controller?.playWhenReady ?: desiredPlay

    val hasMedia: Boolean
        get() = (controller?.mediaItemCount ?: 0) > 0 ||
                pendingQueue.isNotEmpty()

    val positionMs: Int
        get() = (controller?.currentPosition ?: 0L)
            .coerceAtLeast(0L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()

    val durationMs: Int
        get() {
            val d = controller?.duration ?: 0L
            return if (d < 0) 0
            else d.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }

    fun setQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        startMs: Int = 0,
        autoPlay: Boolean = true
    ) {
        if (tracks.isEmpty()) return

        pendingQueue = tracks
        pendingIndex = startIndex.coerceIn(tracks.indices)
        pendingPosition = startMs.coerceAtLeast(0).toLong()
        pendingPlay = autoPlay
        desiredPlay = autoPlay

        controller?.let {
            applyQueue(
                it,
                pendingQueue,
                pendingIndex,
                pendingPosition,
                pendingPlay
            )
        }
    }


    private fun trackToMediaItem(track: Track): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .build()

        return MediaItem.Builder()
            .setUri(track.uri!!)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun applyQueue(
        player: MediaController,
        tracks: List<Track>,
        index: Int,
        startMs: Long,
        autoPlay: Boolean
    ) {
        val items = tracks.map { trackToMediaItem(it) }

        player.setMediaItems(items, index, startMs)
        player.prepare()

        if (autoPlay) player.play() else player.pause()
    }

    fun skipTo(index: Int, startMs: Int = 0, autoPlay: Boolean = true) {
        if (pendingQueue.isEmpty()) return
        if (index !in pendingQueue.indices) return

        pendingIndex = index
        pendingPosition = startMs.coerceAtLeast(0).toLong()
        pendingPlay = autoPlay
        desiredPlay = autoPlay

        controller?.let {
            if (it.mediaItemCount > index) {
                it.seekTo(index, pendingPosition)
                if (autoPlay) it.play() else it.pause()
            }
        }
    }


    fun addToQueue(track: Track, index: Int) {
        val safeIndex = index.coerceIn(0, pendingQueue.size)

        pendingQueue = pendingQueue.toMutableList().apply {
            add(safeIndex, track)
        }

        controller?.let { player ->
            player.addMediaItem(safeIndex, trackToMediaItem(track))
        }
    }

    fun removeFromQueue(index: Int) {
        if (index !in pendingQueue.indices) return

        val currentIndex = controller?.currentMediaItemIndex ?: pendingIndex

        // Don't remove the currently playing song.
        if (index <= currentIndex) return

        pendingQueue = pendingQueue.toMutableList().apply {
            removeAt(index)
        }

        controller?.removeMediaItem(index)
    }

    fun clearUpcoming() {
        val currentIndex = controller?.currentMediaItemIndex ?: pendingIndex

        if (currentIndex !in pendingQueue.indices) return

        pendingQueue = pendingQueue.take(currentIndex + 1)

        controller?.let { player ->
            if (currentIndex + 1 < player.mediaItemCount) {
                player.removeMediaItems(
                    currentIndex + 1,
                    player.mediaItemCount
                )
            }
        }
    }


    fun setRepeatMode(mode: Int) {
        controller?.repeatMode = when (mode) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun resume() {
        desiredPlay = true
        controller?.play()
    }

    fun pause() {
        desiredPlay = false
        controller?.pause()
    }

    fun seekTo(ms: Int) {
        controller?.seekTo(ms.coerceAtLeast(0).toLong())
    }

    fun stop() {
        desiredPlay = false
        pendingQueue = emptyList()
        pendingIndex = 0
        pendingPosition = 0L
        controller?.stop()
        controller?.clearMediaItems()
    }

    fun release() {
        controller?.removeListener(listener)
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
        controller = null
        controllerFuture = null
    }
}

