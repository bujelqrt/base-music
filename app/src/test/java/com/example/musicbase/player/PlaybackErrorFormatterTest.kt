package com.example.musicbase.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackErrorFormatterTest {

    @Test
    fun describe_combinesStreamMetaErrorCodeAndCause() {
        val message = PlaybackErrorFormatter.describe(
            errorCodeName = "ERROR_CODE_IO_BAD_HTTP_STATUS",
            streamMeta = "[VISIONOS/qrange/ok]",
            causeDetail = "HTTP 403",
        )
        assertEquals("[VISIONOS/qrange/ok] ERROR_CODE_IO_BAD_HTTP_STATUS: HTTP 403", message)
    }

    @Test
    fun describe_omitsMissingParts() {
        assertEquals(
            "ERROR_CODE_UNSPECIFIED",
            PlaybackErrorFormatter.describe("ERROR_CODE_UNSPECIFIED", null, null),
        )
        assertEquals(
            "[VISIONOS/hrange/unprobed] ERROR_CODE_UNSPECIFIED",
            PlaybackErrorFormatter.describe("ERROR_CODE_UNSPECIFIED", "[VISIONOS/hrange/unprobed]", null),
        )
    }

    @Test
    fun causeDetail_returnsDeepestCauseMessage() {
        val error = IllegalStateException("luar", RuntimeException("dalam"))
        assertEquals("dalam", PlaybackErrorFormatter.causeDetail(error))
    }

    @Test
    fun causeDetail_fallsBackToClassAndTopFrameWhenMessageBlank() {
        val error = RuntimeException("   ")
        error.stackTrace = arrayOf(StackTraceElement("com.example.Foo", "bar", "Foo.kt", 42))
        assertEquals("RuntimeException @ Foo.bar:42", PlaybackErrorFormatter.causeDetail(error))
    }

    @Test
    fun causeDetail_truncatesLongMessages() {
        val detail = PlaybackErrorFormatter.causeDetail(RuntimeException("x".repeat(200)))
        assertEquals(140, detail?.length)
    }

    @Test
    fun causeDetail_neverReturnsBlank() {
        val detail = PlaybackErrorFormatter.causeDetail(RuntimeException())
        assertTrue(detail!!.startsWith("RuntimeException"))
    }
}
