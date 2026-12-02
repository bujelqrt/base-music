package com.example.musicbase.data.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicParserTest {

    @Test
    fun extractVideoId_parsesSupportedUrlFormatsAndRawId() {
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://music.youtube.com/watch?list=RD1&v=dQw4w9WgXcQ&si=abc"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("https://www.youtube.com/live/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeMusicParser.extractVideoId("  dQw4w9WgXcQ  "))
    }

    @Test
    fun extractVideoId_returnsNullForQueriesAndBlankInput() {
        assertNull(YouTubeMusicParser.extractVideoId(""))
        assertNull(YouTubeMusicParser.extractVideoId("   "))
        assertNull(YouTubeMusicParser.extractVideoId("nadin amizah bertaut"))
        assertNull(YouTubeMusicParser.extractVideoId("shortid"))
    }

    @Test
    fun extractVisitorData_extractsValueFromHtml() {
        val html = """{"INNERTUBE_CONTEXT":{"client":{"visitorData":"Cgt12345_abc%3D%3D"}}}"""
        assertEquals("Cgt12345_abc%3D%3D", YouTubeMusicParser.extractVisitorData(html))
        assertNull(YouTubeMusicParser.extractVisitorData("<html>no visitor data</html>"))
    }

    @Test
    fun extractVisitorCookie_keepsOnlyVisitorInfoLivePairs() {
        val headers = listOf(
            "GPS=1; Domain=.youtube.com; Path=/",
            "VISITOR_INFO1_LIVE=abcXYZ123; Domain=.youtube.com; Secure; HttpOnly",
            "YSC=ignored; Path=/",
        )
        assertEquals("VISITOR_INFO1_LIVE=abcXYZ123", YouTubeMusicParser.extractVisitorCookie(headers))
        assertEquals("", YouTubeMusicParser.extractVisitorCookie(emptyList()))
    }

    @Test
    fun isBotCheckError_detectsLoginRequiredAndBotReasons() {
        assertTrue(YouTubeMusicParser.isBotCheckError("LOGIN_REQUIRED", "Sign in"))
        assertTrue(YouTubeMusicParser.isBotCheckError("ERROR", "Sign in to confirm you're not a bot"))
        assertTrue(YouTubeMusicParser.isBotCheckError("ERROR", "Please RELOAD the page"))
        assertFalse(YouTubeMusicParser.isBotCheckError("UNPLAYABLE", "Video unavailable"))
    }

    @Test
    fun selectAudioStreams_prefersMp4ThenHighestBitrateAndSkipsMissingUrls() {
        val raw = listOf(
            RawAudioFormat(
                url = "https://example.com/opus-160",
                mimeType = "audio/webm; codecs=\"opus\"",
                audioBitrate = null,
                bitrate = 160_400L,
                contentLength = 4_194_304L,
            ),
            RawAudioFormat(
                url = "",
                mimeType = "audio/mp4; codecs=\"mp4a.40.2\"",
                audioBitrate = 256,
                bitrate = 256_000L,
                contentLength = 5_000_000L,
            ),
            RawAudioFormat(
                url = "https://example.com/m4a-128",
                mimeType = "audio/mp4; codecs=\"mp4a.40.2\"",
                audioBitrate = 128,
                bitrate = 130_000L,
                contentLength = 3_145_728L,
            ),
            RawAudioFormat(
                url = "https://example.com/video-only",
                mimeType = "video/mp4; codecs=\"avc1\"",
                audioBitrate = null,
                bitrate = 1_500_000L,
                contentLength = 10_000_000L,
            ),
        )

        val streams = YouTubeMusicParser.selectAudioStreams(raw)
        assertEquals(2, streams.size)

        val best = streams[0]
        assertEquals("https://example.com/m4a-128", best.url)
        assertEquals("audio/mp4", best.mime)
        assertEquals("m4a", best.ext)
        assertEquals("128kbps", best.quality)
        assertEquals("3 MB", best.size)

        val second = streams[1]
        assertEquals("https://example.com/opus-160", second.url)
        assertEquals("audio/webm", second.mime)
        assertEquals("opus", second.ext)
        assertEquals("160kbps", second.quality)
        assertEquals("4 MB", second.size)
    }

    @Test
    fun selectAudioStreams_skipsUnsupportedDolbyAndManifestsAndAllowsProgressiveFallback() {
        val raw = listOf(
            RawAudioFormat(
                url = "https://manifest.googlevideo.com/api/manifest/hls_playlist/foo.m3u8",
                mimeType = "audio/mp4; codecs=\"mp4a.40.2\"",
                bitrate = 256_000L,
            ),
            RawAudioFormat(
                url = "https://example.com/dolby-ec3",
                mimeType = "audio/mp4; codecs=\"ec-3\"",
                bitrate = 384_000L,
            ),
            RawAudioFormat(
                url = "https://example.com/progressive-18",
                mimeType = "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                bitrate = 500_000L,
            ),
            RawAudioFormat(
                url = "https://example.com/opus-128",
                mimeType = "audio/webm; codecs=\"opus\"",
                bitrate = 128_000L,
            ),
        )

        val streams = YouTubeMusicParser.selectAudioStreams(raw)
        assertEquals(2, streams.size)
        assertEquals("https://example.com/opus-128", streams[0].url)
        assertEquals("https://example.com/progressive-18", streams[1].url)
    }

    @Test
    fun selectAudioStreams_returnsEmptyListWhenAllUrlsMissing() {
        val raw = listOf(
            RawAudioFormat(
                url = "   ",
                mimeType = "audio/mp4; codecs=\"mp4a.40.2\"",
                bitrate = 128_000L,
            ),
        )
        assertTrue(YouTubeMusicParser.selectAudioStreams(raw).isEmpty())
    }

    @Test
    fun formatByteSize_and_formatSecondsDuration_matchExpectedFormatting() {
        assertEquals("", YouTubeMusicParser.formatByteSize(0L))
        assertEquals("3 MB", YouTubeMusicParser.formatByteSize(3_145_728L))
        assertEquals("3.4 MB", YouTubeMusicParser.formatByteSize(3_565_158L))

        assertEquals("0:09", YouTubeMusicParser.formatSecondsDuration(9L))
        assertEquals("3:05", YouTubeMusicParser.formatSecondsDuration(185L))
        assertEquals("1:05:09", YouTubeMusicParser.formatSecondsDuration(3_909L))

        assertEquals(225L, YouTubeMusicParser.parseDurationTextToSeconds("3:45"))
        assertEquals(3003L, YouTubeMusicParser.parseDurationTextToSeconds("50.03"))
        assertEquals(3909L, YouTubeMusicParser.parseDurationTextToSeconds("1:05:09"))
        assertEquals(0L, YouTubeMusicParser.parseDurationTextToSeconds("LIVE"))
        assertEquals(0L, YouTubeMusicParser.parseDurationTextToSeconds(""))
    }

    @Test
    fun toStableNegativeTrackId_isDeterministicAndNegative() {
        val first = YouTubeMusicParser.toStableNegativeTrackId("dQw4w9WgXcQ")
        val second = YouTubeMusicParser.toStableNegativeTrackId("dQw4w9WgXcQ")
        val other = YouTubeMusicParser.toStableNegativeTrackId("9bZkp7q19f0")

        assertEquals(first, second)
        assertTrue(first < 0L)
        assertTrue(other < 0L)
        assertTrue(first != other)
    }

    @Test
    fun parseSearchSuggestions_extractsDeduplicatedQueriesUpToLimit() {
        val payload = """["mer",["merry christmas please don't call","merpati","Merpati","merindukanmu","merah jambu","mercon"],[]]"""
        val suggestions = YouTubeMusicParser.parseSearchSuggestions(payload, limit = 4)
        assertEquals(
            listOf(
                "merry christmas please don't call",
                "merpati",
                "merindukanmu",
                "merah jambu",
            ),
            suggestions,
        )
    }
}
