package com.mxoffline.player.core.player

object PlaybackProgressCalculator {

    private const val MIN_RESUME_THRESHOLD_MS = 5_000L
    private const val COMPLETION_PROGRESS_THRESHOLD = 0.95f
    private const val END_MARGIN_MS = 5_000L

    fun computeProgressPercent(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L || positionMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun isPlaybackCompleted(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        return computeProgressPercent(positionMs, durationMs) >= COMPLETION_PROGRESS_THRESHOLD ||
            positionMs >= (durationMs - END_MARGIN_MS).coerceAtLeast(0L)
    }

    fun shouldResumeFromPosition(
        savedPositionMs: Long,
        durationMs: Long,
        isCompleted: Boolean,
        resumeEnabled: Boolean,
    ): Boolean {
        if (!resumeEnabled || isCompleted) return false
        if (savedPositionMs < MIN_RESUME_THRESHOLD_MS) return false
        if (durationMs > 0L && savedPositionMs >= (durationMs - END_MARGIN_MS)) return false
        return true
    }

    fun findAdjacentEpisodeIds(
        orderedMediaIds: List<Long>,
        currentMediaId: Long,
    ): Pair<Long?, Long?> {
        val index = orderedMediaIds.indexOf(currentMediaId)
        if (index < 0) return null to null
        val prevId = orderedMediaIds.getOrNull(index - 1)
        val nextId = orderedMediaIds.getOrNull(index + 1)
        return prevId to nextId
    }
}
