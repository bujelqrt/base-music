package com.example.musicbase.player

import android.content.Context
import com.example.musicbase.R
import com.example.musicbase.data.platform.SpotifyCatalog
import com.example.musicbase.data.youtube.HomeFeedCacheStore
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicClient
import com.example.musicbase.data.youtube.YouTubeMusicParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Beranda, saran pencarian, katalog YouTube, dan katalog Spotify.
 * Semua job debounce dan cache beranda dikelola di sini.
 */
class SearchController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    initialHomeCache: List<YouTubeHomeSection>,
    private val youTubeMusicClient: YouTubeMusicClient,
    private val platformCatalog: SpotifyCatalog,
    private val homeFeedCacheStore: HomeFeedCacheStore,
    private val appContext: Context,
    private val onPlayDirect: (String) -> Unit,
) {

    private var defaultHomeCache = initialHomeCache
    private var hasRefreshedHomeFromNetwork = false
    private var homeFeedJob: Job? = null
    private var searchSuggestJob: Job? = null
    private var searchCatalogJob: Job? = null
    private var spotifySearchJob: Job? = null

    fun loadHomeFeed(forceRefresh: Boolean = false) {
        val current = state.value
        if (!forceRefresh && hasRefreshedHomeFromNetwork && defaultHomeCache.isNotEmpty() && current.selectedMoodId == "all") {
            state.update {
                it.copy(
                    homeSections = defaultHomeCache,
                    isLoadingHome = false,
                    homeErrorMessage = null,
                )
            }
            return
        }
        if (current.isLoadingHome && !forceRefresh) return

        val showSpinner = current.homeSections.isEmpty()
        homeFeedJob?.cancel()
        homeFeedJob = scope.launch {
            state.update {
                it.copy(
                    selectedMoodId = "all",
                    isLoadingHome = showSpinner,
                    homeErrorMessage = null,
                )
            }
            try {
                val sections = youTubeMusicClient.loadHomeSections()
                defaultHomeCache = sections
                hasRefreshedHomeFromNetwork = true
                homeFeedCacheStore.save(sections)
                if (state.value.selectedMoodId == "all") {
                    state.update {
                        it.copy(
                            homeSections = sections,
                            isLoadingHome = false,
                            homeErrorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update {
                    it.copy(
                        isLoadingHome = false,
                        homeErrorMessage = if (it.homeSections.isEmpty()) {
                            appContext.getString(R.string.home_error_load)
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun selectMood(moodId: String, moodTitle: String, query: String?) {
        val isToggleOff = moodId != "all" && state.value.selectedMoodId == moodId
        if (moodId == "all" || query == null || isToggleOff) {
            homeFeedJob?.cancel()
            state.update {
                it.copy(
                    selectedMoodId = "all",
                    homeSections = defaultHomeCache,
                    isLoadingHome = false,
                    homeErrorMessage = null,
                )
            }
            if (!hasRefreshedHomeFromNetwork) {
                loadHomeFeed(forceRefresh = false)
            }
            return
        }

        homeFeedJob?.cancel()
        homeFeedJob = scope.launch {
            state.update {
                it.copy(
                    selectedMoodId = moodId,
                    isLoadingHome = true,
                    homeErrorMessage = null,
                )
            }
            try {
                val items = youTubeMusicClient.searchTracks(
                    query = query,
                    limit = 14,
                    shortSongsOnly = true,
                )
                val sections = if (items.isNotEmpty()) {
                    listOf(YouTubeHomeSection(id = moodId, title = moodTitle, items = items))
                } else {
                    emptyList()
                }
                state.update {
                    it.copy(
                        homeSections = sections,
                        isLoadingHome = false,
                        homeErrorMessage = if (sections.isEmpty()) {
                            appContext.getString(R.string.search_empty_results)
                        } else {
                            null
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update {
                    it.copy(
                        isLoadingHome = false,
                        homeErrorMessage = appContext.getString(R.string.home_error_load),
                    )
                }
            }
        }
    }

    fun onSearchQueryTyping(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }
        if (YouTubeMusicParser.extractVideoId(trimmed) != null) {
            searchSuggestJob?.cancel()
            searchCatalogJob?.cancel()
            spotifySearchJob?.cancel()
            state.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    isSearchingCatalog = false,
                    isSearchingSpotify = false,
                    spotifyResults = emptyList(),
                )
            }
            return
        }

        if (trimmed.length >= MIN_SPOTIFY_QUERY_LENGTH) {
            startSpotifySearch(trimmed, limit = 8)
        }

        searchSuggestJob?.cancel()
        searchSuggestJob = scope.launch {
            delay(SEARCH_SUGGEST_DEBOUNCE_MS)
            val suggestions = youTubeMusicClient.fetchSearchSuggestions(trimmed, limit = 5)
            state.update { it.copy(searchSuggestions = suggestions) }
        }

        searchCatalogJob?.cancel()
        searchCatalogJob = scope.launch {
            delay(CATALOG_SEARCH_DEBOUNCE_MS)
            state.update {
                it.copy(
                    isSearchingCatalog = true,
                    hasSearchedCatalog = true,
                    onlineErrorMessage = null,
                )
            }
            try {
                val results = youTubeMusicClient.searchTracks(
                    query = trimmed,
                    limit = 10,
                    shortSongsOnly = false,
                )
                state.update {
                    it.copy(
                        searchResults = results,
                        isSearchingCatalog = false,
                        onlineErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update { it.copy(isSearchingCatalog = false) }
            }
        }
    }

    fun searchCatalog(queryOrUrl: String) {
        val trimmed = queryOrUrl.trim()
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }

        searchSuggestJob?.cancel()
        if (YouTubeMusicParser.extractVideoId(trimmed) != null) {
            state.update { it.copy(searchSuggestions = emptyList()) }
            onPlayDirect(trimmed)
            return
        }

        if (trimmed.length >= MIN_SPOTIFY_QUERY_LENGTH) {
            startSpotifySearch(trimmed, limit = 10)
        }

        searchCatalogJob?.cancel()
        searchCatalogJob = scope.launch {
            state.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    isSearchingCatalog = true,
                    hasSearchedCatalog = true,
                    onlineErrorMessage = null,
                )
            }
            try {
                val results = youTubeMusicClient.searchTracks(
                    query = trimmed,
                    limit = 15,
                    shortSongsOnly = false,
                )
                state.update {
                    it.copy(
                        searchResults = results,
                        isSearchingCatalog = false,
                        onlineErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        isSearchingCatalog = false,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.youtube_error_generic),
                    )
                }
            }
        }
    }

    fun clearSearch() {
        searchSuggestJob?.cancel()
        searchCatalogJob?.cancel()
        spotifySearchJob?.cancel()
        state.update {
            it.copy(
                searchSuggestions = emptyList(),
                searchResults = emptyList(),
                spotifyResults = emptyList(),
                isSearchingSpotify = false,
                spotifyErrorMessage = null,
                isSearchingCatalog = false,
                hasSearchedCatalog = false,
                onlineErrorMessage = null,
            )
        }
    }

    fun cancel() {
        homeFeedJob?.cancel()
        searchSuggestJob?.cancel()
        searchCatalogJob?.cancel()
        spotifySearchJob?.cancel()
        homeFeedJob = null
        searchSuggestJob = null
        searchCatalogJob = null
        spotifySearchJob = null
    }

    private fun startSpotifySearch(query: String, limit: Int) {
        spotifySearchJob?.cancel()
        spotifySearchJob = scope.launch {
            delay(SPOTIFY_SEARCH_DEBOUNCE_MS)
            state.update { it.copy(isSearchingSpotify = true, spotifyErrorMessage = null) }
            try {
                val results = platformCatalog.search(query, limit)
                state.update {
                    it.copy(
                        spotifyResults = results,
                        isSearchingSpotify = false,
                        spotifyErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        spotifyResults = emptyList(),
                        isSearchingSpotify = false,
                        spotifyErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() },
                    )
                }
            }
        }
    }

    private companion object {
        const val MIN_SPOTIFY_QUERY_LENGTH = 2
        const val SPOTIFY_SEARCH_DEBOUNCE_MS = 650L
        const val SEARCH_SUGGEST_DEBOUNCE_MS = 170L
        const val CATALOG_SEARCH_DEBOUNCE_MS = 320L
    }
}
