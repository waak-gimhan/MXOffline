package com.mxoffline.player.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.PlaylistSummary
import com.mxoffline.player.core.model.SeriesSummary
import com.mxoffline.player.core.ui.components.EmptyStateCard
import com.mxoffline.player.core.ui.components.HorizontalMediaCard
import com.mxoffline.player.core.ui.components.MediaListRowCard
import com.mxoffline.player.core.ui.components.MxSearchBar
import com.mxoffline.player.core.ui.components.SectionHeader

@Composable
fun HomeScreen(
    onNavigateToLibrary: () -> Unit,
    onNavigateToMovies: () -> Unit,
    onNavigateToSeries: () -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    onOpenMedia: (MediaCardItem) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Text(
                    text = "MX Offline",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(12.dp))
                MxSearchBar(
                    query = state.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                )
            }
        }

        if (state.searchQuery.isNotBlank()) {
            item {
                SectionHeader(title = "Search Results (${state.searchResults.size})")
            }
            if (state.searchResults.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No matching media",
                        subtitle = "Try a different title or filename.",
                    )
                }
            } else {
                items(state.searchResults, key = { "search_${it.mediaFileId}" }) { item ->
                    MediaListRowCard(
                        item = item,
                        onClick = { onOpenMedia(item) },
                        onToggleFavorite = { viewModel.toggleFavorite(item.mediaFileId) },
                    )
                }
            }
            return@LazyColumn
        }

        if (state.isLibraryEmpty) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Your offline library is empty",
                    subtitle = "Select folders on your device to organize movies, TV series, and personal videos offline.",
                    actionLabel = "Go to Library",
                    onActionClick = onNavigateToLibrary,
                )
            }
        }

        if (state.continueWatching.isNotEmpty()) {
            item {
                MediaCarouselSection(
                    title = "Continue Watching",
                    items = state.continueWatching,
                    onOpenMedia = onOpenMedia,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }
        }

        if (state.recentlyAdded.isNotEmpty()) {
            item {
                MediaCarouselSection(
                    title = "Recently Added",
                    items = state.recentlyAdded,
                    onOpenMedia = onOpenMedia,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }
        }

        if (state.recentlyPlayed.isNotEmpty()) {
            item {
                MediaCarouselSection(
                    title = "Recently Played",
                    items = state.recentlyPlayed,
                    onOpenMedia = onOpenMedia,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }
        }

        if (state.movies.isNotEmpty()) {
            item {
                MediaCarouselSection(
                    title = "Movies",
                    items = state.movies,
                    actionLabel = "See all",
                    onActionClick = onNavigateToMovies,
                    onOpenMedia = onOpenMedia,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }
        }

        if (state.series.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "TV Series",
                        actionLabel = "See all",
                        onActionClick = onNavigateToSeries,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.series, key = { "series_${it.seriesId}" }) { series ->
                            SeriesSummaryPillCard(
                                series = series,
                                onClick = { onOpenSeriesDetail(series.seriesId) },
                            )
                        }
                    }
                }
            }
        }

        if (state.favorites.isNotEmpty()) {
            item {
                MediaCarouselSection(
                    title = "Favorites",
                    items = state.favorites,
                    onOpenMedia = onOpenMedia,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }
        }

        if (state.playlists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Personal Collections",
                        actionLabel = "Manage",
                        onActionClick = onNavigateToLibrary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.playlists, key = { "playlist_${it.playlistId}" }) { playlist ->
                            PlaylistCard(
                                playlist = playlist,
                                onClick = onNavigateToLibrary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCarouselSection(
    title: String,
    items: List<MediaCardItem>,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onOpenMedia: (MediaCardItem) -> Unit,
    onToggleFavorite: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = title,
            actionLabel = actionLabel,
            onActionClick = onActionClick,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { "${title}_${it.mediaFileId}" }) { item ->
                HorizontalMediaCard(
                    item = item,
                    onClick = { onOpenMedia(item) },
                    onToggleFavorite = { onToggleFavorite(item.mediaFileId) },
                )
            }
        }
    }
}

@Composable
private fun SeriesSummaryPillCard(
    series: SeriesSummary,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.Outlined.Tv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = series.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${series.seasonCount} Seasons • ${series.episodeCount} Episodes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${playlist.itemCount} videos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
