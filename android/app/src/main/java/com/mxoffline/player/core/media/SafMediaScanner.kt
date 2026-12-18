package com.mxoffline.player.core.media

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.WatchedFolderDao
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.database.entity.MovieEntity
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import com.mxoffline.player.core.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class DiscoveredVideoDocument(
    val contentUri: String,
    val treeUri: String,
    val fileName: String,
    val mimeType: String?,
    val fileSizeBytes: Long,
    val lastModified: Long,
    val parentFolderName: String?,
    val grandParentFolderName: String?,
)

data class ScanSummary(
    val foldersScanned: Int,
    val videosIndexed: Int,
    val markedUnavailable: Int,
)

@Singleton
class SafDocumentEnumerator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
    )

    fun enumerateTree(treeUri: Uri): List<DiscoveredVideoDocument> {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = queryDocumentName(treeUri, rootDocId)
        val results = mutableListOf<DiscoveredVideoDocument>()
        val queue = ArrayDeque<FolderNode>()
        queue.add(FolderNode(documentId = rootDocId, parentName = rootName, grandParentName = null))

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, current.documentId)
            val cursor = try {
                context.contentResolver.query(childrenUri, projection, null, null, null)
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            } ?: continue

            cursor.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (c.moveToNext()) {
                    val docId = if (idIdx >= 0) c.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) c.getString(nameIdx) else continue
                    if (name.startsWith(".")) continue

                    val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                    val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        queue.add(
                            FolderNode(
                                documentId = docId,
                                parentName = name,
                                grandParentName = current.parentName,
                            ),
                        )
                    } else if (MediaFilenameParser.isSupportedVideoFile(name, mime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        results.add(
                            DiscoveredVideoDocument(
                                contentUri = docUri.toString(),
                                treeUri = treeUri.toString(),
                                fileName = name,
                                mimeType = mime,
                                fileSizeBytes = size,
                                lastModified = modified,
                                parentFolderName = current.parentName,
                                grandParentFolderName = current.grandParentName,
                            ),
                        )
                    }
                }
            }
        }
        return results
    }

    fun inspectSingleDocument(uri: Uri): DiscoveredVideoDocument? {
        var displayName: String? = null
        var sizeBytes = 0L
        val mime = context.contentResolver.getType(uri)
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
        val finalName = displayName ?: uri.lastPathSegment?.substringAfterLast('/') ?: return null
        if (!MediaFilenameParser.isSupportedVideoFile(finalName, mime)) return null
        return DiscoveredVideoDocument(
            contentUri = uri.toString(),
            treeUri = SINGLE_IMPORT_TREE_URI,
            fileName = finalName,
            mimeType = mime,
            fileSizeBytes = sizeBytes,
            lastModified = System.currentTimeMillis(),
            parentFolderName = null,
            grandParentFolderName = null,
        )
    }

    private fun queryDocumentName(treeUri: Uri, documentId: String): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private data class FolderNode(
        val documentId: String,
        val parentName: String?,
        val grandParentName: String?,
    )

    companion object {
        const val SINGLE_IMPORT_TREE_URI = "single_imports"
    }
}

@Singleton
class MediaLibraryScanner @Inject constructor(
    private val enumerator: SafDocumentEnumerator,
    private val metadataExtractor: VideoMetadataExtractor,
    private val mediaDao: MediaDao,
    private val seriesDao: SeriesDao,
    private val watchedFolderDao: WatchedFolderDao,
) {
    suspend fun scanAllFolders(
        onProgress: suspend (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
    ): ScanSummary = withContext(Dispatchers.IO) {
        val folders = watchedFolderDao.getAllFolders()
        var totalIndexed = 0
        var totalUnavailable = 0

        for (folder in folders) {
            val discovered = enumerator.enumerateTree(Uri.parse(folder.treeUri))
            val result = indexFolderDocuments(
                treeUri = folder.treeUri,
                documents = discovered,
                onProgress = onProgress,
            )
            totalIndexed += result.first
            totalUnavailable += result.second
            watchedFolderDao.updateLastScanned(folder.treeUri, System.currentTimeMillis())
        }

        ScanSummary(
            foldersScanned = folders.size,
            videosIndexed = totalIndexed,
            markedUnavailable = totalUnavailable,
        )
    }

    suspend fun scanSingleFolder(
        treeUri: String,
        onProgress: suspend (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
    ): ScanSummary = withContext(Dispatchers.IO) {
        val discovered = enumerator.enumerateTree(Uri.parse(treeUri))
        val (indexed, unavailable) = indexFolderDocuments(treeUri, discovered, onProgress)
        watchedFolderDao.updateLastScanned(treeUri, System.currentTimeMillis())
        ScanSummary(
            foldersScanned = 1,
            videosIndexed = indexed,
            markedUnavailable = unavailable,
        )
    }

    suspend fun importSingleVideos(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (uri in uris) {
            val doc = enumerator.inspectSingleDocument(uri) ?: continue
            indexSingleDocument(doc)
            count++
        }
        count
    }

    internal suspend fun indexFolderDocuments(
        treeUri: String,
        documents: List<DiscoveredVideoDocument>,
        onProgress: suspend (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
    ): Pair<Int, Int> {
        val existingInTree = mediaDao.getByTreeUri(treeUri)
        val seenUris = HashSet<String>(documents.size)
        var indexed = 0

        documents.forEachIndexed { index, doc ->
            seenUris.add(doc.contentUri)
            onProgress(index + 1, documents.size, doc.fileName)
            indexSingleDocument(doc)
            indexed++
        }

        var markedUnavailable = 0
        for (existing in existingInTree) {
            if (existing.contentUri !in seenUris && existing.isAvailable) {
                mediaDao.setAvailability(existing.id, false)
                markedUnavailable++
            }
        }
        return indexed to markedUnavailable
    }

    internal suspend fun indexSingleDocument(doc: DiscoveredVideoDocument): Long {
        val existingMedia = mediaDao.findByUri(doc.contentUri)
        val extracted = metadataExtractor.extract(Uri.parse(doc.contentUri))
        val parsed = MediaFilenameParser.parse(
            fileName = doc.fileName,
            parentFolderName = doc.parentFolderName,
            grandParentFolderName = doc.grandParentFolderName,
        )

        val resolvedType = classifyMediaType(
            existing = existingMedia,
            parsed = parsed,
            durationMs = extracted.durationMs,
            parentFolderName = doc.parentFolderName,
        )

        val displayTitle = when {
            existingMedia != null && isUserEditedEntity(existingMedia) -> existingMedia.displayTitle
            parsed is ParsedMedia.Episode -> "${parsed.seriesTitle} S%02dE%02d".format(
                Locale.US,
                parsed.seasonNumber,
                parsed.episodeNumber,
            )
            parsed is ParsedMedia.Movie -> parsed.title
            else -> MediaFilenameParser.cleanTitle(doc.fileName.substringBeforeLast('.'))
        }

        val now = System.currentTimeMillis()
        val mediaId = mediaDao.upsertMediaFile(
            MediaFileEntity(
                id = existingMedia?.id ?: 0L,
                contentUri = doc.contentUri,
                treeUri = doc.treeUri,
                fileName = doc.fileName,
                displayTitle = displayTitle,
                mimeType = extracted.mimeType ?: doc.mimeType,
                containerFormat = MediaFilenameParser.containerFormatFromName(doc.fileName, doc.mimeType),
                videoCodec = extracted.videoCodec,
                audioCodec = extracted.audioCodec,
                width = extracted.width,
                height = extracted.height,
                durationMs = extracted.durationMs,
                fileSizeBytes = doc.fileSizeBytes,
                thumbnailPath = extracted.thumbnailPath ?: existingMedia?.thumbnailPath,
                mediaType = resolvedType,
                dateAdded = existingMedia?.dateAdded ?: now,
                lastModified = doc.lastModified,
                isAvailable = true,
            ),
        )

        when (resolvedType) {
            MediaType.MOVIE -> {
                val existingMovie = mediaDao.findMovieByMediaFileId(mediaId)
                if (existingMovie == null || !existingMovie.isUserEdited) {
                    val movieParsed = parsed as? ParsedMedia.Movie
                    mediaDao.upsertMovie(
                        MovieEntity(
                            id = existingMovie?.id ?: 0L,
                            mediaFileId = mediaId,
                            title = movieParsed?.title ?: displayTitle,
                            year = movieParsed?.year,
                            description = existingMovie?.description,
                            posterPath = existingMovie?.posterPath,
                            customThumbnailPath = existingMovie?.customThumbnailPath,
                            isUserEdited = false,
                        ),
                    )
                }
            }

            MediaType.EPISODE -> {
                val existingEp = seriesDao.findEpisodeByMediaFileId(mediaId)
                if (existingEp == null || !existingEp.isUserEdited) {
                    val epParsed = parsed as? ParsedMedia.Episode
                    if (epParsed != null) {
                        val normalized = MediaFilenameParser.normalizeTitle(epParsed.seriesTitle)
                        val seriesId = ensureSeries(epParsed.seriesTitle, normalized, now)
                        val seasonId = ensureSeason(seriesId, epParsed.seasonNumber)
                        seriesDao.upsertEpisode(
                            EpisodeEntity(
                                id = existingEp?.id ?: 0L,
                                mediaFileId = mediaId,
                                seasonId = seasonId,
                                episodeNumber = epParsed.episodeNumber,
                                title = epParsed.episodeTitle,
                                description = existingEp?.description,
                                customThumbnailPath = existingEp?.customThumbnailPath,
                                isUserEdited = false,
                            ),
                        )
                    }
                }
            }

            MediaType.OTHER -> Unit
        }
        return mediaId
    }

    private suspend fun isUserEditedEntity(existing: MediaFileEntity): Boolean =
        when (existing.mediaType) {
            MediaType.MOVIE -> mediaDao.findMovieByMediaFileId(existing.id)?.isUserEdited == true
            MediaType.EPISODE -> seriesDao.findEpisodeByMediaFileId(existing.id)?.isUserEdited == true
            MediaType.OTHER -> false
        }

    private fun classifyMediaType(
        existing: MediaFileEntity?,
        parsed: ParsedMedia,
        durationMs: Long,
        parentFolderName: String?,
    ): MediaType {
        // Preserve user-reclassified type if already edited
        if (existing != null) {
            return existing.mediaType
        }
        if (parsed is ParsedMedia.Episode) return MediaType.EPISODE
        val folderLower = parentFolderName?.lowercase(Locale.US).orEmpty()
        val isClipFolder = folderLower in setOf("camera", "dcim", "shorts", "clips", "status", "whatsapp video")
        val isShortUnmarkedClip = durationMs in 1L..59_999L && (parsed as? ParsedMedia.Movie)?.year == null
        return if (isClipFolder || isShortUnmarkedClip) MediaType.OTHER else MediaType.MOVIE
    }

    private suspend fun ensureSeries(title: String, normalizedTitle: String, now: Long): Long {
        val existing = seriesDao.findSeriesByNormalizedTitle(normalizedTitle)
        if (existing != null) return existing.id
        val insertedId = seriesDao.insertSeries(
            TvSeriesEntity(
                title = title,
                normalizedTitle = normalizedTitle,
                dateAdded = now,
            ),
        )
        return if (insertedId != -1L) insertedId else seriesDao.findSeriesByNormalizedTitle(normalizedTitle)!!.id
    }

    private suspend fun ensureSeason(seriesId: Long, seasonNumber: Int): Long {
        val existing = seriesDao.findSeason(seriesId, seasonNumber)
        if (existing != null) return existing.id
        val insertedId = seriesDao.insertSeason(
            SeasonEntity(
                seriesId = seriesId,
                seasonNumber = seasonNumber,
                title = "Season $seasonNumber",
            ),
        )
        return if (insertedId != -1L) insertedId else seriesDao.findSeason(seriesId, seasonNumber)!!.id
    }
}
