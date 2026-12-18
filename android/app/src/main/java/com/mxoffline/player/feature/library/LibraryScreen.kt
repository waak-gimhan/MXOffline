package com.mxoffline.player.feature.library

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.data.MediaLibraryRepository
import com.mxoffline.player.core.media.LibraryScanManager
import com.mxoffline.player.core.media.LibraryScanStatus
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.PlaylistSummary
import com.mxoffline.player.core.model.WatchedFolderItem
import com.mxoffline.player.core.ui.components.EmptyStateCard
import com.mxoffline.player.core.ui.components.MediaListRowCard
import com.mxoffline.player.core.ui.components.MxSearchBar
import com.mxoffline.player.core.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    EPISODES("Series"),
    MP4("MP4"),
    MKV("MKV"),
    OTHER("Other"),
}

data class LibraryUiState(
    val watchedFolders: List<WatchedFolderItem> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val mediaItems: List<MediaCardItem> = emptyList(),
    val unavailableCount: Int = 0,
    val totalMediaCount: Int = 0,
    val scanStatus: LibraryScanStatus = LibraryScanStatus(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MediaLibraryRepository,
    private val scanManager: LibraryScanManager,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow(LibraryFilter.ALL)

    private val mediaItemsFlow = searchQuery.flatMapLatest { q ->
        val trimmed = q.trim()
        if (trimmed.isEmpty()) repository.observeAllAvailableMedia() else repository.searchMedia(trimmed)
    }

    private val countsAndScanFlow = combine(
        repository.observeUnavailableCount(),
        repository.observeTotalMediaCount(),
        scanManager.observeScanStatus(),
    ) { unavailable, total, scan ->
        Triple(unavailable, total, scan)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeWatchedFolders(),
        repository.observePlaylists(),
        searchQuery,
        activeFilter,
        mediaItemsFlow,
        countsAndScanFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val folders = values[0] as List<WatchedFolderItem>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[1] as List<PlaylistSummary>
        val query = values[2] as String
        val filter = values[3] as LibraryFilter
        @Suppress("UNCHECKED_CAST")
        val items = values[4] as List<MediaCardItem>
        @Suppress("UNCHECKED_CAST")
        val countsAndScan = values[5] as Triple<Int, Int, LibraryScanStatus>

        val filteredItems = items.filter { item ->
            when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.MOVIES -> item.mediaType == MediaType.MOVIE
                LibraryFilter.EPISODES -> item.mediaType == MediaType.EPISODE
                LibraryFilter.MP4 -> item.subtitle.equals("MP4", ignoreCase = true)
                LibraryFilter.MKV -> item.subtitle.equals("MKV", ignoreCase = true)
                LibraryFilter.OTHER -> item.mediaType == MediaType.OTHER
            }
        }

        LibraryUiState(
            watchedFolders = folders,
            playlists = playlists,
            searchQuery = query,
            activeFilter = filter,
            mediaItems = filteredItems,
            unavailableCount = countsAndScan.first,
            totalMediaCount = countsAndScan.second,
            scanStatus = countsAndScan.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterChange(filter: LibraryFilter) {
        activeFilter.value = filter
    }

    fun registerFolder(treeUri: Uri, displayName: String) {
        viewModelScope.launch {
            repository.addWatchedFolder(treeUri.toString(), displayName)
            scanManager.enqueueFolderScan(treeUri.toString())
        }
    }

    fun rescanAllFolders() {
        scanManager.enqueueFullScan()
    }

    fun rescanFolder(treeUri: String) {
        scanManager.enqueueFolderScan(treeUri)
    }

    fun importSingleVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            scanManager.importSingleVideos(uris)
        }
    }

    fun removeFolder(treeUri: String) {
        viewModelScope.launch {
            repository.removeWatchedFolder(treeUri)
        }
    }

    fun createPlaylist(name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name, description)
        }
    }

    fun addMediaToPlaylist(playlistId: Long, mediaFileId: Long) {
        viewModelScope.launch {
            repository.addMediaToPlaylist(playlistId, mediaFileId)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun cleanUnavailableFiles() {
        viewModelScope.launch {
            repository.removeUnavailableFiles()
        }
    }

    fun toggleFavorite(mediaFileId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(mediaFileId)
        }
    }
}

@Composable
fun LibraryScreen(
    onOpenMedia: (MediaCardItem) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var mediaForPlaylistPicker by remember { mutableStateOf<MediaCardItem?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Selected Folder" }
                ?: "Selected Folder"
            viewModel.registerFolder(uri, label)
        }
    }

    val singleVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            viewModel.importSingleVideos(uris)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = "${state.totalMediaCount} videos indexed offline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = viewModel::rescanAllFolders,
                        enabled = !state.scanStatus.isScanning && state.watchedFolders.isNotEmpty(),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Library")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                MxSearchBar(
                    query = state.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                    placeholder = "Search local library...",
                )
            }
        }

        if (state.scanStatus.isScanning) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        val progressText = if (state.scanStatus.totalCount > 0) {
                            "Scanning ${state.scanStatus.processedCount}/${state.scanStatus.totalCount}: ${state.scanStatus.currentFileName.orEmpty()}"
                        } else {
                            "Scanning selected folders..."
                        }
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (state.scanStatus.totalCount > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (state.scanStatus.processedCount.toFloat() / state.scanStatus.totalCount.toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { folderPickerLauncher.launch(null) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Folder")
                }
                OutlinedButton(
                    onClick = { singleVideoPickerLauncher.launch(arrayOf("video/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.VideoFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Videos")
                }
            }
        }

        if (state.unavailableCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${state.unavailableCount} unavailable files found",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::cleanUnavailableFiles) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Selected Folders (${state.watchedFolders.size})")
        }

        if (state.watchedFolders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Folder,
                    title = "No folders selected",
                    subtitle = "Grant read access to folders on internal or external storage using Android Storage Access Framework.",
                    actionLabel = "Select Folder",
                    onActionClick = { folderPickerLauncher.launch(null) },
                )
            }
        } else {
            items(state.watchedFolders, key = { it.treeUri }) { folder ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (folder.lastScannedAt == 0L) "Queued for scan" else "Scanned offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.rescanFolder(folder.treeUri) },
                            enabled = !state.scanStatus.isScanning,
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Rescan folder")
                        }
                        IconButton(onClick = { viewModel.removeFolder(folder.treeUri) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove folder")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Collections & Playlists (${state.playlists.size})",
                actionLabel = "+ New",
                onActionClick = { showCreatePlaylistDialog = true },
            )
        }

        if (state.playlists.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    title = "No personal collections",
                    subtitle = "Create custom playlists to organize movies, workouts, or study videos.",
                    actionLabel = "Create Collection",
                    onActionClick = { showCreatePlaylistDialog = true },
                )
            }
        } else {
            items(state.playlists, key = { it.playlistId }) { playlist ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${playlist.itemCount} items",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.deletePlaylist(playlist.playlistId) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete collection")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "All Videos (${state.mediaItems.size})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LibraryFilter.entries) { filter ->
                        FilterChip(
                            selected = state.activeFilter == filter,
                            onClick = { viewModel.onFilterChange(filter) },
                            label = { Text(filter.label) },
                        )
                    }
                }
            }
        }

        if (state.mediaItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.VideoFile,
                    title = "No videos match filter",
                    subtitle = "Add a folder or import individual videos to populate your library.",
                )
            }
        } else {
            items(state.mediaItems, key = { "lib_media_${it.mediaFileId}" }) { item ->
                Column {
                    MediaListRowCard(
                        item = item,
                        onClick = { onOpenMedia(item) },
                        onToggleFavorite = { viewModel.toggleFavorite(item.mediaFileId) },
                    )
                    if (state.playlists.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { mediaForPlaylistPicker = item }) {
                                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add to Collection")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name, desc ->
                viewModel.createPlaylist(name, desc)
                showCreatePlaylistDialog = false
            },
        )
    }

    mediaForPlaylistPicker?.let { selectedMedia ->
        AlertDialog(
            onDismissRequest = { mediaForPlaylistPicker = null },
            title = { Text("Add to Collection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.playlists.forEach { playlist ->
                        OutlinedButton(
                            onClick = {
                                viewModel.addMediaToPlaylist(playlist.playlistId, selectedMedia.mediaFileId)
                                mediaForPlaylistPicker = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(playlist.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mediaForPlaylistPicker = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Personal Collection") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, description) },
                enabled = name.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
