package com.musicconverter.app.player

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicLibraryRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("crate_player", Context.MODE_PRIVATE)

    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(collection, projection, selection, null, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                result += Track(
                    id = id,
                    title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown title",
                    artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() } ?: "Unknown artist",
                    album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Unknown album",
                    durationMs = cursor.getLong(durationCol).coerceAtLeast(0L),
                    uri = ContentUris.withAppendedId(collection, id),
                    albumId = cursor.getLong(albumIdCol),
                    displayName = cursor.getString(displayCol) ?: ""
                )
            }
        }
        result
    }

    fun favourites(): Set<Long> =
        prefs.getStringSet("favourites", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun setFavourite(trackId: Long, favourite: Boolean) {
        val updated = favourites().toMutableSet()
        if (favourite) updated.add(trackId) else updated.remove(trackId)
        prefs.edit().putStringSet("favourites", updated.map { it.toString() }.toSet()).apply()
    }

    fun playlists(): List<CratePlaylist> {
        val raw = prefs.getString("playlists", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val ids = item.optJSONArray("trackIds") ?: JSONArray()
                CratePlaylist(
                    name = item.optString("name").trim(),
                    trackIds = (0 until ids.length()).mapNotNull { ids.optLong(it).takeIf { id -> id > 0L } }
                ).takeIf { it.name.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun savePlaylist(name: String, trackIds: List<Long>) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        val current = playlists().filterNot { it.name.equals(cleaned, ignoreCase = true) }.toMutableList()
        current.add(CratePlaylist(cleaned, trackIds.distinct()))
        val array = JSONArray()
        current.forEach { playlist ->
            val ids = JSONArray()
            playlist.trackIds.forEach(ids::put)
            array.put(JSONObject().put("name", playlist.name).put("trackIds", ids))
        }
        prefs.edit().putString("playlists", array.toString()).apply()
    }

    fun deletePlaylist(name: String) {
        val array = JSONArray()
        playlists().filterNot { it.name == name }.forEach { playlist ->
            val ids = JSONArray()
            playlist.trackIds.forEach(ids::put)
            array.put(JSONObject().put("name", playlist.name).put("trackIds", ids))
        }
        prefs.edit().putString("playlists", array.toString()).apply()
    }
}
