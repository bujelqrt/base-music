package com.example.musicbase.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Custom Media3 BitmapLoader that trims YouTube 4:3 black letterbox bars and center-crops
 * album thumbnails into crisp 1:1 square bitmaps for the Android media notification & lockscreen.
 */
@OptIn(UnstableApi::class)
class SquareArtworkBitmapLoader : BitmapLoader {

    private val executor: ListeningExecutorService =
        MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    private val cache = LruCache<String, Bitmap>(8)

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return executor.submit<Bitmap> {
            val raw = BitmapFactory.decodeByteArray(data, 0, data.size)
                ?: throw IOException("Gagal mendekode bitmap sampul")
            toSquareArtwork(raw)
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val key = uri.toString()
        cache.get(key)?.takeIf { !it.isRecycled }?.let { cached ->
            return executor.submit<Bitmap> { cached }
        }
        return executor.submit<Bitmap> {
            cache.get(key)?.takeIf { !it.isRecycled }?.let { return@submit it }
            val conn = (URL(key).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) {
                    throw IOException("HTTP ${conn.responseCode} saat memuat sampul")
                }
                val bytes = conn.inputStream.use { it.readBytes() }
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IOException("Sampul tidak valid: $key")
                val squared = toSquareArtwork(raw)
                cache.put(key, squared)
                squared
            } finally {
                conn.disconnect()
            }
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }

    private fun toSquareArtwork(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source

        // Detect YouTube 4:3 hqdefault letterbox bars (black bands ~12.5% top & bottom)
        var topInset = 0
        var bottomInset = 0
        val ratio = w.toFloat() / h.toFloat()
        if (ratio in 1.25f..1.42f && h >= 120) {
            val stripH = (h * 0.11f).toInt().coerceAtLeast(1)
            if (isBandNearlyBlack(source, 0, stripH) && isBandNearlyBlack(source, h - stripH, h)) {
                val trim = (h * 0.125f).toInt()
                topInset = trim
                bottomInset = trim
            }
        }

        val usableH = (h - topInset - bottomInset).coerceAtLeast(1)
        val side = minOf(w, usableH)
        val startX = ((w - side) / 2).coerceAtLeast(0)
        val startY = (topInset + (usableH - side) / 2).coerceAtLeast(0)

        val cropped = Bitmap.createBitmap(source, startX, startY, side, side)
        if (cropped !== source) {
            source.recycle()
        }
        return if (side > TARGET_SIZE_PX) {
            val scaled = Bitmap.createScaledBitmap(cropped, TARGET_SIZE_PX, TARGET_SIZE_PX, true)
            if (scaled !== cropped) cropped.recycle()
            scaled
        } else {
            cropped
        }
    }

    private fun isBandNearlyBlack(bitmap: Bitmap, yStart: Int, yEnd: Int): Boolean {
        val sampleY = ((yStart + yEnd) / 2).coerceIn(0, bitmap.height - 1)
        val samples = 7
        var darkCount = 0
        for (i in 1..samples) {
            val x = ((bitmap.width * i) / (samples + 1)).coerceIn(0, bitmap.width - 1)
            val pixel = bitmap.getPixel(x, sampleY)
            val lum = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
            if (lum < 22) darkCount++
        }
        return darkCount >= 6
    }

    companion object {
        private const val TARGET_SIZE_PX = 512
    }
}
