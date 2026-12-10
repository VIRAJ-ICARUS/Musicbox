package com.musicbox.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

object Importer {
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma")

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getString(0)
                if (!n.isNullOrBlank()) return n
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "song"
    }

    private fun safe(name: String) = name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").take(120)
    private fun sha1(b: ByteArray) = MessageDigest.getInstance("SHA-1").digest(b).joinToString("") { "%02x".format(it) }

    /**
     * Copies each picked file into the app's own storage (so it plays offline and a Drive/Downloads URI can never
     * break), reads its tags and embedded cover art, and skips songs that are already in the library.
     * Runs on a background thread.
     */
    suspend fun importUris(
        context: Context, uris: List<Uri>, existing: Set<String>, newId: () -> Long, onProgress: (Int, Int) -> Unit
    ): List<Track> = withContext(Dispatchers.IO) {
        val musicDir = File(context.filesDir, "music").apply { mkdirs() }
        val coverDir = File(context.filesDir, "covers").apply { mkdirs() }
        val seen = existing.toMutableSet()
        val out = mutableListOf<Track>()

        uris.forEachIndexed { index, uri ->
            onProgress(index, uris.size)
            try {
                val name = displayName(context, uri)
                val ext = name.substringAfterLast('.', "").lowercase()
                val mime = context.contentResolver.getType(uri) ?: ""
                if (!(mime.startsWith("audio/") || ext in AUDIO_EXT)) return@forEachIndexed

                val id = newId()
                val dest = File(musicDir, "${id}_${safe(name)}")
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { input.copyTo(it) }
                    true
                } ?: false
                if (!copied) return@forEachIndexed

                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(dest.absolutePath)
                    val title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                        ?: name.substringBeforeLast('.')
                    val artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                    val album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() } ?: "Unknown Album"
                    val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val seconds = (ms / 1000).toInt()

                    if (!seen.add("$title|$artist|$album|$seconds")) {   // already imported
                        dest.delete()
                        return@forEachIndexed
                    }
                    var cover: String? = null
                    val art = mmr.embeddedPicture
                    if (art != null && art.isNotEmpty()) {
                        val f = File(coverDir, sha1(art) + ".jpg")
                        if (!f.exists()) f.writeBytes(art)
                        cover = f.absolutePath
                    }
                    out += Track(id, title, artist, album, seconds, Uri.fromFile(dest), cover)
                } catch (e: Exception) {
                    Log.e("MusicBox", "Unreadable audio: $name", e)
                    dest.delete()
                } finally {
                    mmr.release()
                }
            } catch (e: Exception) {
                Log.e("MusicBox", "Import failed for $uri", e)
            }
        }
        onProgress(uris.size, uris.size)
        out
    }

    /** All audio files inside a picked folder (sub-folders included), plus the folder's name. */
    fun listAudioInTree(context: Context, treeUri: Uri): Pair<String, List<Uri>> {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        var rootName = rootId.substringAfterLast('/').substringAfterLast(':').ifBlank { "Imported folder" }
        resolver.query(
            DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId),
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() }?.let { rootName = it } }

        val out = mutableListOf<Uri>()
        fun walk(docId: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            resolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: ""
                    val mime = c.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) walk(id)
                    else if (mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in AUDIO_EXT)
                        out += DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                }
            }
        }
        walk(rootId)
        return rootName to out.sortedBy { it.toString() }
    }

    /** Copies a picked image into the app (scaled down) and returns the file path. */
    suspend fun importCoverImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) sample *= 2
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@withContext null
            val f = File(File(context.filesDir, "covers").apply { mkdirs() }, "img_${System.currentTimeMillis()}.jpg")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            f.absolutePath
        } catch (e: Exception) {
            Log.e("MusicBox", "Cover import failed", e)
            null
        }
    }
}

/** Decodes cover files at a sensible size and remembers recent ones. */
object CoverCache {
    private val cache = LruCache<String, ImageBitmap>(48)

    fun load(path: String, maxPx: Int = 600): ImageBitmap? {
        cache.get(path)?.let { return it }
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var s = 1
            while (bounds.outWidth / s > maxPx * 2 || bounds.outHeight / s > maxPx * 2) s *= 2
            val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
            bmp.asImageBitmap().also { cache.put(path, it) }
        } catch (e: Exception) {
            null
        }
    }
}