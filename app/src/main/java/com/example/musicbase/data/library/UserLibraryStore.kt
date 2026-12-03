package com.example.musicbase.data.library

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

class UserLibraryStore(
    context: Context,
) {
    private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val lock = Any()

    suspend fun load(): UserLibrarySnapshot = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (!storageFile.exists()) return@withContext UserLibrarySnapshot()
            try {
                val raw = storageFile.readText(StandardCharsets.UTF_8)
                if (raw.isBlank()) return@withContext UserLibrarySnapshot()
                parseSnapshot(JSONObject(raw))
            } catch (_: Exception) {
                UserLibrarySnapshot()
            }
        }
    }

    suspend fun save(snapshot: UserLibrarySnapshot) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            try {
                val json = serializeSnapshot(snapshot).toString()
                val tmpFile = File(storageFile.parentFile, "$FILE_NAME.tmp")
                tmpFile.writeText(json, StandardCharsets.UTF_8)
                if (!tmpFile.renameTo(storageFile)) {
                    storageFile.writeText(json, StandardCharsets.UTF_8)
                    tmpFile.delete()
                }
            } catch (_: Exception) {
                // Ignore transient I/O errors to keep playback unaffected.
            }
        }
    }

    private fun parseSnapshot(root: JSONObject): UserLibrarySnapshot {
        val liked = parseTrackArray(root.optJSONArray("likedTracks"))
        val recent = parseTrackArray(root.optJSONArray("recentTracks"))
        val searchHistory = parseTrackArray(root.optJSONArray("searchHistory"))
        val playlistsArray = root.optJSONArray("playlists")
        val playlists = buildList {
            if (playlistsArray != null) {
                for (i in 0 until playlistsArray.length()) {
                    val obj = playlistsArray.optJSONObject(i) ?: continue
                    val id = obj.optNonNull("id")
                    val name = obj.optNonNull("name")
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        UserPlaylist(
                            id = id,
                            name = name,
                            tracks = parseTrackArray(obj.optJSONArray("tracks")),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }
        }
        return UserLibrarySnapshot(
            likedTracks = liked,
            playlists = playlists,
            recentTracks = recent,
            searchHistory = searchHistory,
        )
    }

    private fun parseTrackArray(array: JSONArray?): List<SavedTrack> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val videoId = obj.optNonNull("videoId")
                val title = obj.optNonNull("title")
                if (videoId.isBlank() || title.isBlank()) continue
                add(
                    SavedTrack(
                        videoId = videoId,
                        title = title,
                        artist = obj.optNonNull("artist").ifBlank { "-" },
                        durationSec = obj.optLong("durationSec", 0L).coerceAtLeast(0L),
                        thumbnailUrl = obj.optNonNull("thumbnailUrl")
                            .ifBlank { "https://i.ytimg.com/vi/$videoId/mqdefault.jpg" },
                        addedAtMs = obj.optLong("addedAtMs", 0L),
                    ),
                )
            }
        }
    }

    private fun serializeSnapshot(snapshot: UserLibrarySnapshot): JSONObject {
        return JSONObject().apply {
            put("likedTracks", serializeTrackArray(snapshot.likedTracks))
            put("recentTracks", serializeTrackArray(snapshot.recentTracks))
            put("searchHistory", serializeTrackArray(snapshot.searchHistory))
            val playlistsArray = JSONArray()
            snapshot.playlists.forEach { playlist ->
                playlistsArray.put(
                    JSONObject().apply {
                        put("id", playlist.id)
                        put("name", playlist.name)
                        put("createdAtMs", playlist.createdAtMs)
                        put("tracks", serializeTrackArray(playlist.tracks))
                    },
                )
            }
            put("playlists", playlistsArray)
        }
    }

    private fun serializeTrackArray(tracks: List<SavedTrack>): JSONArray {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(
                JSONObject().apply {
                    put("videoId", track.videoId)
                    put("title", track.title)
                    put("artist", track.artist)
                    put("durationSec", track.durationSec)
                    put("thumbnailUrl", track.thumbnailUrl)
                    put("addedAtMs", track.addedAtMs)
                },
            )
        }
        return array
    }

    private fun JSONObject.optNonNull(key: String): String {
        return if (isNull(key)) "" else optString(key, "").trim()
    }

    companion object {
        private const val FILE_NAME = "user_library.json"
    }
}
