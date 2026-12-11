package com.mxoffline.player.feature.series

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.data.MediaLibraryRepository
import com.mxoffline.player.core.model.EpisodeItem
import com.mxoffline.player.core.model.SeriesSummary
import com.mxoffline.player.core.ui.components.EmptyStateCard
import com.mxoffline.player.core.ui.components.MediaThumbnailBox
import com.mxoffline.player.core.ui.components.MxSearchBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SeriesUiState(
    val seriesList: List<SeriesSummary> = emptyList(),
    val searchQuery: String = "",
)

@HiltViewModel
class SeriesViewModel @Inject constructor(
    repository: MediaLibraryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<SeriesUiState> = combine(
        repository.observeSeries(),
        searchQuery,
    ) { series, query ->
        val filtered = if (query.isBlank()) {
            series
        } else {
            series.filter { it.title.contains(query.trim(), ignoreCase = true) }
        }
        SeriesUiState(seriesList = filtered, searchQuery = query)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SeriesUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }
}

data class SeriesDetailUiState(
    val seriesTitle: String = "",
    val seasons: List<Int> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
)

@HiltViewModel
class SeriesDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: MediaLibraryRepository,
) : ViewModel() {

    private val seriesId: Long = checkNotNull(savedStateHandle["seriesId"])

    val uiState: StateFlow<SeriesDetailUiState> = combine(
        repository.observeSeriesTitle(seriesId),
        repository.observeEpisodesForSeries(seriesId),
    ) { title, episodes ->
        SeriesDetailUiState(
            seriesTitle = title ?: "TV Series",
            seasons = episodes.map { it.seasonNumber }.distinct().sorted(),
            episodes = episodes,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SeriesDetailUiState(),
    )
}

@Composable
fun SeriesScreen(
    onNavigateToLibrary: () -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    viewModel: SeriesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "TV Series",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))
        MxSearchBar(
            query = state.searchQuery,
            onQueryChange = viewModel::onSearchQueryChange,
            placeholder = "Search TV series...",
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (state.seriesList.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.Tv,
                title = "No TV series detected",
                subtitle = "Import episode folders in Library to organize series by season and episode automatically.",
                actionLabel = "Open Library",
                onActionClick = onNavigateToLibrary,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.seriesList, key = { it.seriesId }) { series ->
                    Card(
                        onClick = { onOpenSeriesDetail(series.seriesId) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column {
                            MediaThumbnailBox(
                                thumbnailPath = series.posterPath,
                                durationMs = 0L,
                                progressPercent = 0f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = series.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${series.seasonCount} Seasons • ${series.episodeCount} Episodes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailScreen(
    onBack: () -> Unit,
    onPlayEpisode: (EpisodeItem) -> Unit,
    viewModel: SeriesDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedSeason by rememberSaveable { mutableIntStateOf(-1) }
    val activeSeason = if (selectedSeason in state.seasons) selectedSeason else state.seasons.firstOrNull()
    val visibleEpisodes = if (activeSeason == null) {
        emptyList()
    } else {
        state.episodes.filter { it.seasonNumber == activeSeason }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.seriesTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            if (state.seasons.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.seasons) { season ->
                        FilterChip(
                            selected = season == activeSeason,
                            onClick = { selectedSeason = season },
                            label = { Text("Season $season") },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (visibleEpisodes.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Tv,
                    title = "No episodes available",
                    subtitle = "Scan your folders in Library if files were moved or added.",
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(visibleEpisodes, key = { it.episodeId }) { episode ->
                        Card(
                            onClick = { onPlayEpisode(episode) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MediaThumbnailBox(
                                    thumbnailPath = episode.thumbnailPath,
                                    durationMs = episode.durationMs,
                                    progressPercent = episode.progressPercent,
                                    modifier = Modifier
                                        .width(124.dp)
                                        .aspectRatio(16f / 9f),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "E${episode.episodeNumber.toString().padStart(2, '0')} • ${episode.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!episode.description.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = episode.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (episode.isCompleted) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Watched",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
