package com.mxoffline.player.feature.movies

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.data.MediaLibraryRepository
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.MovieSortOrder
import com.mxoffline.player.core.ui.components.EmptyStateCard
import com.mxoffline.player.core.ui.components.MediaListRowCard
import com.mxoffline.player.core.ui.components.MediaThumbnailBox
import com.mxoffline.player.core.ui.components.MxSearchBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MoviesUiState(
    val movies: List<MediaCardItem> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: MovieSortOrder = MovieSortOrder.RECENTLY_ADDED,
    val isGridView: Boolean = true,
)

@HiltViewModel
class MoviesViewModel @Inject constructor(
    private val repository: MediaLibraryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(MovieSortOrder.RECENTLY_ADDED)
    private val isGridView = MutableStateFlow(true)

    val uiState: StateFlow<MoviesUiState> = combine(
        repository.observeMovies(),
        searchQuery,
        sortOrder,
        isGridView,
    ) { movies, query, sort, grid ->
        val filtered = if (query.isBlank()) {
            movies
        } else {
            movies.filter { it.title.contains(query.trim(), ignoreCase = true) }
        }
        val sorted = when (sort) {
            MovieSortOrder.RECENTLY_ADDED -> filtered.sortedByDescending { it.dateAdded }
            MovieSortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            MovieSortOrder.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
        }
        MoviesUiState(
            movies = sorted,
            searchQuery = query,
            sortOrder = sort,
            isGridView = grid,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MoviesUiState(),
    )

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun onSortOrderChange(order: MovieSortOrder) {
        sortOrder.value = order
    }

    fun toggleLayout() {
        isGridView.value = !isGridView.value
    }

    fun toggleFavorite(mediaFileId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(mediaFileId)
        }
    }
}

@Composable
fun MoviesScreen(
    onNavigateToLibrary: () -> Unit,
    onOpenMedia: (MediaCardItem) -> Unit,
    viewModel: MoviesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Movies",
                style = MaterialTheme.typography.headlineMedium,
            )
            IconButton(onClick = viewModel::toggleLayout) {
                Icon(
                    imageVector = if (state.isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                    contentDescription = "Toggle grid or list view",
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        MxSearchBar(
            query = state.searchQuery,
            onQueryChange = viewModel::onSearchQueryChange,
            placeholder = "Filter movies...",
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MovieSortOrder.entries.forEach { order ->
                FilterChip(
                    selected = state.sortOrder == order,
                    onClick = { viewModel.onSortOrderChange(order) },
                    label = { Text(order.label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (state.movies.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.Movie,
                title = "No movies yet",
                subtitle = "Import a video folder in Library to automatically detect movies.",
                actionLabel = "Import in Library",
                onActionClick = onNavigateToLibrary,
            )
        } else if (state.isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.movies, key = { it.mediaFileId }) { movie ->
                    Card(
                        onClick = { onOpenMedia(movie) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column {
                            MediaThumbnailBox(
                                thumbnailPath = movie.thumbnailPath,
                                durationMs = movie.durationMs,
                                progressPercent = movie.progressPercent,
                                resolutionLabel = movie.resolutionLabel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!movie.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = movie.subtitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.movies, key = { it.mediaFileId }) { movie ->
                    MediaListRowCard(
                        item = movie,
                        onClick = { onOpenMedia(movie) },
                        onToggleFavorite = { viewModel.toggleFavorite(movie.mediaFileId) },
                    )
                }
            }
        }
    }
}
