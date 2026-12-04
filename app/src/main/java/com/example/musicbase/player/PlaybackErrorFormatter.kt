package com.example.musicbase.player

/**
 * Merangkai pesan error pemutaran yang ringkas dan bisa diuji di JVM.
 * Dipisah dari ViewModel supaya format diagnostik tidak tercampur logika pemutaran.
 */
object PlaybackErrorFormatter {

    private const val MAX_CAUSE_LENGTH = 140

    fun describe(
        errorCodeName: String,
        streamMeta: String?,
        causeDetail: String?,
    ): String = buildString {
        if (streamMeta != null) {
            append(streamMeta)
            append(' ')
        }
        append(errorCodeName)
        if (causeDetail != null) {
            append(": ")
            append(causeDetail)
        }
    }

    fun causeDetail(error: Throwable, maxLength: Int = MAX_CAUSE_LENGTH): String? {
        val deepestCause = generateSequence(error) { it.cause }.lastOrNull()
        val detail = deepestCause?.let { cause ->
            val message = cause.message?.trim()?.takeIf { it.isNotEmpty() }
            message ?: buildString {
                append(cause.javaClass.simpleName)
                cause.stackTrace.firstOrNull()?.let { frame ->
                    append(" @ ")
                    append(frame.className.substringAfterLast('.'))
                    append('.')
                    append(frame.methodName)
                    append(':')
                    append(frame.lineNumber)
                }
            }
        }
        return detail?.take(maxLength)
    }
}
