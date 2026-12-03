package com.example.musicbase.data.platform

import com.example.musicbase.data.soundcloud.SoundCloudClient
import com.example.musicbase.data.soundcloud.SoundCloudException
import com.example.musicbase.data.soundcloud.SoundCloudResolvedAudio
import com.example.musicbase.data.soundcloud.SoundCloudSearchHit
import com.example.musicbase.data.spotify.SpotifyClient
import com.example.musicbase.data.spotify.SpotifyTrack
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Track hasil pencarian Spotify yang siap diputar lewat audio SoundCloud.
 */
data class PlatformTrack(
    val spotifyId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val spotifyUrl: String,
)

/**
 * Audio SoundCloud hasil pencocokan untuk satu track Spotify.
 */
data class PlatformAudio(
    val soundCloudId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUrl: String,
    val permalinkUrl: String,
    val streamUrl: String,
    val mimeType: String,
    val quality: String,
    val matchScore: Double,
    val isHls: Boolean = false,
)

/**
 * Pencocokan metadata Spotify ke kandidat SoundCloud.
 *
 * SoundCloud tidak punya ISRC, jadi pencocokan memakai kombinasi kemiripan judul,
 * nama artis, dan durasi, ditambah penalti untuk versi cover/remix yang tidak diminta.
 */
object TrackMatcher {

    private val FEAT_PAREN = Regex("""\((?:feat|ft|with|prod)\.?[^)]*\)""")
    private val FEAT_BRACKET = Regex("""\[(?:feat|ft)\.?[^\]]*]""")
    private val FEAT_TAIL = Regex("""\b(?:feat|ft)\.?\s+.*$""")
    private val DASH_VERSION = Regex(
        """\s*[-–—]\s*.*\b(?:remaster(?:ed)?|version|edit|live|acoustic|demo)\b.*$""",
    )
    private val OFFICIAL_NOISE = Regex("""\b(?:official|audio|video|lyrics?|visualizer|mv)\b""")
    private val NON_ALPHANUM = Regex("""[^a-z0-9]+""")
    private val STOPWORDS = setOf(
        "the", "a", "an", "and", "or", "of", "in", "on", "to", "my", "me", "you",
        "yang", "dan", "di", "ke", "lagu",
    )
    private val VERSION_WORDS = listOf(
        "cover", "remix", "sped", "slowed", "instrumental", "karaoke", "nightcore", "reverb",
    )

    fun normalize(text: String): String {
        val lowered = text.lowercase(Locale.US)
        return lowered
            .replace(FEAT_PAREN, " ")
            .replace(FEAT_BRACKET, " ")
            .replace(FEAT_TAIL, " ")
            .replace(DASH_VERSION, " ")
            .replace(OFFICIAL_NOISE, " ")
            .replace(NON_ALPHANUM, " ")
            .trim()
    }

    fun tokens(text: String): Set<String> = normalize(text)
        .split(' ')
        .filter { it.isNotBlank() && it !in STOPWORDS }
        .toSet()

    fun similarity(first: String, second: String): Double {
        val a = tokens(first)
        val b = tokens(second)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0

        val overlap = a.count { it in b }
        val dice = (2.0 * overlap) / (a.size + b.size).toDouble()
        val containment = overlap.toDouble() / minOf(a.size, b.size).toDouble()
        val exactContainment = if (normalize(first).contains(normalize(second)) ||
            normalize(second).contains(normalize(first))
        ) {
            0.9
        } else {
            0.0
        }
        return maxOf(dice, containment * 0.95, exactContainment)
    }

    fun score(target: SpotifyTrack, hit: SoundCloudSearchHit): Double {
        val titleScore = similarity(target.title, hit.title)
        val artistScore = artistSimilarity(target.artist, hit.artist)
        val durationScore = durationScore(target.durationMs, hit.durationMs)

        var score = titleScore * 0.58 + artistScore * 0.27 + durationScore * 0.15

        val targetText = normalize(target.title)
        val hitText = normalize(hit.title)
        val targetHasVersion = VERSION_WORDS.any { targetText.contains(it) }
        val hitHasVersion = VERSION_WORDS.any { hitText.contains(it) }
        if (!targetHasVersion && hitHasVersion) {
            score *= 0.70
        } else if (targetHasVersion && !hitHasVersion) {
            score *= 0.85
        }

        return score.coerceIn(0.0, 1.0)
    }

    fun pickBest(
        target: SpotifyTrack,
        hits: List<SoundCloudSearchHit>,
        threshold: Double = DEFAULT_THRESHOLD,
    ): SoundCloudSearchHit? {
        return hits
            .map { hit -> hit to score(target, hit) }
            .filter { (_, score) -> score >= threshold }
            .maxByOrNull { (_, score) -> score }
            ?.first
    }

    private fun artistSimilarity(targetArtist: String, hitArtist: String): Double {
        val primary = targetArtist
            .split(',', '&', '/')
            .firstOrNull()
            ?.substringBefore(" feat")
            ?.substringBefore(" Feat")
            ?.trim()
            .orEmpty()
        if (primary.isBlank()) return 0.5
        return similarity(primary, hitArtist).coerceAtLeast(similarity(targetArtist, hitArtist))
    }

    private fun durationScore(targetMs: Long, hitMs: Long): Double {
        if (targetMs <= 0L || hitMs <= 0L) return 0.5
        val diff = kotlin.math.abs(targetMs - hitMs)
        return when {
            diff <= 2_500L -> 1.0
            diff <= 5_000L -> 0.9
            diff <= 15_000L -> 0.6
            else -> (1.0 - (diff - 15_000L) / 60_000.0).coerceIn(0.0, 0.5)
        }
    }

    const val DEFAULT_THRESHOLD = 0.62
}

/**
 * Menjembatani katalog Spotify dengan audio SoundCloud, lengkap dengan cache
 * agar satu track tidak di-resolve berulang kali dalam sesi yang sama.
 */
class SpotifySoundCloudCatalog(
    private val spotifyClient: SpotifyClient = SpotifyClient(),
    private val soundCloudClient: SoundCloudClient = SoundCloudClient(),
) {
    private val audioBySpotifyId = ConcurrentHashMap<String, PlatformAudio>()
    private val audioBySoundCloudId = ConcurrentHashMap<Long, PlatformAudio>()
    private val resolvedAtMs = ConcurrentHashMap<String, Long>()

    suspend fun search(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<PlatformTrack> {
        return spotifyClient.searchTracks(query, limit).map { track ->
            PlatformTrack(
                spotifyId = track.id,
                title = track.title,
                artist = track.artist,
                durationMs = track.durationMs,
                thumbnailUrl = track.thumbnailUrl,
                spotifyUrl = track.url,
            )
        }
    }

    suspend fun resolveForPlayback(track: PlatformTrack): PlatformAudio {
        cachedSpotifyAudio(track.spotifyId)?.let { return it }

        val target = SpotifyTrack(
            id = track.spotifyId,
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
            thumbnailUrl = track.thumbnailUrl,
            url = track.spotifyUrl,
        )

        val queries = buildList {
            add("${track.artist} ${track.title}".trim())
            add(track.title.trim())
        }.filter { it.isNotBlank() }.distinct()

        var bestHit: SoundCloudSearchHit? = null
        var bestScore = 0.0
        for (query in queries) {
            val hits = runCatching { soundCloudClient.searchTracks(query, MATCH_SEARCH_LIMIT) }
                .getOrElse { error ->
                    throw SoundCloudException(
                        error.message?.takeIf(String::isNotBlank) ?: "Gagal mencari audio SoundCloud",
                        error,
                    )
                }
            for (hit in hits) {
                // policy SNIP = preview 30 detik; jangan dipakai untuk pemutaran penuh.
                if (hit.isPreview) continue
                val score = TrackMatcher.score(target, hit)
                if (score > bestScore) {
                    bestScore = score
                    bestHit = hit
                }
            }
            if (bestHit != null && bestScore >= TrackMatcher.DEFAULT_THRESHOLD) break
        }

        val hit = bestHit
            ?: throw SoundCloudException("Audio utuh SoundCloud untuk \"${track.title}\" tidak ditemukan")
        if (bestScore < TrackMatcher.DEFAULT_THRESHOLD) {
            throw SoundCloudException("Audio SoundCloud untuk \"${track.title}\" tidak cukup cocok")
        }

        val audio = resolveAndCache(hit, bestScore, track.spotifyId)
        return if (audio.artworkUrl.isBlank() && track.thumbnailUrl.isNotBlank()) {
            audio.copy(artworkUrl = track.thumbnailUrl)
        } else {
            audio
        }
    }

    suspend fun resolveSoundCloudAudio(soundCloudId: Long): PlatformAudio {
        cachedSoundCloudAudio(soundCloudId)?.let { return it }
        val resolved = soundCloudClient.resolveAudio(soundCloudId)
        return toPlatformAudio(resolved, matchScore = 1.0)
    }

    private fun cachedSpotifyAudio(spotifyId: String): PlatformAudio? {
        val cached = audioBySpotifyId[spotifyId] ?: return null
        val at = resolvedAtMs[spotifyId] ?: return null
        if (System.currentTimeMillis() - at > STREAM_CACHE_TTL_MS) {
            audioBySpotifyId.remove(spotifyId)
            resolvedAtMs.remove(spotifyId)
            return null
        }
        return cached
    }

    private fun cachedSoundCloudAudio(soundCloudId: Long): PlatformAudio? {
        val cacheKey = "sc:$soundCloudId"
        val cached = audioBySoundCloudId[soundCloudId] ?: return null
        val at = resolvedAtMs[cacheKey] ?: return null
        if (System.currentTimeMillis() - at > STREAM_CACHE_TTL_MS) {
            audioBySoundCloudId.remove(soundCloudId)
            resolvedAtMs.remove(cacheKey)
            return null
        }
        return cached
    }

    private suspend fun resolveAndCache(
        hit: SoundCloudSearchHit,
        score: Double,
        spotifyId: String,
    ): PlatformAudio {
        val resolved = soundCloudClient.resolveAudio(hit.trackId)
        val audio = toPlatformAudio(resolved, score)
        if (spotifyId.isNotBlank()) {
            audioBySpotifyId[spotifyId] = audio
            resolvedAtMs[spotifyId] = System.currentTimeMillis()
        }
        return audio
    }

    private fun toPlatformAudio(
        resolved: SoundCloudResolvedAudio,
        matchScore: Double,
    ): PlatformAudio {
        val audio = PlatformAudio(
            soundCloudId = resolved.trackId,
            title = resolved.title.ifBlank { "-" },
            artist = resolved.artist.ifBlank { "-" },
            durationMs = resolved.durationMs,
            artworkUrl = resolved.artworkUrl,
            permalinkUrl = resolved.permalinkUrl,
            streamUrl = resolved.streamUrl,
            mimeType = resolved.mimeType,
            quality = resolved.quality,
            matchScore = matchScore,
            isHls = resolved.isHls,
        )
        audioBySoundCloudId[resolved.trackId] = audio
        resolvedAtMs["sc:${resolved.trackId}"] = System.currentTimeMillis()
        return audio
    }

    companion object {
        private const val DEFAULT_SEARCH_LIMIT = 8
        private const val MATCH_SEARCH_LIMIT = 8
        private const val STREAM_CACHE_TTL_MS = 20 * 60 * 1000L
    }
}
