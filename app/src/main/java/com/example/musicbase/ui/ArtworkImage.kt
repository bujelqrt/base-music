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

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun ArtworkImage(
    uri: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    placeholderIconSize: Dp = 24.dp,
) {
    val context = LocalContext.current
    val uriKey = uri?.toString()?.takeIf { it.isNotBlank() }

    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = uriKey?.let { ArtworkBitmapCache.get(it)?.asImageBitmap() },
        key1 = uriKey,
    ) {
        if (uri == null || uriKey == null) {
            value = null
            return@produceState
        }
        val cached = ArtworkBitmapCache.get(uriKey)
        if (cached != null) {
            value = cached.asImageBitmap()
            return@produceState
        }
        val loaded = loadBitmapSafe(context.applicationContext, uri, uriKey)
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
                contentScale = ContentScale.Crop,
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
    uri: Uri,
    cacheKey: String,
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val bytes = when (uri.scheme?.lowercase()) {
            "https", "http" -> downloadImageBytes(cacheKey)
            "content", "file" -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            else -> null
        } ?: return@withContext null

        val decoded = decodeSampledBitmap(bytes, maxDimensionPx = 512) ?: return@withContext null
        ArtworkBitmapCache.put(cacheKey, decoded)
        decoded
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
