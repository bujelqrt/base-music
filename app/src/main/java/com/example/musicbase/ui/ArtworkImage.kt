package com.example.musicbase.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musicbase.R
import com.example.musicbase.data.youtube.YouTubeMusicClient
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object ArtworkBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val colorCache = LruCache<String, Int>(64)

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }

    fun getColor(key: String): Int? = colorCache.get(key)

    fun putColor(key: String, argb: Int) {
        colorCache.put(key, argb)
    }
}

@Composable
fun rememberArtworkDominantColor(
    uri: Uri?,
    fallback: Color = Color(0xFF2B2420),
): Color {
    val context = LocalContext.current
    val uriKey = uri?.toString()?.takeIf { it.isNotBlank() }

    val extractedColor by produceState(
        initialValue = uriKey?.let { ArtworkBitmapCache.getColor(it)?.let(::Color) } ?: fallback,
        key1 = uriKey,
    ) {
        if (uri == null || uriKey == null) {
            value = fallback
            return@produceState
        }
        ArtworkBitmapCache.getColor(uriKey)?.let {
            value = Color(it)
            return@produceState
        }
        val bitmap = ArtworkBitmapCache.get(uriKey)
            ?: loadBitmapSafe(context.applicationContext, listOf(uri), uriKey)
        if (bitmap != null) {
            val argb = withContext(Dispatchers.Default) { extractAtmosphericArgb(bitmap) }
            ArtworkBitmapCache.putColor(uriKey, argb)
            value = Color(argb)
        } else {
            value = fallback
        }
    }

    return extractedColor
}

private fun extractAtmosphericArgb(bitmap: Bitmap): Int {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return 0xFF2B2420.toInt()

    val stepX = (width / 16).coerceAtLeast(1)
    val stepY = (height / 16).coerceAtLeast(1)

    var rSum = 0.0
    var gSum = 0.0
    var bSum = 0.0
    var weightSum = 0.0
    val hsv = FloatArray(3)

    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val pixel = bitmap.getPixel(x, y)
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val bri = hsv[2]
            if (bri in 0.12f..0.92f) {
                val weight = 0.35 + sat.toDouble() * 1.65
                rSum += r * weight
                gSum += g * weight
                bSum += b * weight
                weightSum += weight
            }
            x += stepX
        }
        y += stepY
    }

    if (weightSum <= 0.0) return 0xFF2B2420.toInt()

    val avgR = (rSum / weightSum).toInt().coerceIn(0, 255)
    val avgG = (gSum / weightSum).toInt().coerceIn(0, 255)
    val avgB = (bSum / weightSum).toInt().coerceIn(0, 255)

    // Keep rich atmospheric saturation while capping luminance for crisp white lyrics contrast
    android.graphics.Color.RGBToHSV(avgR, avgG, avgB, hsv)
    hsv[1] = hsv[1].coerceIn(0.18f, 0.72f)
    hsv[2] = hsv[2].coerceIn(0.24f, 0.44f)
    return android.graphics.Color.HSVToColor(hsv)
}

private val YOUTUBE_THUMB_HOST_REGEX = Regex(
    """^https?://(?:i\d*\.ytimg\.com|img\.youtube\.com)/(?:vi|vi_webp)/([A-Za-z0-9_-]{11})/""",
)

fun youTubeMaxResArtworkUri(uri: Uri?): Uri? {
    val raw = uri?.toString()?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val match = YOUTUBE_THUMB_HOST_REGEX.find(raw) ?: return null
    return Uri.parse("https://i.ytimg.com/vi/${match.groupValues[1]}/maxresdefault.jpg")
}

@Composable
fun ArtworkImage(
    uri: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    placeholderIconSize: Dp = 24.dp,
    contentScale: ContentScale = ContentScale.Crop,
    maxDimensionPx: Int = 512,
    fallbackUri: Uri? = null,
) {
    val context = LocalContext.current
    val uriKey = uri?.toString()?.takeIf { it.isNotBlank() }
    val fallbackKey = fallbackUri?.toString()?.takeIf { it.isNotBlank() && it != uriKey }

    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = (
            uriKey?.let { ArtworkBitmapCache.get(it) }
                ?: fallbackKey?.let { ArtworkBitmapCache.get(it) }
            )?.asImageBitmap(),
        key1 = uriKey,
        key2 = maxDimensionPx,
        key3 = fallbackKey,
    ) {
        if (uri == null || uriKey == null) {
            value = null
            return@produceState
        }
        val cached = ArtworkBitmapCache.get(uriKey)
            ?: fallbackKey?.let { ArtworkBitmapCache.get(it) }
        if (cached != null && maxOf(cached.width, cached.height) >= minOf(maxDimensionPx, 512)) {
            value = cached.asImageBitmap()
            return@produceState
        }
        val candidates = listOfNotNull(uri, fallbackUri).distinctBy { it.toString() }
        val loaded = loadBitmapSafe(context.applicationContext, candidates, uriKey, maxDimensionPx)
        value = loaded?.asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        val bitmap = imageBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(placeholderIconSize),
                )
            }
        }
    }
}

private suspend fun loadBitmapSafe(
    context: Context,
    uris: List<Uri>,
    cacheKey: String,
    maxDimensionPx: Int = 512,
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        for (uri in uris) {
            val bytes = when (uri.scheme?.lowercase()) {
                "https", "http" -> downloadImageBytes(uri.toString())
                "content", "file" -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                else -> null
            } ?: continue

            val decoded = decodeSampledBitmap(bytes, maxDimensionPx = maxDimensionPx) ?: continue
            ArtworkBitmapCache.put(cacheKey, decoded)
            return@withContext decoded
        }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun downloadImageBytes(url: String): ByteArray? {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 10_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", YouTubeMusicClient.USER_AGENT)
    }
    return try {
        if (conn.responseCode !in 200..299) return null
        conn.inputStream.use { it.readBytes() }
    } finally {
        conn.disconnect()
    }
}

private fun decodeSampledBitmap(bytes: ByteArray, maxDimensionPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (
        (bounds.outWidth / sampleSize) > maxDimensionPx * 2 ||
        (bounds.outHeight / sampleSize) > maxDimensionPx * 2
    ) {
        sampleSize *= 2
    }

    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
}
