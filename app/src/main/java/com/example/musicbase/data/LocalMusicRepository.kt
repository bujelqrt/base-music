package com.example.musicbase.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.musicbase.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalMusicRepository(
    private val context: Context,
) : MusicRepository {

    override suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val unknownTitle = context.getString(R.string.unknown_title)
        val unknownArtist = context.getString(R.string.unknown_artist)
        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} = 1"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val tracks = mutableListOf<Track>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val rawTitle = cursor.getString(titleCol)?.trim()
                val rawArtist = cursor.getString(artistCol)?.trim()
                val rawAlbum = cursor.getString(albumCol)?.trim()
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)

                val title = if (rawTitle.isNullOrEmpty()) unknownTitle else rawTitle
                val artist = if (rawArtist.isNullOrEmpty() || rawArtist == MediaStore.UNKNOWN_STRING) {
                    unknownArtist
                } else {
                    rawArtist
                }
                val album = if (rawAlbum.isNullOrEmpty() || rawAlbum == MediaStore.UNKNOWN_STRING) {
                    ""
                } else {
                    rawAlbum
                }

                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val artworkUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(albumArtBaseUri, albumId)
                } else {
                    null
                }

                tracks += Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    uri = uri,
                    artworkUri = artworkUri,
                )
            }
        }
        tracks
    }
}
