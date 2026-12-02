package com.example.musicbase.data.youtube

import java.util.concurrent.atomic.AtomicReference

/**
 * Holds the HTTP headers matching whichever InnerTube client resolved the active stream
 * so ExoPlayer in MusicService sends identical User-Agent / Origin / Referer / Cookie headers.
 */
object YouTubeStreamHeaderRegistry {
    private val activeHeaders = AtomicReference<Map<String, String>>(
        mapOf(
            "User-Agent" to YouTubeMusicClient.USER_AGENT,
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
        ),
    )

    fun update(userAgent: String, cookie: String = "") {
        val map = buildMap {
            put("User-Agent", userAgent)
            put("Origin", "https://www.youtube.com")
            put("Referer", "https://www.youtube.com/")
            if (cookie.isNotBlank()) {
                put("Cookie", cookie)
            }
        }
        activeHeaders.set(map)
    }

    fun currentHeaders(): Map<String, String> = activeHeaders.get()
}
