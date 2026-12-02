package com.example.musicbase.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.musicbase.data.youtube.YouTubeMusicClient
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders a 1080x1350 Spotify-style aesthetic lyrics card PNG and launches Android's Share sheet
 * via FileProvider (zero external storage permissions required).
 */
object LyricsCardSharer {

    suspend fun shareLyricsCard(
        context: Context,
        title: String,
        artist: String,
        artworkUri: Uri?,
        selectedLines: List<String>,
        dominantArgb: Int,
        deepArgb: Int,
    ): Boolean = withContext(Dispatchers.IO) {
        if (selectedLines.isEmpty()) return@withContext false
        try {
            val artworkBitmap = artworkUri?.let { loadArtworkBitmap(context, it) }
            val card = renderCardBitmap(
                title = title,
                artist = artist,
                artwork = artworkBitmap,
                lines = selectedLines.take(4),
                dominantArgb = dominantArgb,
                deepArgb = deepArgb,
            )
            artworkBitmap?.recycle()

            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            // Keep cache tidy by removing older shared PNGs
            dir.listFiles()?.forEach { old -> old.delete() }
            val outFile = File(dir, "buzzle_lyrics_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { stream ->
                card.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            card.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, "$title - $artist | Buzzle Music")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan Kartu Lirik").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun renderCardBitmap(
        title: String,
        artist: String,
        artwork: Bitmap?,
        lines: List<String>,
        dominantArgb: Int,
        deepArgb: Int,
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Rich atmospheric gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w * 0.25f,
                h.toFloat(),
                intArrayOf(dominantArgb, deepArgb, Color.parseColor("#0B0D12")),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Inner frosted card surface
        val cardRect = RectF(72f, 88f, w - 72f, h - 88f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
        }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.argb(64, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, 52f, 52f, cardFill)
        canvas.drawRoundRect(cardRect, 52f, 52f, cardStroke)

        // Header: rounded album cover + song title + artist
        val artRect = RectF(132f, 152f, 276f, 296f)
        if (artwork != null) {
            canvas.save()
            val clipPath = Path().apply { addRoundRect(artRect, 26f, 26f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            val side = minOf(artwork.width, artwork.height)
            val sx = (artwork.width - side) / 2
            val sy = (artwork.height - side) / 2
            val cropped = Bitmap.createBitmap(artwork, sx, sy, side, side)
            canvas.drawBitmap(cropped, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            if (cropped !== artwork) cropped.recycle()
            canvas.restore()
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 255, 255, 255)
            }
            canvas.drawRoundRect(artRect, 26f, 26f, fallbackPaint)
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 255, 255, 255)
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val headerTextWidth = (w - 310 - 132).coerceAtLeast(200)
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, headerTextWidth)
            .setMaxLines(1)
            .build()
        val artistLayout = StaticLayout.Builder.obtain(artist, 0, artist.length, artistPaint, headerTextWidth)
            .setMaxLines(1)
            .build()

        canvas.save()
        canvas.translate(310f, 174f)
        titleLayout.draw(canvas)
        canvas.translate(0f, 60f)
        artistLayout.draw(canvas)
        canvas.restore()

        // Main Hero Lyrics
        val joinedLyrics = lines.joinToString("\n\n")
        val lyricSize = when {
            joinedLyrics.length > 170 -> 48f
            joinedLyrics.length > 110 -> 54f
            else -> 62f
        }
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = lyricSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val lyricWidth = w - 264
        val lyricLayout = StaticLayout.Builder.obtain(joinedLyrics, 0, joinedLyrics.length, lyricPaint, lyricWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.0f)
            .build()

        val lyricAreaTop = 360f
        val lyricAreaBottom = h - 240f
        val lyricY = (lyricAreaTop + ((lyricAreaBottom - lyricAreaTop - lyricLayout.height) / 2f))
            .coerceAtLeast(lyricAreaTop)

        canvas.save()
        canvas.translate(132f, lyricY)
        lyricLayout.draw(canvas)
        canvas.restore()

        // Footer branding pill
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 255, 255, 255)
            strokeWidth = 2f
        }
        canvas.drawLine(132f, h - 208f, w - 132f, h - 208f, dividerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Buzzle Music", 132f, h - 142f, brandPaint)

        return bmp
    }

    private fun loadArtworkBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val bytes = when (uri.scheme?.lowercase()) {
                "file", "content" -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                "http", "https" -> {
                    val conn = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8_000
                        readTimeout = 8_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", YouTubeMusicClient.USER_AGENT)
                    }
                    try {
                        if (conn.responseCode in 200..299) conn.inputStream.use { it.readBytes() } else null
                    } finally {
                        conn.disconnect()
                    }
                }
                else -> null
            } ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
