package com.example.musicbase.data.youtube

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

data class YouTubeStreamRequestConfig(
    val headers: Map<String, String>,
    val contentLengthBytes: Long = -1L,
    val useQueryRange: Boolean = false,
    val clientTag: String = "VISIONOS",
    val probeSucceeded: Boolean = false,
)

/**
 * Thread-safe registry pairing each resolved googlevideo stream URL with the exact
 * HTTP headers, known content length, and range mode (HTTP Range header vs &range= query)
 * that passed the device's connectivity probe.
 */
object YouTubeStreamHeaderRegistry {

    private const val MAX_ENTRIES = 64

    private val defaultConfig = YouTubeStreamRequestConfig(
        headers = buildHeaders(
            userAgent = YouTubeMusicClient.USER_AGENT,
            sendWebHeaders = true,
            cookie = "",
        ),
    )

    private val byUrl = ConcurrentHashMap<String, YouTubeStreamRequestConfig>()
    private val fallbackConfig = AtomicReference(defaultConfig)

    fun buildHeaders(
        userAgent: String,
        sendWebHeaders: Boolean,
        cookie: String = "",
    ): Map<String, String> = buildMap {
        put("User-Agent", userAgent)
        put("Accept", "*/*")
        if (sendWebHeaders) {
            put("Origin", "https://www.youtube.com")
            put("Referer", "https://www.youtube.com/")
            if (cookie.isNotBlank()) {
                put("Cookie", cookie)
            }
        }
    }

    fun register(url: String, config: YouTubeStreamRequestConfig) {
        if (byUrl.size >= MAX_ENTRIES) {
            byUrl.clear()
        }
        byUrl[url] = config
        fallbackConfig.set(config)
    }

    fun configFor(url: String): YouTubeStreamRequestConfig {
        return byUrl[url] ?: fallbackConfig.get()
    }
}
