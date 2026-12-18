package com.mxoffline.player.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import java.util.Locale

@OptIn(UnstableApi::class)
class MxPlayerController(
    context: Context,
    private val onStateChanged: (Snapshot) -> Unit,
    private val onPlaybackEnded: () -> Unit,
    private val onError: (String) -> Unit,
) {
    data class Snapshot(
        val isPlaying: Boolean = false,
        val isBuffering: Boolean = false,
        val currentPositionMs: Long = 0L,
        val durationMs: Long = 0L,
        val bufferedPositionMs: Long = 0L,
        val audioTracks: List<TrackOption> = emptyList(),
        val subtitleTracks: List<TrackOption> = emptyList(),
        val subtitlesDisabled: Boolean = false,
    )

    val player: ExoPlayer

    init {
        val renderersFactory = NextRenderersFactory(context).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        player = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    emitSnapshot()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    emitSnapshot()
                    if (playbackState == Player.STATE_ENDED) {
                        onPlaybackEnded()
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    emitSnapshot()
                }

                override fun onPlayerError(error: PlaybackException) {
                    val detail = error.cause?.localizedMessage ?: error.message ?: "Unsupported codec or unreadable file"
                    onError("Playback error (${error.errorCodeName}): $detail")
                }
            },
        )
    }

    fun loadUri(
        uri: Uri,
        startPositionMs: Long = 0L,
        playbackSpeed: Float = 1.0f,
        defaultSubtitleLanguage: String = "en",
    ) {
        val paramsBuilder = player.trackSelectionParameters.buildUpon()
        if (defaultSubtitleLanguage.equals("off", ignoreCase = true)) {
            paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            paramsBuilder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(defaultSubtitleLanguage)
        }
        player.trackSelectionParameters = paramsBuilder.build()

        val mediaItem = MediaItem.fromUri(uri)
        player.setMediaItem(mediaItem, startPositionMs.coerceAtLeast(0L))
        player.setPlaybackSpeed(playbackSpeed.coerceIn(0.25f, 4.0f))
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val max = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        player.seekTo(positionMs.coerceIn(0L, max))
        emitSnapshot()
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed.coerceIn(0.25f, 4.0f))
        emitSnapshot()
    }

    fun selectTrack(trackType: @C.TrackType Int, option: TrackOption) {
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        player.trackSelectionParameters = params
        emitSnapshot()
    }

    fun disableSubtitles() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        emitSnapshot()
    }

    fun refreshSnapshot() {
        emitSnapshot()
    }

    fun release() {
        player.release()
    }

    private fun emitSnapshot() {
        val tracks = player.currentTracks
        val audioList = extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO)
        val subtitleList = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT)
        val subDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        onStateChanged(
            Snapshot(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                audioTracks = audioList,
                subtitleTracks = subtitleList,
                subtitlesDisabled = subDisabled,
            ),
        )
    }

    private fun extractTrackOptions(tracks: Tracks, trackType: @C.TrackType Int): List<TrackOption> {
        val result = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == trackType) {
                for (trackIdx in 0 until group.length) {
                    val format = group.getTrackFormat(trackIdx)
                    val lang = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                    val displayLang = lang?.let { Locale.forLanguageTag(it).displayLanguage }
                    val baseLabel = format.label?.takeIf { it.isNotBlank() }
                        ?: displayLang?.takeIf { it.isNotBlank() }
                        ?: "Track ${result.size + 1}"
                    val channelSuffix = if (trackType == C.TRACK_TYPE_AUDIO && format.channelCount > 0) {
                        " (${format.channelCount}ch)"
                    } else {
                        ""
                    }
                    result.add(
                        TrackOption(
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            label = "$baseLabel$channelSuffix",
                            language = lang,
                            codec = format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US),
                            isSelected = group.isTrackSelected(trackIdx),
                        ),
                    )
                }
            }
        }
        return result
    }
}
