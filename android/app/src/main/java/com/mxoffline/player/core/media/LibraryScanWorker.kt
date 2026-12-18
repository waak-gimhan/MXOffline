package com.mxoffline.player.core.media

import android.content.Context
import android.net.Uri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class LibraryScanStatus(
    val isScanning: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val currentFileName: String? = null,
    val lastIndexedCount: Int? = null,
    val lastError: String? = null,
)

@HiltWorker
class LibraryScanWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val scanner: MediaLibraryScanner,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val treeUri = inputData.getString(KEY_TREE_URI)
        return try {
            val summary = if (treeUri.isNullOrBlank()) {
                scanner.scanAllFolders { processed, total, name ->
                    setProgress(
                        workDataOf(
                            KEY_PROCESSED to processed,
                            KEY_TOTAL to total,
                            KEY_CURRENT_FILE to name,
                        ),
                    )
                }
            } else {
                scanner.scanSingleFolder(treeUri) { processed, total, name ->
                    setProgress(
                        workDataOf(
                            KEY_PROCESSED to processed,
                            KEY_TOTAL to total,
                            KEY_CURRENT_FILE to name,
                        ),
                    )
                }
            }
            Result.success(
                workDataOf(
                    KEY_INDEXED to summary.videosIndexed,
                    KEY_UNAVAILABLE to summary.markedUnavailable,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(workDataOf(KEY_ERROR to (t.message ?: "Scan failed")))
        }
    }

    companion object {
        const val KEY_TREE_URI = "tree_uri"
        const val KEY_PROCESSED = "processed"
        const val KEY_TOTAL = "total"
        const val KEY_CURRENT_FILE = "current_file"
        const val KEY_INDEXED = "indexed"
        const val KEY_UNAVAILABLE = "unavailable"
        const val KEY_ERROR = "error"
        const val UNIQUE_WORK_NAME = "library_media_scan"
    }
}

@Singleton
class LibraryScanManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: MediaLibraryScanner,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun observeScanStatus(): Flow<LibraryScanStatus> =
        workManager.getWorkInfosForUniqueWorkFlow(LibraryScanWorker.UNIQUE_WORK_NAME)
            .map { infos ->
                val active = infos.firstOrNull { !it.state.isFinished } ?: infos.firstOrNull()
                if (active == null) {
                    LibraryScanStatus()
                } else {
                    when (active.state) {
                        WorkInfo.State.ENQUEUED,
                        WorkInfo.State.RUNNING,
                        WorkInfo.State.BLOCKED,
                        -> LibraryScanStatus(
                            isScanning = true,
                            processedCount = active.progress.getInt(LibraryScanWorker.KEY_PROCESSED, 0),
                            totalCount = active.progress.getInt(LibraryScanWorker.KEY_TOTAL, 0),
                            currentFileName = active.progress.getString(LibraryScanWorker.KEY_CURRENT_FILE),
                        )

                        WorkInfo.State.SUCCEEDED -> LibraryScanStatus(
                            isScanning = false,
                            lastIndexedCount = active.outputData.getInt(LibraryScanWorker.KEY_INDEXED, 0),
                        )

                        WorkInfo.State.FAILED -> LibraryScanStatus(
                            isScanning = false,
                            lastError = active.outputData.getString(LibraryScanWorker.KEY_ERROR),
                        )

                        WorkInfo.State.CANCELLED -> LibraryScanStatus(isScanning = false)
                    }
                }
            }

    fun enqueueFullScan() {
        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
        workManager.enqueueUniqueWork(
            LibraryScanWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun enqueueFolderScan(treeUri: String) {
        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>()
            .setInputData(workDataOf(LibraryScanWorker.KEY_TREE_URI to treeUri))
            .build()
        workManager.enqueueUniqueWork(
            LibraryScanWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
    }

    suspend fun importSingleVideos(uris: List<Uri>): Int = scanner.importSingleVideos(uris)
}
