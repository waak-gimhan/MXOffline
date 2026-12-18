package com.mxoffline.player.feature.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.mxoffline.player.core.model.AspectRatioMode
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.ui.components.formatDuration
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActivePlayerSheet {
    NONE,
    SPEED,
    AUDIO,
    SUBTITLES,
    ONLINE_SUBTITLE_SEARCH,
    ASPECT_RATIO,
}

private enum class GestureMode {
    NONE,
    SEEK,
    BRIGHTNESS,
    VOLUME,
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    isInPipMode: Boolean,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    var hudMessage by remember { mutableStateOf<String?>(null) }
    var hudIsBrightness by remember { mutableStateOf(false) }
    var hudIsVolume by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var showUnlockPill by remember { mutableStateOf(false) }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalSubtitle(uri)
        }
    }

    // Brightness & volume state
    var currentBrightness by remember {
        val initial = activity?.window?.attributes?.screenBrightness
            ?.takeIf { it in 0f..1f } ?: 0.5f
        mutableFloatStateOf(initial)
    }

    // Pause when backgrounded (unless in PiP mode)
    DisposableEffect(lifecycleOwner, isInPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !isInPipMode) {
                viewModel.pausePlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Immersive system bars + keep screen on + orientation management
    DisposableEffect(activity, state.orientationMode, state.isPlaying) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())

            if (state.isPlaying) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            activity.requestedOrientation = when (state.orientationMode) {
                OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            }
        }
        onDispose {
            if (activity != null) {
                val window = activity.window
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(state.isControlsVisible, state.isPlaying, activeSheet, isScrubbing) {
        if (state.isControlsVisible && state.isPlaying && activeSheet == ActivePlayerSheet.NONE && !isScrubbing) {
            delay(3_500L)
            viewModel.setControlsVisible(false)
        }
    }

    // Auto-dismiss transient gesture HUD
    LaunchedEffect(hudMessage) {
        if (hudMessage != null) {
            delay(1_100L)
            hudMessage = null
            hudIsBrightness = false
            hudIsVolume = false
        }
    }

    // Auto-dismiss unlock pill
    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(2_200L)
            showUnlockPill = false
        }
    }

    // Auto-dismiss resume notification chip
    LaunchedEffect(state.resumedFromMs) {
        if (state.resumedFromMs != null) {
            delay(4_000L)
            viewModel.dismissResumeChip()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { surfaceSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val aspectModifier = when (state.aspectRatioMode) {
            AspectRatioMode.RATIO_16_9 -> Modifier.aspectRatio(16f / 9f)
            AspectRatioMode.RATIO_4_3 -> Modifier.aspectRatio(4f / 3f)
            else -> Modifier.fillMaxSize()
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = viewModel.exoPlayer
                }
            },
            update = { playerView ->
                if (playerView.player !== viewModel.exoPlayer) {
                    playerView.player = viewModel.exoPlayer
                }
                playerView.resizeMode = when (state.aspectRatioMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioMode.RATIO_16_9,
                    AspectRatioMode.RATIO_4_3,
                    -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
                playerView.subtitleView?.let { subView ->
                    val bgAlpha = (state.subtitleBgOpacity * 255f).roundToInt().coerceIn(0, 255)
                    val bgColor = android.graphics.Color.argb(bgAlpha, 0, 0, 0)
                    val fgColor = state.subtitleColorHex.toInt()
                    subView.setStyle(
                        CaptionStyleCompat(
                            fgColor,
                            bgColor,
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            null,
                        ),
                    )
                    subView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, state.subtitleFontSizeSp)
                    subView.setBottomPaddingFraction((state.subtitleBottomPaddingDp / 400f).coerceIn(0.03f, 0.30f))
                }
            },
            modifier = aspectModifier,
        )

        // External synced subtitle overlay (.srt / .vtt)
        val externalCue = state.activeExternalCueText
        if (!externalCue.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = state.subtitleBottomPaddingDp.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    color = Color.Black.copy(alpha = state.subtitleBgOpacity.coerceIn(0f, 0.9f)),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = externalCue,
                        color = Color(state.subtitleColorHex),
                        fontSize = state.subtitleFontSizeSp.sp,
                        lineHeight = (state.subtitleFontSizeSp * 1.25f).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Gesture capture layer (disabled during PiP)
        if (!isInPipMode) {
            var gestureMode by remember { mutableStateOf(GestureMode.NONE) }
            var dragStartPosMs by remember { mutableLongStateOf(0L) }
            var dragDeltaMs by remember { mutableLongStateOf(0L) }
            var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(state.isLocked, surfaceSize, state.durationMs) {
                        detectTapGestures(
                            onTap = {
                                if (state.isLocked) {
                                    showUnlockPill = !showUnlockPill
                                } else {
                                    viewModel.toggleControlsVisible()
                                }
                            },
                            onDoubleTap = { offset ->
                                if (state.isLocked) return@detectTapGestures
                                val w = surfaceSize.width.toFloat().coerceAtLeast(1f)
                                val xRatio = offset.x / w
                                when {
                                    xRatio < 0.35f -> {
                                        viewModel.seekBy(-10_000L)
                                        hudIsBrightness = false
                                        hudIsVolume = false
                                        hudMessage = "-10s"
                                    }

                                    xRatio > 0.65f -> {
                                        viewModel.seekBy(10_000L)
                                        hudIsBrightness = false
                                        hudIsVolume = false
                                        hudMessage = "+10s"
                                    }

                                    else -> viewModel.togglePlayPause()
                                }
                            },
                        )
                    }
                    .pointerInput(state.isLocked, surfaceSize, state.durationMs) {
                        if (state.isLocked) return@pointerInput
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                gestureMode = GestureMode.NONE
                                dragStartPosMs = viewModel.uiState.value.currentPositionMs
                                dragDeltaMs = 0L
                                dragAccumulatedY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val w = surfaceSize.width.toFloat().coerceAtLeast(1f)
                                val h = surfaceSize.height.toFloat().coerceAtLeast(1f)
                                if (gestureMode == GestureMode.NONE) {
                                    gestureMode = if (abs(dragAmount.x) > abs(dragAmount.y) * 1.2f) {
                                        GestureMode.SEEK
                                    } else if (change.position.x < w / 2f) {
                                        GestureMode.BRIGHTNESS
                                    } else {
                                        GestureMode.VOLUME
                                    }
                                }

                                when (gestureMode) {
                                    GestureMode.SEEK -> {
                                        isScrubbing = true
                                        val maxDur = viewModel.uiState.value.durationMs
                                        val scaleMs = if (maxDur > 0L) minOf(maxDur, 180_000L) else 90_000L
                                        dragDeltaMs += ((dragAmount.x / w) * scaleMs).toLong()
                                        val target = (dragStartPosMs + dragDeltaMs).coerceIn(
                                            0L,
                                            maxDur.takeIf { it > 0L } ?: Long.MAX_VALUE,
                                        )
                                        scrubPositionMs = target
                                        val sign = if (dragDeltaMs >= 0L) "+" else "-"
                                        hudIsBrightness = false
                                        hudIsVolume = false
                                        hudMessage = "${formatDuration(target)} ($sign${formatDuration(abs(dragDeltaMs))})"
                                    }

                                    GestureMode.BRIGHTNESS -> {
                                        val delta = -dragAmount.y / (h * 0.7f)
                                        currentBrightness = (currentBrightness + delta).coerceIn(0.01f, 1.0f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = currentBrightness
                                            win.attributes = lp
                                        }
                                        hudIsBrightness = true
                                        hudIsVolume = false
                                        hudMessage = "Brightness ${(currentBrightness * 100).roundToInt()}%"
                                    }

                                    GestureMode.VOLUME -> {
                                        dragAccumulatedY += -dragAmount.y
                                        val stepHeight = (h * 0.55f) / audioManager
                                            .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            .coerceAtLeast(1)
                                        if (abs(dragAccumulatedY) >= stepHeight) {
                                            val steps = (dragAccumulatedY / stepHeight).toInt()
                                            dragAccumulatedY -= steps * stepHeight
                                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            val nextVol = (curVol + steps).coerceIn(0, maxVol)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                            val pct = if (maxVol > 0) (nextVol * 100f / maxVol).roundToInt() else 0
                                            hudIsBrightness = false
                                            hudIsVolume = true
                                            hudMessage = "Volume $pct%"
                                        }
                                    }

                                    GestureMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                if (gestureMode == GestureMode.SEEK) {
                                    viewModel.seekTo(scrubPositionMs)
                                    isScrubbing = false
                                }
                                gestureMode = GestureMode.NONE
                            },
                            onDragCancel = {
                                isScrubbing = false
                                gestureMode = GestureMode.NONE
                            },
                        )
                    },
            )
        }

        // Buffering / Loading spinner
        if (state.isLoading || state.isBuffering) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }

        // Gesture HUD
        AnimatedVisibility(
            visible = hudMessage != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hudIsBrightness) {
                        Icon(Icons.Outlined.BrightnessHigh, contentDescription = null, tint = Color.White)
                    } else if (hudIsVolume) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, tint = Color.White)
                    }
                    Text(
                        text = hudMessage.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        // Resume indicator chip
        val resumedMs = state.resumedFromMs
        if (resumedMs != null && !isInPipMode && !state.isLocked) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 62.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Resumed from ${formatDuration(resumedMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = "Restart",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clickable { viewModel.restartFromBeginning() },
                    )
                }
            }
        }

        // Locked unlock button
        AnimatedVisibility(
            visible = state.isLocked && showUnlockPill && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.clickable {
                    viewModel.toggleLock()
                    showUnlockPill = false
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = "Unlock controls", tint = Color.White)
                    Text("Unlock Controls", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Full player controls overlay
        AnimatedVisibility(
            visible = state.isControlsVisible && !state.isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.80f),
                        ),
                    ),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!state.subtitleLine.isNullOrBlank()) {
                            Text(
                                text = state.subtitleLine.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(onClick = { activeSheet = ActivePlayerSheet.AUDIO }) {
                        Icon(Icons.Outlined.Audiotrack, contentDescription = "Audio track", tint = Color.White)
                    }
                    IconButton(onClick = { activeSheet = ActivePlayerSheet.SUBTITLES }) {
                        Icon(Icons.Outlined.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                    }
                    if (supportsPip(context)) {
                        IconButton(
                            onClick = {
                                activity?.let { enterPip(it) }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureInPictureAlt,
                                contentDescription = "Picture in picture",
                                tint = Color.White,
                            )
                        }
                    }
                }

                // Center transport row
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.previousEpisodeMediaId != null) {
                        IconButton(onClick = viewModel::playPreviousEpisode) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "Previous episode",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.seekBy(-10_000L) }) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(64.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = viewModel::togglePlayPause,
                            ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.seekBy(10_000L) }) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    if (state.nextEpisodeMediaId != null) {
                        IconButton(onClick = viewModel::playNextEpisode) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Next episode",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                // Bottom Bar (Seekbar + Quick Tools)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    val displayedPos = if (isScrubbing) scrubPositionMs else state.currentPositionMs
                    val totalDur = state.durationMs.coerceAtLeast(1L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatDuration(displayedPos),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Slider(
                            value = displayedPos.toFloat().coerceIn(0f, totalDur.toFloat()),
                            onValueChange = { value ->
                                isScrubbing = true
                                scrubPositionMs = value.toLong()
                            },
                            onValueChangeFinished = {
                                viewModel.seekTo(scrubPositionMs)
                                isScrubbing = false
                            },
                            valueRange = 0f..totalDur.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                        )
                        Text(
                            text = formatDuration(state.durationMs),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = viewModel::toggleLock) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock controls", tint = Color.White)
                        }
                        TextButton(onClick = { activeSheet = ActivePlayerSheet.SPEED }) {
                            Icon(Icons.Outlined.Speed, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%.2gx", state.playbackSpeed),
                                color = Color.White,
                            )
                        }
                        TextButton(onClick = { activeSheet = ActivePlayerSheet.ASPECT_RATIO }) {
                            Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(state.aspectRatioMode.label, color = Color.White)
                        }
                        IconButton(onClick = viewModel::cycleOrientation) {
                            Icon(
                                imageVector = Icons.Outlined.ScreenRotation,
                                contentDescription = "Orientation (${state.orientationMode.label})",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Error dialog
        state.errorMessage?.let { message ->
            AlertDialog(
                onDismissRequest = onBack,
                title = { Text("Unable to Play Video") },
                text = { Text(message) },
                confirmButton = {
                    Button(onClick = viewModel::retry) {
                        Text("Retry")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                },
            )
        }
    }

    // Bottom sheets for Speed, Audio, Subtitles, Aspect Ratio
    if (activeSheet != ActivePlayerSheet.NONE) {
        ModalBottomSheet(onDismissRequest = { activeSheet = ActivePlayerSheet.NONE }) {
            when (activeSheet) {
                ActivePlayerSheet.SPEED -> {
                    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        speeds.chunked(5).forEach { rowSpeeds ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowSpeeds.forEach { spd ->
                                    FilterChip(
                                        selected = abs(state.playbackSpeed - spd) < 0.01f,
                                        onClick = {
                                            viewModel.setPlaybackSpeed(spd)
                                            activeSheet = ActivePlayerSheet.NONE
                                        },
                                        label = { Text("${spd}x") },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                ActivePlayerSheet.ASPECT_RATIO -> {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Aspect Ratio", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        AspectRatioMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.setAspectRatio(mode)
                                        activeSheet = ActivePlayerSheet.NONE
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = state.aspectRatioMode == mode,
                                    onClick = {
                                        viewModel.setAspectRatio(mode)
                                        activeSheet = ActivePlayerSheet.NONE
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                ActivePlayerSheet.AUDIO -> {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Audio Track", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (state.audioTracks.isEmpty()) {
                            Text(
                                text = "No selectable audio tracks detected.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.audioTracks.forEach { track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectAudioTrack(track)
                                            activeSheet = ActivePlayerSheet.NONE
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = track.isSelected,
                                        onClick = {
                                            viewModel.selectAudioTrack(track)
                                            activeSheet = ActivePlayerSheet.NONE
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(track.label, style = MaterialTheme.typography.bodyLarge)
                                        if (!track.codec.isNullOrBlank()) {
                                            Text(
                                                text = track.codec,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                ActivePlayerSheet.SUBTITLES -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        Text("Subtitles", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))

                        if (!state.subtitleStatusMessage.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = state.subtitleStatusMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::clearSubtitleStatusMessage) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        OutlinedButton(
                            onClick = {
                                subtitlePickerLauncher.launch(
                                    arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*"),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Local Subtitle (.srt / .vtt)")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                viewModel.searchOnlineSubtitles(state.title, null)
                                activeSheet = ActivePlayerSheet.ONLINE_SUBTITLE_SEARCH
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Search Subtitles on Website")
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.disableSubtitles()
                                    activeSheet = ActivePlayerSheet.NONE
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = state.subtitlesDisabled && state.activeExternalSubtitleId == null,
                                onClick = {
                                    viewModel.disableSubtitles()
                                    activeSheet = ActivePlayerSheet.NONE
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Off", style = MaterialTheme.typography.bodyLarge)
                        }

                        if (state.externalSubtitles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "External Subtitles",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            state.externalSubtitles.forEach { sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectExternalSubtitle(sub) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.activeExternalSubtitleId == sub.id,
                                        onClick = { viewModel.selectExternalSubtitle(sub) },
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sub.languageLabel, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            text = "${sub.format.name} • Offset ${sub.syncOffsetMs}ms",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteExternalSubtitle(sub) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete subtitle")
                                    }
                                }
                            }
                        }

                        if (state.subtitleTracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Embedded Tracks",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            state.subtitleTracks.forEach { track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectSubtitleTrack(track)
                                            activeSheet = ActivePlayerSheet.NONE
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.activeExternalSubtitleId == null &&
                                            !state.subtitlesDisabled &&
                                            track.isSelected,
                                        onClick = {
                                            viewModel.selectSubtitleTrack(track)
                                            activeSheet = ActivePlayerSheet.NONE
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(track.label, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        if (state.activeExternalSubtitleId != null) {
                            Text(
                                text = "Timing Sync (${if (state.subtitleSyncOffsetMs >= 0) "+" else ""}${state.subtitleSyncOffsetMs} ms)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.adjustSubtitleOffset(-500L) },
                                    modifier = Modifier.weight(1f),
                                ) { Text("-0.5s") }
                                OutlinedButton(
                                    onClick = { viewModel.adjustSubtitleOffset(-100L) },
                                    modifier = Modifier.weight(1f),
                                ) { Text("-0.1s") }
                                OutlinedButton(
                                    onClick = viewModel::resetSubtitleOffset,
                                    modifier = Modifier.weight(1f),
                                ) { Text("0s") }
                                OutlinedButton(
                                    onClick = { viewModel.adjustSubtitleOffset(100L) },
                                    modifier = Modifier.weight(1f),
                                ) { Text("+0.1s") }
                                OutlinedButton(
                                    onClick = { viewModel.adjustSubtitleOffset(500L) },
                                    modifier = Modifier.weight(1f),
                                ) { Text("+0.5s") }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Text Size: ${state.subtitleFontSizeSp.toInt()} sp")
                        Slider(
                            value = state.subtitleFontSizeSp,
                            onValueChange = viewModel::setSubtitleFontSize,
                            valueRange = 12f..32f,
                        )
                        Text("Bottom Position: ${state.subtitleBottomPaddingDp} dp")
                        Slider(
                            value = state.subtitleBottomPaddingDp.toFloat(),
                            onValueChange = { viewModel.setSubtitleBottomPadding(it.roundToInt()) },
                            valueRange = 12f..120f,
                        )
                        Text("Background Opacity: ${(state.subtitleBgOpacity * 100).roundToInt()}%")
                        Slider(
                            value = state.subtitleBgOpacity,
                            onValueChange = viewModel::setSubtitleBgOpacity,
                            valueRange = 0f..0.85f,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Subtitle Color")
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                0xFFFFFFFFL to "White",
                                0xFFFFEB3BL to "Yellow",
                                0xFF00E5FFL to "Cyan",
                                0xFF81C784L to "Green",
                            ).forEach { (hex, label) ->
                                val selected = state.subtitleColorHex == hex
                                Surface(
                                    color = Color(hex),
                                    shape = CircleShape,
                                    border = if (selected) {
                                        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, Color.Gray)
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { viewModel.setSubtitleColorHex(hex) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (selected) {
                                            Text("✓", color = Color.Black, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                ActivePlayerSheet.ONLINE_SUBTITLE_SEARCH -> {
                    var searchQuery by remember(state.mediaFileId) { mutableStateOf(state.title) }
                    var langCode by remember { mutableStateOf("") }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Website Subtitles", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = { activeSheet = ActivePlayerSheet.SUBTITLES }) {
                                Text("Back")
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Movie or series name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = langCode,
                                onValueChange = { langCode = it },
                                label = { Text("Lang (optional, e.g. en)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { viewModel.searchOnlineSubtitles(searchQuery, langCode) },
                                enabled = !state.isSearchingOnlineSubtitles,
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Search")
                            }
                        }

                        if (state.isSearchingOnlineSubtitles) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }

                        state.onlineSubtitleError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        if (!state.isSearchingOnlineSubtitles &&
                            state.onlineSubtitleError == null &&
                            state.onlineSubtitleResults.isEmpty()
                        ) {
                            Text(
                                text = "No matching subtitles found on companion website.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        state.onlineSubtitleResults.forEach { remote ->
                            Card(
                                onClick = {
                                    viewModel.downloadAndAttachOnlineSubtitle(remote) {
                                        activeSheet = ActivePlayerSheet.SUBTITLES
                                    }
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${remote.title} • ${remote.languageLabel} (${remote.languageCode})",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = "${remote.format.uppercase()} • ${remote.licenseType} • ${remote.downloadCount} downloads",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDownload,
                                        contentDescription = "Download subtitle",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                ActivePlayerSheet.NONE -> Unit
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun supportsPip(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

private fun enterPip(activity: Activity) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        activity.enterPictureInPictureMode(params)
    }
}
