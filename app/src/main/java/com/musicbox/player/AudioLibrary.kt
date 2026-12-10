
package com.musicbox.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

fun loadTrackFromUri(context: Context, uri: Uri): Track {
    val retriever = MediaMetadataRetriever()

    return try {
        retriever.setDataSource(context, uri)

        val title = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_TITLE
        ) ?: uri.lastPathSegment ?: "Unknown title"

        val artist = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_ARTIST
        ) ?: "Unknown artist"

        val album = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_ALBUM
        ) ?: "Unknown album"

        val duration = (
                retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                ).div(1000).toInt()

        Track(
            id = uri.toString().hashCode().toLong(),
            title = title,
            artist = artist,
            album = album,
            seconds = duration,
            uri = uri
        )
    } finally {
        retriever.release()
    }
}