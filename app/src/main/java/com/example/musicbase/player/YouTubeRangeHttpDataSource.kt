package com.example.musicbase.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.example.musicbase.data.youtube.YouTubeRangeUtils
import com.example.musicbase.data.youtube.YouTubeStreamHeaderRegistry
import com.example.musicbase.data.youtube.YouTubeStreamRequestConfig
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Media3 DataSource that fetches remote audio streams in bounded 512 KB range chunks.
 *
 * YouTube's googlevideo CDN rejects or throttles open-ended GET / `Range: bytes=0-` requests
 * with HTTP 403, whereas bounded chunks (`Range: bytes=start-end` or `&range=start-end`)
 * stream reliably with instant seeking.
 */
@OptIn(UnstableApi::class)
class YouTubeRangeHttpDataSource(
    private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE_BYTES,
    private val connectTimeoutMs: Int = DEFAULT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_TIMEOUT_MS,
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory : DataSource.Factory {
        override fun createDataSource(): DataSource = YouTubeRangeHttpDataSource()
    }

    private var activeUri: Uri? = null
    private var resolvedBaseUrl: String = ""
    private var activeConfig: YouTubeStreamRequestConfig? = null
    private var currentConnection: HttpURLConnection? = null
    private var currentStream: InputStream? = null

    private var currentPosition: Long = 0L
    private var requestedRemaining: Long = C.LENGTH_UNSET.toLong()
    private var totalLength: Long = C.LENGTH_UNSET.toLong()
    private var isSingleFullResponse: Boolean = false
    private var isOpened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        activeUri = dataSpec.uri
        val rawUrl = dataSpec.uri.toString()
        val config = YouTubeStreamHeaderRegistry.configFor(rawUrl)
        activeConfig = config
        resolvedBaseUrl = rawUrl
        currentPosition = dataSpec.position
        requestedRemaining = dataSpec.length
        totalLength = if (config.contentLengthBytes > 0L) config.contentLengthBytes else C.LENGTH_UNSET.toLong()
        isSingleFullResponse = false

        transferInitializing(dataSpec)

        if (totalLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalLength) {
            isOpened = true
            transferStarted(dataSpec)
            return 0L
        }

        val openedFirstChunk = openNextChunk(isFirstChunk = true)
        isOpened = true
        transferStarted(dataSpec)

        if (!openedFirstChunk) {
            return 0L
        }

        return when {
            requestedRemaining != C.LENGTH_UNSET.toLong() -> requestedRemaining
            totalLength != C.LENGTH_UNSET.toLong() -> (totalLength - currentPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (requestedRemaining == 0L) return C.RESULT_END_OF_INPUT

        while (true) {
            val stream = currentStream
            if (stream == null) {
                if (isSingleFullResponse) return C.RESULT_END_OF_INPUT
                if (totalLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalLength) {
                    return C.RESULT_END_OF_INPUT
                }
                if (!openNextChunk(isFirstChunk = false)) {
                    // Potongan gagal dimuat padahal lagu belum habis: laporkan sebagai error
                    // supaya ExoPlayer mengulang atau memicu pemulihan tautan. Sebelumnya
                    // kondisi ini dianggap akhir lagu, jadi musik berhenti diam-diam di tengah.
                    val moreDataExpected = requestedRemaining != 0L &&
                        totalLength != C.LENGTH_UNSET.toLong() &&
                        currentPosition < totalLength
                    if (!moreDataExpected) {
                        return C.RESULT_END_OF_INPUT
                    }
                    throw IOException("Gagal memuat potongan stream di byte $currentPosition")
                }
                continue
            }

            val bytesToRead = if (requestedRemaining != C.LENGTH_UNSET.toLong()) {
                minOf(length.toLong(), requestedRemaining).toInt()
            } else {
                length
            }
            if (bytesToRead <= 0) return C.RESULT_END_OF_INPUT

            val readCount = try {
                stream.read(buffer, offset, bytesToRead)
            } catch (e: IOException) {
                closeCurrentChunk()
                throw e
            }

            if (readCount == -1) {
                closeCurrentChunk()
                if (isSingleFullResponse) {
                    return C.RESULT_END_OF_INPUT
                }
                continue
            }

            currentPosition += readCount
            if (requestedRemaining != C.LENGTH_UNSET.toLong()) {
                requestedRemaining -= readCount
            }
            bytesTransferred(readCount)
            return readCount
        }
    }

    override fun getUri(): Uri? = activeUri

    override fun close() {
        closeCurrentChunk()
        activeUri = null
        activeConfig = null
        resolvedBaseUrl = ""
        if (isOpened) {
            isOpened = false
            transferEnded()
        }
    }

    private fun openNextChunk(isFirstChunk: Boolean): Boolean {
        closeCurrentChunk()
        val config = activeConfig ?: return false
        val knownTotal = totalLength.takeIf { it > 0L }
        val range = YouTubeRangeUtils.computeChunkRange(
            position = currentPosition,
            requestedRemaining = requestedRemaining,
            totalLength = knownTotal,
            chunkSizeBytes = chunkSizeBytes,
        ) ?: return false

        val (start, end) = range

        // Beberapa URL googlevideo menolak satu mode range tertentu (403). Coba mode
        // utama, lalu mode alternatif, terakhir tanpa Range sebelum menyerah.
        val rangeModes = buildList {
            add(config.useQueryRange)
            add(!config.useQueryRange)
            add(null)
        }.distinct()

        var chosenConnection: HttpURLConnection? = null
        var lastCode = 0
        var usedQueryRange = config.useQueryRange
        for (mode in rangeModes) {
            val requestUrl = if (mode == true) {
                YouTubeRangeUtils.appendQueryRange(resolvedBaseUrl, start, end)
            } else {
                resolvedBaseUrl
            }
            val candidate = openWithRedirects(
                initialUrl = requestUrl,
                config = config,
                rangeHeader = if (mode == false) "bytes=$start-$end" else null,
            )
            val candidateCode = candidate.responseCode
            if (candidateCode in 200..299 || candidateCode == 416) {
                chosenConnection = candidate
                lastCode = candidateCode
                usedQueryRange = mode == true
                break
            }
            candidate.disconnect()
            lastCode = candidateCode
        }

        val connection = chosenConnection ?: run {
            val mode = if (config.useQueryRange) "qrange" else "hrange"
            throw IOException("HTTP $lastCode [${config.clientTag}/$mode]")
        }

        val responseCode = lastCode
        if (responseCode == 416) {
            val parsedTotal = YouTubeRangeUtils.parseContentRangeTotalLength(connection.getHeaderField("Content-Range"))
            if (parsedTotal != null) {
                totalLength = parsedTotal
            }
            connection.disconnect()
            if (isFirstChunk && currentPosition > 0L && totalLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalLength) {
                return false
            }
            return false
        }

        if (responseCode !in 200..299) {
            connection.disconnect()
            val mode = if (config.useQueryRange) "qrange" else "hrange"
            throw IOException("HTTP $responseCode [${config.clientTag}/$mode]")
        }

        if (usedQueryRange && responseCode == 200) {
            // Query-range responses return 200 OK with only the requested slice.
            if (totalLength == C.LENGTH_UNSET.toLong()) {
                val contentRangeTotal = YouTubeRangeUtils.parseContentRangeTotalLength(
                    connection.getHeaderField("Content-Range"),
                )
                if (contentRangeTotal != null) {
                    totalLength = contentRangeTotal
                }
            }
            val sliceLength = connection.contentLengthLong
            if (sliceLength == 0L) {
                connection.disconnect()
                return false
            }
        } else if (responseCode == 206) {
            val contentRangeTotal = YouTubeRangeUtils.parseContentRangeTotalLength(
                connection.getHeaderField("Content-Range"),
            )
            if (contentRangeTotal != null) {
                totalLength = contentRangeTotal
            }
        } else if (responseCode == 200) {
            // Server ignored Range and returned the full body from offset 0.
            isSingleFullResponse = true
            val contentLen = connection.contentLengthLong
            if (contentLen > 0L) {
                totalLength = contentLen
            }
            val input = connection.inputStream
            if (currentPosition > 0L) {
                skipFully(input, currentPosition)
            }
            currentConnection = connection
            currentStream = input
            return true
        }

        currentConnection = connection
        currentStream = connection.inputStream
        return true
    }

    private fun openWithRedirects(
        initialUrl: String,
        config: YouTubeStreamRequestConfig,
        rangeHeader: String?,
    ): HttpURLConnection {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("Accept-Encoding", "identity")
                config.headers.forEach { (key, value) ->
                    setRequestProperty(key, value)
                }
                if (rangeHeader != null) {
                    setRequestProperty("Range", rangeHeader)
                }
            }

            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || hop == MAX_REDIRECTS) {
                    throw IOException("HTTP $code redirect invalid [${config.clientTag}]")
                }
                val nextUrl = URL(URL(currentUrl), location).toString()
                currentUrl = nextUrl
                if (!config.useQueryRange) {
                    resolvedBaseUrl = nextUrl
                }
                continue
            }
            return conn
        }
        throw IOException("Terlalu banyak redirect [${config.clientTag}]")
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val skipBuf = ByteArray(4096)
        while (remaining > 0L) {
            val skipped = input.read(skipBuf, 0, minOf(skipBuf.size.toLong(), remaining).toInt())
            if (skipped == -1) {
                throw EOFException("EOF sebelum offset $bytesToSkip")
            }
            remaining -= skipped
        }
    }

    private fun closeCurrentChunk() {
        try {
            currentStream?.close()
        } catch (_: Exception) {
        }
        currentStream = null
        try {
            currentConnection?.disconnect()
        } catch (_: Exception) {
        }
        currentConnection = null
    }

    companion object {
        private const val DEFAULT_CHUNK_SIZE_BYTES = 512L * 1024L
        private const val DEFAULT_TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
