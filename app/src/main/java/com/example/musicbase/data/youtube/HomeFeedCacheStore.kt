package com.example.musicbase.data.youtube

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

class HomeFeedCacheStore(
    context: Context,
) {
    private val cacheFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val lock = Any()

    fun loadCachedOrDefaultSync(): List<YouTubeHomeSection> {
        synchronized(lock) {
            if (cacheFile.exists()) {
                try {
                    val raw = cacheFile.readText(StandardCharsets.UTF_8)
                    if (raw.isNotBlank()) {
                        val parsed = parseSections(JSONArray(raw))
                        if (parsed.isNotEmpty()) return parsed
                    }
                } catch (_: Exception) {
                    // Fall back to built-in seed catalog below.
                }
            }
            return DEFAULT_SECTIONS
        }
    }

    suspend fun save(sections: List<YouTubeHomeSection>) = withContext(Dispatchers.IO) {
        if (sections.isEmpty()) return@withContext
        synchronized(lock) {
            try {
                val json = serializeSections(sections).toString()
                val tmp = File(cacheFile.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(json, StandardCharsets.UTF_8)
                if (!tmp.renameTo(cacheFile)) {
                    cacheFile.writeText(json, StandardCharsets.UTF_8)
                    tmp.delete()
                }
            } catch (_: Exception) {
                // Non-fatal cache write failure.
            }
        }
    }

    private fun parseSections(array: JSONArray): List<YouTubeHomeSection> {
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optClean("id")
                val title = obj.optClean("title")
                val itemsArr = obj.optJSONArray("items") ?: continue
                val items = buildList(itemsArr.length()) {
                    for (j in 0 until itemsArr.length()) {
                        val itObj = itemsArr.optJSONObject(j) ?: continue
                        val videoId = itObj.optClean("videoId")
                        val itemTitle = itObj.optClean("title")
                        if (videoId.isBlank() || itemTitle.isBlank()) continue
                        add(
                            YouTubeSearchItem(
                                videoId = videoId,
                                title = itemTitle,
                                artist = itObj.optClean("artist").ifBlank { "YouTube" },
                                durationText = itObj.optClean("durationText"),
                                durationSec = itObj.optLong("durationSec", 0L).coerceAtLeast(0L),
                                thumbnailUrl = itObj.optClean("thumbnailUrl")
                                    .ifBlank { "https://i.ytimg.com/vi/$videoId/mqdefault.jpg" },
                            ),
                        )
                    }
                }
                if (id.isNotBlank() && title.isNotBlank() && items.isNotEmpty()) {
                    add(YouTubeHomeSection(id = id, title = title, items = items))
                }
            }
        }
    }

    private fun serializeSections(sections: List<YouTubeHomeSection>): JSONArray {
        val array = JSONArray()
        sections.forEach { section ->
            val itemsArr = JSONArray()
            section.items.forEach { item ->
                itemsArr.put(
                    JSONObject().apply {
                        put("videoId", item.videoId)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("durationText", item.durationText)
                        put("durationSec", item.durationSec)
                        put("thumbnailUrl", item.thumbnailUrl)
                    },
                )
            }
            array.put(
                JSONObject().apply {
                    put("id", section.id)
                    put("title", section.title)
                    put("items", itemsArr)
                },
            )
        }
        return array
    }

    private fun JSONObject.optClean(key: String): String {
        return if (isNull(key)) "" else optString(key, "").trim()
    }

    companion object {
        private const val FILE_NAME = "home_feed_cache.json"

        private fun seedItem(
            videoId: String,
            title: String,
            artist: String,
            durationText: String,
            durationSec: Long,
        ) = YouTubeSearchItem(
            videoId = videoId,
            title = title,
            artist = artist,
            durationText = durationText,
            durationSec = durationSec,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
        )

        val DEFAULT_SECTIONS: List<YouTubeHomeSection> = listOf(
            YouTubeHomeSection(
                id = "quick_picks",
                title = "Pilihan cepat",
                items = listOf(
                    seedItem("wn05Kgt73HA", "Bunga Maaf", "The Lantis", "4:16", 256L),
                    seedItem("CtRIsakAgjQ", "Nina", ".Feast", "6:50", 410L),
                    seedItem("HyhLsy6b0XI", "Bertaut", "Nadin Amizah", "5:21", 321L),
                    seedItem("8lPDFoOY9yU", "Rabun Jauh", "Bernadya", "4:01", 241L),
                    seedItem("hbL5jQCw3As", "33x", "Perunggu", "8:34", 514L),
                    seedItem("tu_EPBLOsns", "Lara", "Dialog Senja", "6:21", 381L),
                    seedItem("2BMFgMZLVGY", "Tiga Pagi", "Fletch", "5:24", 324L),
                    seedItem("CNbmVEEW-mA", "Yang Terdalam", "NOAH", "3:34", 214L),
                    seedItem("9JS47BC0WXc", "Ruang Rindu", "Letto", "3:50", 230L),
                ),
            ),
            YouTubeHomeSection(
                id = "pop_indonesia",
                title = "Pop Indonesia",
                items = listOf(
                    seedItem("CNbmVEEW-mA", "Yang Terdalam", "NOAH", "3:34", 214L),
                    seedItem("vOr0xFjKCKU", "Harusnya Aku", "Armada", "4:45", 285L),
                    seedItem("9JS47BC0WXc", "Ruang Rindu", "Letto", "3:50", 230L),
                    seedItem("zt4NeGqnCOk", "Jadi Kekasihku Saja", "Keisya Levronka", "2:51", 171L),
                    seedItem("gR5I408_tCc", "Awas Jatuh Cinta", "Armada", "6:26", 386L),
                    seedItem("8lPDFoOY9yU", "Rabun Jauh", "Bernadya", "4:01", 241L),
                ),
            ),
            YouTubeHomeSection(
                id = "global_hits",
                title = "Hits Global",
                items = listOf(
                    seedItem("jFCTQ68gxoY", "Hit the Wall", "Gracie Abrams", "3:17", 197L),
                    seedItem("wn05Kgt73HA", "Bunga Maaf", "The Lantis", "4:16", 256L),
                    seedItem("HyhLsy6b0XI", "Bertaut", "Nadin Amizah", "5:21", 321L),
                    seedItem("CtRIsakAgjQ", "Nina", ".Feast", "6:50", 410L),
                    seedItem("hbL5jQCw3As", "33x", "Perunggu", "8:34", 514L),
                    seedItem("2BMFgMZLVGY", "Tiga Pagi", "Fletch", "5:24", 324L),
                ),
            ),
        )
    }
}
