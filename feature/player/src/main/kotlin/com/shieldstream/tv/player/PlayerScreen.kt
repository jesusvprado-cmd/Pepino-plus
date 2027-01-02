package com.shieldstream.tv.player

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.strings.rememberTexts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import com.shieldstream.tv.model.PlaybackVideoInfo
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.LineIcons
import com.shieldstream.tv.ui.component.PlaybackMediaBadges
import com.shieldstream.tv.ui.component.TvButton
import com.shieldstream.tv.ui.component.TvButtonVariant
import com.shieldstream.tv.ui.component.onBackKey
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.FocusStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    onSleepTimerFinished: () -> Unit = onBack,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val player by viewModel.player.collectAsStateWithLifecycle()
    val videoInfo by viewModel.videoInfo.collectAsStateWithLifecycle()
    val sourceOptions by viewModel.sourceOptions.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reconnecting by viewModel.reconnecting.collectAsStateWithLifecycle()
    val title by viewModel.title.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val externalSubs by viewModel.externalSubs.collectAsStateWithLifecycle()
    val activeExternal by viewModel.activeExternal.collectAsStateWithLifecycle()
    val subtitleTiming by viewModel.subtitleTiming.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val subtitleAppearance by viewModel.subtitleAppearance.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val videoFit by viewModel.videoFit.collectAsStateWithLifecycle()
    val tracksPanelCard by viewModel.tracksPanelCard.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
    val sleepTimerRemainingMinutes by viewModel.sleepTimerRemainingMinutes.collectAsStateWithLifecycle()
    val thumbnailsEnabled by viewModel.seekThumbnails.collectAsStateWithLifecycle()
    val nextUp by viewModel.nextUp.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val skipPrompt by viewModel.skipPrompt.collectAsStateWithLifecycle()
    val texts = rememberTexts()
    LaunchedEffect(Unit) { viewModel.goNext.collect { onBack() } }
    LaunchedEffect(Unit) { viewModel.backToSources.collect { onBack() } }
    LaunchedEffect(Unit) { viewModel.closeRequests.collect { onBack() } }
    LaunchedEffect(Unit) {
        viewModel.sleepTimerFinished.collect {
            delay(1_500)
            onSleepTimerFinished()
        }
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(3_500)
            viewModel.clearNotice()
        }
    }

    LaunchedEffect(Unit) { viewModel.start() }
    BackHandler(onBack = onBack)

    var tracksOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = tracksOpen) { tracksOpen = false }
    var syncOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = syncOpen) { syncOpen = false }
    LaunchedEffect(activeExternal) { if (activeExternal == null) syncOpen = false }

    LaunchedEffect(externalSubs) {
        if (externalSubs is ExternalSubsState.Attached) {
            tracksOpen = false
            viewModel.resetExternalSubtitles()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onStart()
                Lifecycle.Event.ON_STOP -> viewModel.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val playback = rememberPlaybackState(player)
    var controlsVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }

    // Recuadro «10 s »» en el centro: solo al tocar ◀ ▶ una vez, no al mantener pulsado (lo pidió el dueño).
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(900)
            seekFeedback = null
        }
    }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    /** Hora de la última pulsación de ◀ ▶ (o su repetición al mantener), para avanzar según el tiempo real. */
    var lastSeekKeyAt by remember { mutableLongStateOf(0L) }
    var resumeAfterScrub by remember { mutableStateOf(false) }

    // Bandas negras grabadas dentro de un vídeo 16:9 (remux): el reproductor no las ve, así que se miden en unos
    // fotogramas la primera vez que se pide Ampliar/Estirar con ese archivo y se amplía la superficie de vídeo.
    var videoSize by remember(player) { mutableStateOf(player?.videoSize ?: androidx.media3.common.VideoSize.UNKNOWN) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) {
                videoSize = size
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }
    val frameIs16x9 = videoSize.width > 0 && videoSize.height > 0 &&
        kotlin.math.abs(videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height - 16f / 9f) < 0.03f
    val itemUri = player?.currentMediaItem?.localConfiguration?.uri
    var letterboxScale by remember(itemUri) { mutableStateOf<Float?>(null) }
    val wantsNoBars = videoFit != com.shieldstream.tv.model.VideoFit.FIT
    LaunchedEffect(itemUri, wantsNoBars, frameIs16x9) {
        val p = player
        if (!wantsNoBars || !frameIs16x9 || letterboxScale != null || itemUri == null || p == null) return@LaunchedEffect
        val format = p.videoFormat
        if (format?.codecs?.let { it.startsWith("dvhe.05") || it.startsWith("dvh1.05") } == true) {
            letterboxScale = 1f
            return@LaunchedEffect
        }
        val duration = androidx.compose.runtime.snapshotFlow { playback.durationMs }.first { it > 0 }
        delay(1_500)
        val pq = format?.let {
            it.colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084 || it.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION
        } ?: false
        letterboxScale = LetterboxDetector.measureScale(context, itemUri, pq, duration)
    }
    val barScale = if (frameIs16x9) letterboxScale ?: 1f else 1f
    LaunchedEffect(player) { scrubMs = null }
    // Al dejar de pulsar ◀ ▶ un momento, salta al punto elegido y sigue reproduciendo solo (antes había que pulsar
    // OK o Play). Cada pulsación cambia scrubMs y reinicia la espera; OK sigue saltando al momento.
    LaunchedEffect(scrubMs) {
        val target = scrubMs ?: return@LaunchedEffect
        delay(SCRUB_COMMIT_MS)
        val p = player ?: return@LaunchedEffect
        p.seekTo(target)
        p.play()
        scrubMs = null
    }

    fun showControls() {
        controlsVisible = true
        interactions++
    }

    // Iconos de abajo (audio, subtítulos, reproducción): null = el cursor no está en ellos.
    var controlFocus by remember { mutableStateOf<Int?>(null) }
    var tracksColumn by remember { mutableIntStateOf(1) }
    LaunchedEffect(controlsVisible) { if (!controlsVisible) controlFocus = null }
    fun openTracks(column: Int) {
        tracksColumn = column
        controlFocus = null
        controlsVisible = false
        tracksOpen = true
    }

    LaunchedEffect(controlsVisible, interactions, playback.isPlaying) {
        if (controlsVisible && playback.isPlaying) {
            delay(4_000)
            controlsVisible = false
        }
    }

    val focusRequester = remember { FocusRequester() }
    val failed = state is PlayerUiState.Error
    LaunchedEffect(tracksOpen, failed) { if (!tracksOpen && !failed) runCatching { focusRequester.requestFocus() } }
    // Con el error en pantalla mandan sus botones: fuera paneles y la búsqueda en la barra.
    LaunchedEffect(failed) {
        if (failed) {
            tracksOpen = false
            syncOpen = false
            scrubMs = null
            controlFocus = null
        }
    }

    val skipTarget = (skipPrompt as? SkipPromptUiState.Showing)?.targetMs
    var skipExpired by remember { mutableStateOf(false) }
    LaunchedEffect(skipTarget) {
        skipExpired = false
        if (skipTarget != null) {
            delay(SKIP_VISIBLE_MS)
            skipExpired = true
        }
    }
    val skipVisible = skipPrompt is SkipPromptUiState.Showing && (!skipExpired || controlsVisible) &&
        nextUp !is NextUpUiState.Showing

    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (event.key == Key.MediaStop) {
            if (event.nativeKeyEvent.repeatCount == 0) onBack()
            return true
        }
        if (failed) return false
        val p = player ?: return false

        // Cuánto se mueve con esta pulsación: 10 s al tocar; al mantener, un avance continuo que va acelerando.
        fun seekStep(native: android.view.KeyEvent, forward: Boolean): Long {
            val step = holdSeekStepMs(native.repeatCount, native.eventTime - native.downTime, native.eventTime - lastSeekKeyAt)
            lastSeekKeyAt = native.eventTime
            seekFeedback = if (native.repeatCount == 0) {
                if (forward) "${step / 1000} s »" else "« ${step / 1000} s"
            } else {
                null
            }
            return step
        }

        fun seekDirectly(stepMs: Long) {
            val duration = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            p.seekTo((p.currentPosition + stepMs).coerceIn(0L, duration))
            showControls()
        }

        if (tracksOpen || syncOpen) {
            return when (event.key) {
                Key.DirectionLeft -> if (syncOpen) {
                    viewModel.adjustSubtitleOffset(-100)
                    true
                } else false
                Key.DirectionRight -> if (syncOpen) {
                    viewModel.adjustSubtitleOffset(100)
                    true
                } else false
                Key.DirectionDown -> if (syncOpen) {
                    viewModel.adjustSubtitleOffset(-1_000)
                    true
                } else false
                Key.DirectionUp -> if (syncOpen) {
                    viewModel.adjustSubtitleOffset(1_000)
                    true
                } else false
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (syncOpen) {
                    viewModel.autoSyncNow()
                    true
                } else false
                Key.MediaPlayPause, Key.Spacebar -> {
                    if (p.isPlaying) p.pause() else p.play()
                    true
                }
                Key.MediaPlay -> { p.play(); true }
                Key.MediaPause -> { p.pause(); true }
                Key.MediaRewind -> { seekDirectly(-seekStep(event.nativeKeyEvent, forward = false)); true }
                Key.MediaFastForward -> { seekDirectly(seekStep(event.nativeKeyEvent, forward = true)); true }
                else -> false
            }
        }
        val okKey = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
        if (okKey && nextUp is NextUpUiState.Showing && scrubMs == null && !syncOpen) {
            viewModel.playNextNow()
            return true
        }
        if (okKey && skipVisible && scrubMs == null && !syncOpen) {
            viewModel.skipSegment()
            return true
        }
        fun scrub(deltaMs: Long, snap: Boolean) {
            val duration = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            val from = scrubMs ?: run {
                resumeAfterScrub = p.isPlaying
                p.pause()
                p.currentPosition
            }
            // Al tocar se va de 10 en 10 s exactos; manteniendo, sin redondear, para que el avance sea continuo.
            val next = if (snap) Math.round((from + deltaMs).toDouble() / SCRUB_STEP_MS) * SCRUB_STEP_MS else from + deltaMs
            scrubMs = next.coerceIn(0L, duration)
            showControls()
        }
        val target = scrubMs
        if (target != null) {
            when (event.key) {
                // OK / Play: saltar al punto elegido y seguir viendo.
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar, Key.MediaPlay -> {
                    p.seekTo(target)
                    p.play()
                    scrubMs = null
                    showControls()
                    return true
                }
                Key.DirectionUp, Key.DirectionDown, Key.MediaPause -> return true
                else -> Unit
            }
        }
        controlFocus?.let { focus ->
            when (event.key) {
                Key.DirectionLeft -> { controlFocus = (focus - 1).coerceAtLeast(PLAY_FOCUS); showControls(); return true }
                Key.DirectionRight -> { controlFocus = (focus + 1).coerceAtMost(CONTROL_ICONS - 1); showControls(); return true }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    // El play/pausa es el primero de la fila: OK pausa o sigue, sin abrir panel.
                    if (focus == PLAY_FOCUS) {
                        if (p.isPlaying) p.pause() else p.play()
                        showControls()
                    } else {
                        openTracks(focus)
                    }
                    return true
                }
                Key.DirectionUp -> { controlFocus = null; showControls(); return true }
                Key.DirectionDown -> { showControls(); return true }
                else -> Unit
            }
        }
        return when (event.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar -> {
                if (p.isPlaying) p.pause() else p.play()
                showControls()
                true
            }
            Key.MediaPlay -> { p.play(); showControls(); true }
            Key.MediaPause -> { p.pause(); showControls(); true }
            Key.DirectionLeft, Key.MediaRewind -> {
                val step = seekStep(event.nativeKeyEvent, forward = false)
                // Manteniendo pulsado siempre se mueve la barra y se salta al soltar: saltar de verdad varias veces
                // por segundo daba tirones en la Mi Box.
                if (thumbnailsEnabled || event.nativeKeyEvent.repeatCount > 0) {
                    scrub(-step, snap = event.nativeKeyEvent.repeatCount == 0)
                } else {
                    seekDirectly(-step)
                }
                true
            }
            Key.DirectionRight, Key.MediaFastForward -> {
                val step = seekStep(event.nativeKeyEvent, forward = true)
                if (thumbnailsEnabled || event.nativeKeyEvent.repeatCount > 0) {
                    scrub(step, snap = event.nativeKeyEvent.repeatCount == 0)
                } else {
                    seekDirectly(step)
                }
                true
            }
            // ▼ con los controles a la vista baja a los iconos, sobre Subtítulos (lo que más se cambia); OK abre el
            // panel en esa columna. Menú o el botón de subtítulos del mando lo abren directamente.
            Key.DirectionDown -> {
                if (controlsVisible) controlFocus = 1
                showControls()
                true
            }
            Key.Menu, Key.Captions -> { openTracks(1); true }
            Key.DirectionUp, Key.Info -> { showControls(); true }
            else -> false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onBackKey(enabled = scrubMs != null) {
                scrubMs = null
                if (resumeAfterScrub) player?.play()
                showControls()
            }
            .onBackKey(enabled = controlFocus != null && !tracksOpen) {
                controlFocus = null
                showControls()
            }
            .onBackKey(enabled = tracksOpen) { tracksOpen = false }
            .onBackKey(enabled = syncOpen) { syncOpen = false }
            .onBackKey(enabled = nextUp is NextUpUiState.Showing && !tracksOpen && !syncOpen && scrubMs == null) {
                viewModel.dismissNextUp()
            }
            .focusRequester(focusRequester)
            .onKeyEvent(::handleKey)
            .focusable(),
    ) {
        player?.let { exoPlayer ->
            val displayModeRequest = remember(exoPlayer, viewModel.earlyFrameRate) {
                viewModel.earlyFrameRate?.let { rate ->
                    context.findActivity()?.let { activity -> EarlyDisplayModeRequest(activity, rate) }
                }
            }
            LaunchedEffect(displayModeRequest, exoPlayer) {
                displayModeRequest?.applyAndWait()
                viewModel.onEarlyDisplayModeReady(exoPlayer)
            }
            DisposableEffect(displayModeRequest) {
                onDispose { displayModeRequest?.restore() }
            }
            val playerView = remember(exoPlayer) {
                PlayerView(context).apply {
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                }
            }
            DisposableEffect(playerView, exoPlayer) {
                val matcher = ContentFrameRateMatcher(
                    playerView = playerView,
                    player = exoPlayer,
                    enabled = viewModel.matchContentFrameRate,
                    initialFrameRate = viewModel.earlyFrameRate,
                )
                matcher.attach()
                onDispose { matcher.detach() }
            }
            AndroidView(
                factory = { playerView },
                update = { view ->
                    view.player = exoPlayer
                    view.resizeMode = when (videoFit) {
                        com.shieldstream.tv.model.VideoFit.FIT -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        com.shieldstream.tv.model.VideoFit.ZOOM -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        com.shieldstream.tv.model.VideoFit.STRETCH -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                    view.videoSurfaceView?.let { surface ->
                        val (sx, sy) = when (videoFit) {
                            com.shieldstream.tv.model.VideoFit.FIT -> 1f to 1f
                            com.shieldstream.tv.model.VideoFit.ZOOM -> barScale to barScale
                            com.shieldstream.tv.model.VideoFit.STRETCH -> 1f to barScale
                        }
                        surface.scaleX = sx
                        surface.scaleY = sy
                    }
                    // Los subtítulos de la película no se pintan dentro del reproductor (solo ocupa la zona de la
                    // imagen: en películas panorámicas salían más pequeños y por encima de la banda negra), sino en
                    // EmbeddedSubtitleOverlay, a pantalla completa como el ejemplo de los ajustes.
                    view.subtitleView?.visibility = View.GONE
                },
                modifier = Modifier.fillMaxSize(),
            )
            val evaluatingExternal = (externalSubs as? ExternalSubsState.Results)?.evaluating == true
            // Con los controles a la vista los subtítulos suben por encima de la barra: antes, al pausar, quedaba un
            // texto encima de otro.
            // Como Netflix o Apple TV: suben con una transición corta, no de golpe.
            val lift by androidx.compose.animation.core.animateDpAsState(
                if (controlsVisible && state == PlayerUiState.Playing && !tracksOpen) SUBTITLE_LIFT else 0.dp,
                androidx.compose.animation.core.tween(220),
                label = "subtitleLift",
            )
            val subtitleLift = Modifier.padding(bottom = lift)
            if (activeExternal == null && !evaluatingExternal) {
                EmbeddedSubtitleOverlay(exoPlayer, subtitleAppearance, subtitleLift)
            }
            activeExternal?.let { ExternalSubtitleOverlay(exoPlayer, it, subtitleTiming, subtitleAppearance, subtitleLift) }
        }

        if (state == PlayerUiState.Playing) {
            AnimatedVisibility(visible = controlsVisible && !syncOpen, enter = fadeIn(), exit = fadeOut()) {
                ControlsOverlay(
                    title = title,
                    logoUrl = viewModel.logoUrl,
                    logoSubtitle = viewModel.logoSubtitle,
                    playback = playback,
                    scrubMs = scrubMs,
                    controlFocus = controlFocus,
                )
            }
            seekFeedback?.let {
                Text(
                    text = it,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        if (reconnecting && state == PlayerUiState.Playing) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = AppColors.Accent, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    text = localizedStringResource(StringsR.string.player_reconnecting),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        if (syncOpen && state == PlayerUiState.Playing) {
            SubtitleSyncBar(timing = subtitleTiming, status = syncStatus, modifier = Modifier.align(Alignment.TopCenter))
        }

        if (state == PlayerUiState.Playing && !syncOpen) {
            notice?.let {
                Text(
                    text = it,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }

        if (tracksOpen && state == PlayerUiState.Playing) {
            player?.let {
                TracksPanel(
                    player = it,
                    external = externalSubs,
                    onSearchExternal = { lang -> viewModel.searchExternalSubtitles(lang) },
                    onPickExternal = { sub -> viewModel.downloadExternalSubtitle(sub) },
                    onCloseExternal = { viewModel.resetExternalSubtitles() },
                    externalLabel = activeExternal?.label,
                    syncDetail = syncStatus.describe(texts).ifBlank { subtitleTiming.describe(texts) },
                    appearance = subtitleAppearance,
                    onAppearanceChange = viewModel::setSubtitleAppearance,
                    onExternalOff = { viewModel.disableExternalSubtitle() },
                    onManualSubtitleSelection = viewModel::onManualSubtitleSelection,
                    onOpenSync = {
                        tracksOpen = false
                        syncOpen = true
                    },
                    playbackSpeed = playbackSpeed,
                    videoFit = videoFit,
                    onCycleVideoFit = viewModel::cycleVideoFit,
                    cardStyle = tracksPanelCard,
                    videoInfo = videoInfo,
                    isEpisode = viewModel.isEpisode,
                    onCycleSpeed = viewModel::cyclePlaybackSpeed,
                    sleepTimer = sleepTimer,
                    sleepTimerRemainingMinutes = sleepTimerRemainingMinutes,
                    onCycleSleepTimer = viewModel::cycleSleepTimer,
                    onAudioSelected = viewModel::rememberAudio,
                    onSubtitleSelected = viewModel::rememberSubtitle,
                    onSubtitlesOff = viewModel::rememberSubtitlesOff,
                    sources = sourceOptions,
                    initialColumn = tracksColumn,
                    onPickSource = { index ->
                        tracksOpen = false
                        viewModel.pickSource(index)
                    },
                )
            }
        }

        val pillBottom by animateDpAsState(if (controlsVisible) 116.dp else 48.dp, label = "pillBottom")
        val pillModifier = Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = pillBottom)
        if (state == PlayerUiState.Playing && !tracksOpen) {
            (nextUp as? NextUpUiState.Showing)?.let { next ->
                val target = if (next.secondsLeft <= NEXT_FILL_SECONDS) 1f - next.secondsLeft / NEXT_FILL_SECONDS.toFloat() else 0f
                val fill by animateFloatAsState(target, animationSpec = tween(500, easing = LinearEasing), label = "nextFill")
                PlayerPill(localizedStringResource(StringsR.string.player_next_episode), AppIcons.SkipNext, fill, pillModifier)
            }
            if (skipVisible) {
                (skipPrompt as? SkipPromptUiState.Showing)?.let { skip ->
                    PlayerPill(skip.label, AppIcons.FastForward, null, pillModifier)
                }
            }
        }

        when (val s = state) {
            is PlayerUiState.Resolving -> StatusOverlay(title = title, message = s.message, loading = true)
            is PlayerUiState.Error -> StatusOverlay(
                title = title,
                message = s.message,
                loading = false,
                onRetry = viewModel::retry,
                onPickOther = if (viewModel.canPickOtherSource) viewModel::pickOtherSource else null,
            )
            PlayerUiState.Playing -> Unit
        }
    }
}

private const val NEXT_FILL_SECONDS = 10
private const val SKIP_VISIBLE_MS = 10_000L

// Paso de la búsqueda con ◀ ▶: el punto elegido se ajusta a múltiplos de 10 s.
private const val SCRUB_STEP_MS = 10_000L
/** Lo que se espera tras la última pulsación de ◀ ▶ para saltar y reproducir. */
private const val SCRUB_COMMIT_MS = 1_200L

@Composable
private fun PlayerPill(text: String, icon: ImageVector, fill: Float?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.62f))
            .drawBehind {
                if (fill != null && fill > 0f) drawRect(Color.White.copy(alpha = 0.28f), size = size.copy(width = size.width * fill))
            }
            .border(1.5.dp, Color.White.copy(alpha = 0.9f), shape)
            .padding(start = 14.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    }
}

/**
 * Paso de ◀ ▶. Al tocar, 10 s. Al mantener, avanza en continuo según el tiempo que llevas pulsando (no por
 * repeticiones, que cada mando manda a su ritmo): 30 s de película por segundo el primer segundo y medio, luego 75,
 * 150 y, a partir de 6 s, 300. Antes cada repetición saltaba 10, 30 y 60 s y se iba muy lejos sin poder afinar.
 */
internal fun holdSeekStepMs(repeatCount: Int, heldMs: Long, sinceLastMs: Long): Long {
    if (repeatCount == 0) return SCRUB_STEP_MS
    val filmSecondsPerSecond = when {
        heldMs < 1_500 -> 30L
        heldMs < 3_500 -> 75L
        heldMs < 6_000 -> 150L
        else -> 300L
    }
    return filmSecondsPerSecond * sinceLastMs.coerceIn(16L, 250L)
}

@Stable
private class PlaybackState {
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var bufferedMs by mutableLongStateOf(0L)
}

@Composable
private fun rememberPlaybackState(player: ExoPlayer?): PlaybackState {
    val state = remember { PlaybackState() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.isPlaying = isPlaying
            }

        }
        player?.addListener(listener)
        state.isPlaying = player?.isPlaying == true
        onDispose { player?.removeListener(listener) }
    }
    LaunchedEffect(player) {
        while (true) {
            player?.let {
                state.positionMs = it.currentPosition
                state.durationMs = it.duration.coerceAtLeast(0L)
                state.bufferedMs = it.bufferedPosition
            }
            delay(500)
        }
    }
    return state
}

@Composable
private fun ControlsOverlay(
    title: String,
    logoUrl: String?,
    logoSubtitle: String,
    playback: PlaybackState,
    scrubMs: Long?,
    controlFocus: Int?,
) {
    val shownMs = scrubMs ?: playback.positionMs
    // Con el cursor en los iconos la barra se apaga: ◀ ▶ ya no mueven la película.
    val barActive = controlFocus == null
    val timeColor = if (barActive) Color.White else AppColors.TextSecondary
    Box(Modifier.fillMaxSize()) {
        // Oscuro hasta pasar el episodio, que va bajo el logo, y luego se desvanece: sobre escenas claras no se leía.
        Box(
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.85f),
                        0.52f to Color.Black.copy(alpha = 0.6f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 48.dp, top = 28.dp, end = 48.dp),
        ) {
            // Como Prime: el logo del título en vez de texto, y debajo solo el episodio. Sin logo (o si no carga), el
            // título escrito. La información técnica (1080p, HDR, HW…) está en el panel de Reproducción.
            var logoFailed by remember(logoUrl) { mutableStateOf(false) }
            if (logoUrl != null && !logoFailed) {
                coil.compose.AsyncImage(
                    model = logoUrl,
                    contentDescription = title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    onError = { logoFailed = true },
                    modifier = Modifier.heightIn(max = 64.dp).widthIn(max = 300.dp),
                )
                if (logoSubtitle.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = logoSubtitle,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                .padding(start = 48.dp, end = 48.dp, top = 60.dp, bottom = 28.dp),
        ) {
            // Tiempos a los lados de la barra: lo que llevas y lo que queda.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTime(shownMs),
                    color = timeColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.widthIn(min = 64.dp),
                )
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f)) { SeekBar(playback, shownMs, active = barActive) }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = if (playback.durationMs > 0) "-" + formatTime(playback.durationMs - shownMs) else "",
                    color = timeColor,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.widthIn(min = 64.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            // Debajo, sin textos de ayuda: el estado (play/pausa) y los iconos de audio, subtítulos y reproducción.
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Play/pausa: se puede elegir como los otros iconos (◀ desde Audio) y OK pausa o sigue.
                ControlIcon(
                    if (playback.isPlaying) AppIcons.Pause else AppIcons.Play,
                    if (playback.isPlaying) localizedStringResource(StringsR.string.player_pause) else localizedStringResource(StringsR.string.player_play),
                    controlFocus == PLAY_FOCUS,
                )
                Spacer(Modifier.width(24.dp))
                ControlIcon(LineIcons.Audio, "Audio", controlFocus == 0)
                Spacer(Modifier.width(10.dp))
                ControlIcon(LineIcons.Subtitles, localizedStringResource(StringsR.string.player_subtitles), controlFocus == 1)
                Spacer(Modifier.width(10.dp))
                ControlIcon(LineIcons.Settings, localizedStringResource(StringsR.string.player_playback), controlFocus == 2)
            }
        }
    }
}

/** Icono de abajo: gris; con el cursor, verde sobre el velo, como el resto de la app. */
@Composable
private fun ControlIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, focused: Boolean) {
    Box(
        Modifier
            .size(44.dp)
            .background(if (focused) FocusStyle.Fill else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (focused) FocusStyle.Content else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(26.dp),
        )
    }
}

/** Cuánto suben los subtítulos con los controles a la vista (barra, iconos y margen). */
private val SUBTITLE_LIFT = 118.dp
private const val CONTROL_ICONS = 3
/** El play/pausa, a la izquierda de Audio (0). */
private const val PLAY_FOCUS = -1

/**
 * Fraction of [durationMs] covered by [ms], or null while the duration is unknown (0 or less).
 * Without this guard an unknown duration made any position render as a full bar.
 */
internal fun seekFraction(ms: Long, durationMs: Long): Float? =
    if (durationMs > 0) (ms.toFloat() / durationMs).coerceIn(0f, 1f) else null

@Composable
private fun SeekBar(playback: PlaybackState, positionMs: Long, active: Boolean = true) {
    val played = seekFraction(positionMs, playback.durationMs)
    val buffered = seekFraction(playback.bufferedMs, playback.durationMs)
    BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
        // Barra fina; lo visto en blanco y solo el punto en verde (el punto es lo que mueves).
        // Sin el cursor (está en los iconos): más fina, apagada y sin punto verde.
        val h = if (active) 3.dp else 2.dp
        val dim = if (active) 1f else 0.5f
        Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.2f * dim)))
        if (played != null && buffered != null) {
            Box(Modifier.fillMaxWidth(buffered).height(h).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.35f * dim)))
            Box(Modifier.fillMaxWidth(played).height(h).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.9f * dim)))
            if (active) {
                Box(
                    Modifier
                        .offset(x = maxWidth * played - 6.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(AppColors.Accent),
                )
            }
        }
    }
}

@Composable
private fun StatusOverlay(
    title: String,
    message: String,
    loading: Boolean,
    onRetry: () -> Unit = {},
    onPickOther: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
        }
        if (loading) {
            CircularProgressIndicator(color = AppColors.Accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(16.dp))
        }
        Text(
            text = message,
            color = AppColors.TextSecondary,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 640.dp),
        )
        if (!loading) {
            val retryFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { retryFocus.requestFocus() }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvButton(
                    text = localizedStringResource(StringsR.string.player_retry),
                    onClick = onRetry,
                    modifier = Modifier.focusRequester(retryFocus),
                    variant = TvButtonVariant.Primary,
                )
                if (onPickOther != null) {
                    TvButton(text = localizedStringResource(StringsR.string.player_pick_other_source), onClick = onPickOther)
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

