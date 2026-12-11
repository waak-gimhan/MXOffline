package com.mxoffline.player.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.data.MediaLibraryRepository
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.PlaylistSummary
import com.mxoffline.player.core.model.SeriesSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val searchQuery: String = "",
    val searchResults: List<MediaCardItem> = emptyList(),
    val continueWatching: List<MediaCardItem> = emptyList(),
    val recentlyAdded: List<MediaCardItem> = emptyList(),
    val recentlyPlayed: List<MediaCardItem> = emptyList(),
    val movies: List<MediaCardItem> = emptyList(),
    val series: List<SeriesSummary> = emptyList(),
    val favorites: List<MediaCardItem> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val isLibraryEmpty: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: MediaLibraryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    private val searchResultsFlow = searchQuery.flatMapLatest { query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) flowOf(emptyList()) else repository.searchMedia(trimmed)
    }

    private val dashboardCollectionsFlow = combine(
        repository.observeContinueWatching(),
        repository.observeRecentlyAdded(),
        repository.observeRecentlyPlayed(),
        repository.observeMovies(),
        repository.observeSeries(),
    ) { continueWatching, recentlyAdded, recentlyPlayed, movies, series ->
        DashboardPart(
            continueWatching = continueWatching,
            recentlyAdded = recentlyAdded,
            recentlyPlayed = recentlyPlayed,
            movies = movies,
            series = series,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        searchQuery,
        searchResultsFlow,
        dashboardCollectionsFlow,
        repository.observeFavorites(),
        repository.observePlaylists(),
        repository.observeTotalMediaCount(),
    ) { values ->
        val query = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val results = values[1] as List<MediaCardItem>
        val part = values[2] as DashboardPart
        @Suppress("UNCHECKED_CAST")
        val favorites = values[3] as List<MediaCardItem>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[4] as List<PlaylistSummary>
        val totalCount = values[5] as Int

        HomeUiState(
            searchQuery = query,
            searchResults = results,
            continueWatching = part.continueWatching,
            recentlyAdded = part.recentlyAdded,
            recentlyPlayed = part.recentlyPlayed,
            movies = part.movies.take(10),
            series = part.series.take(10),
            favorites = favorites,
            playlists = playlists,
            isLibraryEmpty = totalCount == 0,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleFavorite(mediaFileId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(mediaFileId)
        }
    }

    private data class DashboardPart(
        val continueWatching: List<MediaCardItem>,
        val recentlyAdded: List<MediaCardItem>,
        val recentlyPlayed: List<MediaCardItem>,
        val movies: List<MediaCardItem>,
        val series: List<SeriesSummary>,
    )
}
