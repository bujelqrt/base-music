package com.example.musicbase.data.stats

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

class ListeningStatsStore(
    context: Context,
) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun load(): ListeningStatsSnapshot = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext ListeningStatsSnapshot()
        try {
            val raw = file.readText(StandardCharsets.UTF_8)
            val root = JSONObject(raw)
            val totalPlays = root.optInt("totalPlays", 0).coerceAtLeast(0)
            val totalListenMs = root.optLong("totalListenMs", 0L).coerceAtLeast(0L)
            val hasNightSession = root.optBoolean("hasNightSession", false)
            val arr = root.optJSONArray("tracks") ?: JSONArray()
            val tracks = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val videoId = obj.optClean("videoId")
                    if (videoId.isBlank()) continue
                    add(
                        TrackPlayStat(
                            videoId = videoId,
                            title = obj.optClean("title"),
                            artist = obj.optClean("artist"),
                            thumbnailUrl = obj.optClean("thumbnailUrl"),
                            playCount = obj.optInt("playCount", 1).coerceAtLeast(1),
                            totalMs = obj.optLong("totalMs", 0L).coerceAtLeast(0L),
                            lastPlayedAtMs = obj.optLong("lastPlayedAtMs", 0L).coerceAtLeast(0L),
                        ),
                    )
                }
            }
            ListeningStatsSnapshot(
                totalPlays = totalPlays,
                totalListenMs = totalListenMs,
                hasNightSession = hasNightSession,
                tracks = tracks,
            )
        } catch (_: Exception) {
            ListeningStatsSnapshot()
        }
    }

    suspend fun save(snapshot: ListeningStatsSnapshot) = withContext(Dispatchers.IO) {
        try {
            val arr = JSONArray()
            snapshot.tracks.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("videoId", t.videoId)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("thumbnailUrl", t.thumbnailUrl)
                        put("playCount", t.playCount)
                        put("totalMs", t.totalMs)
                        put("lastPlayedAtMs", t.lastPlayedAtMs)
                    },
                )
            }
            val root = JSONObject().apply {
                put("totalPlays", snapshot.totalPlays)
                put("totalListenMs", snapshot.totalListenMs)
                put("hasNightSession", snapshot.hasNightSession)
                put("tracks", arr)
            }
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(root.toString(), StandardCharsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), StandardCharsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun JSONObject.optClean(key: String): String {
        return if (isNull(key)) "" else optString(key, "")
    }

    companion object {
        private const val FILE_NAME = "listening_stats.json"
    }
}
