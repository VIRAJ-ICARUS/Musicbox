package com.musicbox.player

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val seconds: Int,
    val uri: Uri? = null,          // file:// URI of the copy inside the app's own storage
    val coverPath: String? = null  // cover image file (embedded art, or one you picked)
)

data class Playlist(
    val id: Long,
    val name: String,
    val trackIds: List<Long> = emptyList(),
    val coverPath: String? = null
)

data class LibraryData(
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val liked: Set<Long> = emptySet()
)

private inline fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val out = ArrayList<T>(length())
    for (i in 0 until length()) out.add(f(getJSONObject(i)))
    return out
}

/** Keeps the library, playlists and likes in one small JSON file inside the app's private storage. */
class LibraryStore(context: Context) {
    private val file = File(context.filesDir, "library.json")
    private val writer = Executors.newSingleThreadExecutor() // one writer = saves can never arrive out of order
    private var nextId = 1L

    @Synchronized
    fun newId(): Long = nextId++

    fun load(): LibraryData {
        if (!file.exists()) return LibraryData()
        return try {
            val o = JSONObject(file.readText())
            val tracks = o.optJSONArray("tracks").mapObjects { t ->
                Track(
                    id = t.getLong("id"),
                    title = t.getString("title"),
                    artist = t.getString("artist"),
                    album = t.getString("album"),
                    seconds = t.optInt("seconds"),
                    uri = Uri.fromFile(File(t.getString("path"))),
                    coverPath = t.optString("cover").ifEmpty { null }
                )
            }.filter { it.uri?.path?.let { p -> File(p).exists() } == true }   // forget files that have disappeared
            val playlists = o.optJSONArray("playlists").mapObjects { p ->
                val ids = p.optJSONArray("tracks")
                Playlist(
                    id = p.getLong("id"),
                    name = p.getString("name"),
                    trackIds = if (ids == null) emptyList() else (0 until ids.length()).map { ids.getLong(it) },
                    coverPath = p.optString("cover").ifEmpty { null }
                )
            }
            val likes = o.optJSONArray("liked")
            val liked = if (likes == null) emptySet() else (0 until likes.length()).map { likes.getLong(it) }.toSet()
            synchronized(this) {
                nextId = maxOf(o.optLong("nextId", 1L), (tracks.maxOfOrNull { it.id } ?: 0L) + 1, (playlists.maxOfOrNull { it.id } ?: 0L) + 1)
            }
            val ids = tracks.map { it.id }.toSet()
            LibraryData(tracks, playlists.map { p -> p.copy(trackIds = p.trackIds.filter { it in ids }) }, liked.filter { it in ids }.toSet())
        } catch (e: Exception) {
            file.renameTo(File(file.parentFile, "library.json.bad")) // keep a copy of a damaged file instead of overwriting it
            LibraryData()
        }
    }

    fun saveAsync(d: LibraryData) {
        val next = synchronized(this) { nextId }
        writer.execute {
            try {
                val o = JSONObject().put("nextId", next)
                o.put("tracks", JSONArray().apply {
                    d.tracks.forEach { t ->
                        put(JSONObject().put("id", t.id).put("title", t.title).put("artist", t.artist).put("album", t.album)
                            .put("seconds", t.seconds).put("path", t.uri?.path ?: "").put("cover", t.coverPath ?: ""))
                    }
                })
                o.put("playlists", JSONArray().apply {
                    d.playlists.forEach { p ->
                        put(JSONObject().put("id", p.id).put("name", p.name).put("cover", p.coverPath ?: "")
                            .put("tracks", JSONArray().apply { p.trackIds.forEach { put(it) } }))
                    }
                })
                o.put("liked", JSONArray().apply { d.liked.forEach { put(it) } })
                val tmp = File(file.parentFile, "library.json.tmp")
                tmp.writeText(o.toString())
                tmp.renameTo(file)
            } catch (e: Exception) {
                android.util.Log.e("MusicBox", "Could not save library", e)
            }
        }
    }
}