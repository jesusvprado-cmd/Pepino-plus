package com.shieldstream.tv.player

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.Texts
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.shieldstream.tv.domain.CarriedSleepTimer
import com.shieldstream.tv.domain.ResolveState
import com.shieldstream.tv.domain.ResolveStreamUseCase
import com.shieldstream.tv.domain.SelectedContentHolder
import com.shieldstream.tv.domain.SkipSegments
import com.shieldstream.tv.domain.SkipSegmentsRepository
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.domain.SettingsRepository
import com.shieldstream.tv.domain.SubtitleRepository
import com.shieldstream.tv.domain.WatchProgressRepository
import com.shieldstream.tv.domain.ScrobbleAction
import com.shieldstream.tv.domain.TrackMemoryRepository
import com.shieldstream.tv.model.TrackChoice
import com.shieldstream.tv.model.bestMatch
import com.shieldstream.tv.domain.TraktRepository
import com.shieldstream.tv.media.AudioOutputSwitch
import com.shieldstream.tv.media.EncodedAudio
import com.shieldstream.tv.media.Media3Factory
import com.shieldstream.tv.media.PlaybackPolicyProvider
import com.shieldstream.tv.media.VideoFormatInspector
import androidx.media3.common.PlaybackException
import com.shieldstream.tv.model.ExternalSubtitle
import com.shieldstream.tv.model.PlaybackVideoInfo
import com.shieldstream.tv.model.SubtitleAppearance
import com.shieldstream.tv.model.SubtitlePreference
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PlayerUiState {
    data class Resolving(val message: String, val attempt: Int, val total: Int) : PlayerUiState
    data object Playing : PlayerUiState
    data class Error(val message: String) : PlayerUiState
}

/** Una fuente de la cola en el panel del reproductor. */
data class PlayerSourceOption(val index: Int, val title: String, val detail: String, val current: Boolean)

internal fun formatSourceSize(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) String.format(java.util.Locale.US, "%.1f GB", gb) else String.format(java.util.Locale.US, "%.0f MB", gb * 1024)
}

sealed interface SkipPromptUiState {
    data object Hidden : SkipPromptUiState
    data class Showing(val label: String, val targetMs: Long) : SkipPromptUiState
}

sealed interface NextUpUiState {
    data object Hidden : NextUpUiState
    data class Showing(val label: String, val secondsLeft: Int) : NextUpUiState
}

/** Opciones del temporizador de apagado del reproductor. */
sealed interface SleepTimer {
    data object Off : SleepTimer
    data class Minutes(val minutes: Int) : SleepTimer
    data object EndOfEpisode : SleepTimer
}

@OptIn(UnstableApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val media3Factory: Media3Factory,
    private val playbackPolicies: PlaybackPolicyProvider,
    private val resolveStreamUseCase: ResolveStreamUseCase,
    private val settings: SettingsRepository,
    profiles: ProfileRepository,
    private val holder: SelectedContentHolder,
    private val watchProgress: WatchProgressRepository,
    private val subtitles: SubtitleRepository,
    private val trakt: TraktRepository,
    private val skipSegmentsRepository: SkipSegmentsRepository,
    private val trackMemory: TrackMemoryRepository,
    private val texts: Texts,
    private val rejections: com.shieldstream.tv.domain.SourceRejectionRepository,
    private val sessions: PlaybackSessions,
) : ViewModel() {

    private val _player = MutableStateFlow<ExoPlayer?>(null)
    val player: StateFlow<ExoPlayer?> = _player.asStateFlow()

    private val _videoInfo = MutableStateFlow<PlaybackVideoInfo?>(null)
    val videoInfo: StateFlow<PlaybackVideoInfo?> = _videoInfo.asStateFlow()

    private val _uiState = MutableStateFlow<PlayerUiState>(PlayerUiState.Resolving(texts.get(StringsR.string.player_preparing), 1, 1))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val playbackSnapshot = holder.playback.value
    private val queueSnapshot = playbackSnapshot?.sources.orEmpty()
    private val mediaSnapshot = playbackSnapshot?.media
    /** Es un episodio de serie (no una película): cambia textos como «Atrás para volver al episodio». */
    val isEpisode: Boolean = mediaSnapshot?.episode != null
    val title: StateFlow<String> = MutableStateFlow(playbackSnapshot?.label.orEmpty()).asStateFlow()

    /** Logo del título para la cabecera; debajo va solo el episodio («T1 E3 · Nombre»), si lo hay. */
    val logoUrl: String? = playbackSnapshot?.logoUrl
    val logoSubtitle: String = run {
        val label = playbackSnapshot?.label.orEmpty()
        val name = playbackSnapshot?.media?.title
        if (name != null && label.startsWith("$name · ")) label.removePrefix("$name · ") else ""
    }

    val seekThumbnails: StateFlow<Boolean> = combine(
        settings.deviceOptimization,
        settings.maxBufferSeconds,
        settings.seekThumbnails,
    ) { optimization, buffer, thumbnails ->
        playbackPolicies.resolve(optimization, buffer, thumbnails).seekThumbnails
    }.stateIn(viewModelScope, SharingStarted.Eagerly, playbackPolicies.automatic().seekThumbnails)

    private val progressKey: String? = playbackSnapshot?.progressKey

    private var segments: SkipSegments = SkipSegments.NONE
    private var segmentsJob: Job? = null
    private val autoSkipped = mutableSetOf<String>()
    private var prefetched = false
    private var nextUpShownAt = -1L
    private val _skipPrompt = MutableStateFlow<SkipPromptUiState>(SkipPromptUiState.Hidden)
    val skipPrompt: StateFlow<SkipPromptUiState> = _skipPrompt.asStateFlow()
    private val nextSnapshot = playbackSnapshot?.next
    private val _nextUp = MutableStateFlow<NextUpUiState>(NextUpUiState.Hidden)
    val nextUp: StateFlow<NextUpUiState> = _nextUp.asStateFlow()
    private val _goNext = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val goNext: SharedFlow<Unit> = _goNext.asSharedFlow()

    private val _closeRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** «Para» desde el Asistente o el móvil: se cierra el reproductor. */
    val closeRequests: SharedFlow<Unit> = _closeRequests.asSharedFlow()

    private val _backToSources = MutableSharedFlow<Unit>(replay = 1)

    /** Se cierra el reproductor para elegir otra fuente (la elegida a mano falló y no se cambia sola). */
    val backToSources: SharedFlow<Unit> = _backToSources.asSharedFlow()

    /**
     * La fuente no se puede reproducir. Si se eligió a mano con el cambio automático desactivado, no se prueba otra:
     * se cierra y la ficha vuelve a abrir la lista con el motivo. Si no, la pantalla de error de siempre.
     */
    private fun sourceFailed(message: String) {
        if (playbackSnapshot?.manualPick == true) {
            Log.i("PlayerVM", "Fuente elegida a mano falló, vuelta a la lista: $message")
            holder.reportPickedSourceFailed(message.lineSequence().lastOrNull { it.isNotBlank() } ?: message)
            _backToSources.tryEmit(Unit)
        } else {
            _uiState.value = PlayerUiState.Error(message)
        }
    }

    /** Se puede volver a la ficha a elegir fuente (una descarga del disco no tiene lista). */
    val canPickOtherSource: Boolean = queueSnapshot.isNotEmpty() && queueSnapshot.none { it.directUrl?.startsWith("file:") == true }

    /** Desde la pantalla de error: se cierra el reproductor y la ficha abre la lista de fuentes. */
    fun pickOtherSource() {
        val message = (_uiState.value as? PlayerUiState.Error)?.message ?: return
        if (!canPickOtherSource) return
        holder.reportPickedSourceFailed(message.lineSequence().lastOrNull { it.isNotBlank() } ?: message)
        _backToSources.tryEmit(Unit)
    }

    /** Desde la pantalla de error: si se cortó a medias, la misma fuente y el mismo punto; si no, la cola entera. */
    fun retry() {
        if (_uiState.value !is PlayerUiState.Error || queueSnapshot.isEmpty()) return
        cancelRecovery()
        recovery.reset()
        playbackRetries = 0
        val player = _player.value
        val index = currentQueueIndex.value.takeIf { it >= 0 && resolvedUrl != null }
        if (index != null) manualSwitchPositionMs = (player?.currentPosition ?: resumePositionMs).takeIf { it > 0 }
        _uiState.value = PlayerUiState.Resolving(texts.get(StringsR.string.player_preparing), (index ?: 0) + 1, queueSnapshot.size)
        player?.let(::release)
        _player.value = null
        resolvedUrl = null
        playFrom(index ?: 0)
    }

    private val recovery = PlaybackRecovery()
    private var recoveryJob: Job? = null
    private val _reconnecting = MutableStateFlow(false)

    /** Se ha cortado y se está reintentando: la pantalla lo dice en vez de quedarse parada. */
    val reconnecting: StateFlow<Boolean> = _reconnecting.asStateFlow()

    private fun cancelRecovery() {
        recoveryJob?.cancel()
        recoveryJob = null
        _reconnecting.value = false
    }

    /**
     * Corte con la reproducción ya empezada: se reintenta varias veces en el mismo punto y, si hace falta, con un
     * enlace nuevo de la misma fuente (caducan tras un rato en pausa). No se toca playWhenReady: lo que estaba en
     * pausa sigue en pausa. False si ya no quedan intentos.
     */
    private fun recover(player: ExoPlayer, error: PlaybackException): Boolean {
        val step = recovery.next(error.errorCode, player.currentPosition) ?: return false
        recoveryJob?.cancel()
        _reconnecting.value = true
        recoveryJob = viewModelScope.launch {
            delay(step.delayMs)
            val fresh = if (step.refreshLink) refreshedLink() else null
            if (_player.value !== player) return@launch
            if (fresh != null) {
                resolvedUrl = fresh
                player.setMediaItem(buildMediaItem(fresh), player.currentPosition)
            }
            player.prepare()
        }
        return true
    }

    /** Otro enlace de la fuente que suena, o null si ahora no se puede conseguir (se sigue con el que había). */
    private suspend fun refreshedLink(): String? {
        val source = queueSnapshot.getOrNull(currentQueueIndex.value) ?: return null
        var url: String? = null
        resolveStreamUseCase(source).collect { if (it is ResolveState.Ready) url = it.url }
        return url
    }

    private var nextUpDismissed = false
    private var wentNext = false
    private val autoNext: StateFlow<Boolean> = settings.autoNextEpisode.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Formato de imagen: con bandas, ampliado (recorta) o estirado. Se guarda para lo siguiente que se vea. */
    val videoFit: StateFlow<com.shieldstream.tv.model.VideoFit> = settings.videoFit
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.shieldstream.tv.model.VideoFit.FIT)

    fun cycleVideoFit() {
        val next = videoFit.value.next()
        viewModelScope.launch { settings.setVideoFit(next) }
    }
    private val autoSkipIntro: StateFlow<Boolean> = settings.autoSkipIntro.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // --- Castellano de verdad ---------------------------------------------------------------------------
    private val spanishOnly = profiles.active.value.spanishOnlySources
    private val spanishFirst = profiles.active.value.spanishFirst || spanishOnly
    private val subtitlePreference = profiles.active.value.subtitlePreference
    /** Clave estable del título para recordar audio/subtítulos (la misma en todos los episodios). */
    // Misma clave para todos los episodios: el IMDb de la serie o, si falta, su título (la etiqueta incluye el episodio).
    private val trackMemoryKey = mediaSnapshot?.let { it.imdbId ?: "${it.type.name}:${it.title}" } ?: playbackSnapshot?.label
    private val _subtitleAppearance = MutableStateFlow(profiles.active.value.subtitleAppearance)
    val subtitleAppearance: StateFlow<SubtitleAppearance> = _subtitleAppearance.asStateFlow()
    val tracksPanelCard: StateFlow<Boolean> = settings.tracksPanelCard.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val experimentalSubtitleSync = profiles.active.value.experimentalSubtitleSync
    val matchContentFrameRate = profiles.active.value.matchContentFrameRate
    private val frameRateProbe = EarlyFrameRateProbe(media3Factory.dataSourceFactory)
    var earlyFrameRate: Float? = null
        private set

    private var started = false
    private var playbackVisible = true
    private var playerGeneration = 0L
    private var playerCreationJob: Job? = null
    private var earlyPreparationPending: ExoPlayer? = null
    private var trackSelectionToRestore: TrackSelectionParameters? = null
    private var resolvedUrl: String? = null
    private var playingFileName: String? = null
    private var currentSourceId: String? = null
    /** Cambio de fuente desde el panel: la nueva empieza en este punto exacto (no en el último progreso guardado). */
    private var manualSwitchPositionMs: Long? = null
    private val currentQueueIndex = MutableStateFlow(-1)

    /** Fuentes de la cola para el panel (pestaña «Fuente»), con la que suena marcada. */
    val sourceOptions: StateFlow<List<PlayerSourceOption>> = currentQueueIndex
        .map { current -> queueSnapshot.mapIndexed { index, s -> s.toOption(index, current == index) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private var resumePositionMs = 0L

    private var playbackRetries = 0
    private var rememberedTracksApplied = false
    /** Con velocidad != 1x se fuerza PCM (sin passthrough) para que ExoPlayer pueda aplicarla. */
    private var forcePcmAudio = false
    private var audioOutput = AudioOutputSwitch()
    private var audioSwitchJob: Job? = null

    private var saverJob: Job? = null

    private val sourceFailover = SourceFailoverController(
        queue = queueSnapshot,
        resolveStreamUseCase = resolveStreamUseCase,
        texts = texts,
        spanishOnly = spanishOnly,
        spanishFirst = spanishFirst,
    )

    private val subtitleCoordinator = SubtitleCoordinator(
        scope = viewModelScope,
        subtitles = subtitles,
        subtitlePreference = subtitlePreference,
        texts = texts,
        media = { mediaSnapshot },
        playingFileName = { playingFileName },
        sourceUrl = { resolvedUrl },
        player = { _player.value },
        notify = { _notice.value = it },
        referenceReader = Media3EmbeddedReferenceReader(media3Factory.dataSourceFactory),
        experimentalSyncEnabled = experimentalSubtitleSync,
        rememberedSubtitle = { trackMemoryKey?.let(trackMemory::subtitle)?.let(TrackChoice::decode) },
        rememberedTiming = { trackMemoryKey?.let(trackMemory::subtitleTiming) },
        saveTiming = { value -> trackMemoryKey?.let { trackMemory.saveSubtitleTiming(it, value) } },
    )
    val externalSubs: StateFlow<ExternalSubsState> = subtitleCoordinator.externalSubs
    val activeExternal: StateFlow<ActiveExternalSubtitle?> = subtitleCoordinator.activeExternal
    val subtitleTiming: StateFlow<SubtitleTiming> = subtitleCoordinator.subtitleTiming
    val syncStatus: StateFlow<SyncStatus> = subtitleCoordinator.syncStatus

    fun start() {
        if (started) return
        started = true
        trace("player_opened")
        holder.consumeSleepTimer(mediaSnapshot?.season, mediaSnapshot?.episode)?.let {
            setSleepTimer(SleepTimer.Minutes(it.minutes), it.remainingMs().coerceAtLeast(MIN_CARRIED_TIMER_MS))
        }

        val queue = queueSnapshot
        if (queue.isEmpty()) {
            _uiState.value = PlayerUiState.Error(texts.get(StringsR.string.player_no_source_selected))
            return
        }
        loadSegments()
        playFrom(0)
    }

    private fun loadSegments() {
        val m = mediaSnapshot ?: return
        val imdb = m.imdbId ?: return
        val season = m.season ?: return
        val episode = m.episode ?: return
        viewModelScope.launch {
            segments = skipSegmentsRepository.episode(imdb, season, episode)
            autoSkipped.clear()
        }
    }

    private fun playFrom(from: Int) {
        viewModelScope.launch {
            sourceFailover.resolve(from).collect { event ->
                when (event) {
                    is SourceResolutionEvent.Resolving -> {
                        _uiState.value = PlayerUiState.Resolving(event.message, event.attempt, event.total)
                    }
                    is SourceResolutionEvent.Ready -> onSourceReady(event)
                    is SourceResolutionEvent.Fallback -> {
                        _notice.value = event.notice
                        playFrom(event.index)
                    }
                    is SourceResolutionEvent.Error -> sourceFailed(event.message)
                }
            }
        }
    }

    private fun onSourceReady(event: SourceResolutionEvent.Ready) {
        trace("source_resolved", "attempt=${event.index + 1}")
        resolvedUrl = event.url
        subtitleCoordinator.onNewSource()
        val source = event.source
        Log.i("PlayerVM", "Fuente ${event.index + 1}/${queueSnapshot.size}: ${(source.fileName ?: source.title).take(120)}")
        playingFileName = source.fileName ?: source.title
        // Se guarda la fuente entera (archivo, título, tamaño), no solo su id, que en algunos addons cambia cada vez.
        currentSourceId = com.shieldstream.tv.model.SourcePick.encode(source)
        val sameSource = currentQueueIndex.value == event.index
        currentQueueIndex.value = event.index
        val resumeAt = manualSwitchPositionMs?.also { manualSwitchPositionMs = null } ?: savedResumePosition()
        trackSelectionToRestore = null // Es otra fuente: las pistas de la anterior no aplican.
        launchPlayer(event.url, startPositionMs = resumeAt)
        if (resumeAt > 0) _notice.value = texts.get(StringsR.string.player_resume_from, formatTime(resumeAt))
        // Si no es la primera de la cola es que alguna falló: se dice a cuál se ha pasado (calidad, HDR, idioma).
        if (event.index > 0 && !sameSource) _notice.value = texts.get(StringsR.string.player_switched_source, describeSource(source))
        _uiState.value = PlayerUiState.Playing
        startProgressSaver()
        startSegmentsWatcher()
    }

    /**
     * Cambio de fuente a mano sin salir: sigue en el mismo minuto con la elegida (y tus pistas, que se reaplican). La
     * que dejas se apunta como «no me convenció» para este título, igual que al cambiarla desde la ficha.
     */
    fun pickSource(index: Int) {
        val p = _player.value ?: return
        if (index == currentQueueIndex.value || index !in queueSnapshot.indices) return
        val chosen = queueSnapshot[index]
        val previous = currentSourceId
        val key = progressKey
        if (previous != null && key != null && !com.shieldstream.tv.model.SourcePick.matches(previous, chosen)) {
            val titleKey = com.shieldstream.tv.domain.SourceRejectionRepository.titleKeyOf(key)
            rejections.setRejected(titleKey, com.shieldstream.tv.model.SourcePick.afterSwitch(rejections.rejected(titleKey), previous, chosen))
        }
        manualSwitchPositionMs = p.currentPosition
        switchSource(p, SourceFailoverAction.SwitchSource(index, texts.get(StringsR.string.player_switching_source)), savePosition = true)
    }

    private fun com.shieldstream.tv.model.StreamSource.toOption(index: Int, current: Boolean) = PlayerSourceOption(
        index = index,
        title = describeSource(this),
        detail = listOfNotNull(
            sizeBytes.takeIf { it > 0 }?.let(::formatSourceSize),
            provider.takeIf { it.isNotBlank() },
            texts.get(StringsR.string.player_source_instant).takeIf { isCached || directUrl != null },
        ).joinToString(" · ").ifBlank { title.take(60) },
        current = current,
    )

    fun clearNotice() {
        _notice.value = null
    }

    private fun describeSource(source: com.shieldstream.tv.model.StreamSource): String = listOfNotNull(
        source.quality.label.takeIf { source.quality != com.shieldstream.tv.model.Quality.UNKNOWN },
        source.hdrType.label.takeIf { source.isHdr },
        texts.get(StringsR.string.player_castellano).takeIf { source.advertisesSpanishAudio },
    ).joinToString(" · ").ifBlank { source.title.take(40) }

    /** Guarda la pista entera (idioma, nombre, formato), no solo el idioma: castellano y latino son los dos «es». */
    fun rememberAudio(format: Format) {
        val key = trackMemoryKey ?: return
        trackMemory.saveAudio(key, format.toTrackChoice(C.TRACK_TYPE_AUDIO, _player.value?.currentTracks).encode())
    }

    fun rememberSubtitle(format: Format) {
        val key = trackMemoryKey ?: return
        trackMemory.saveSubtitle(key, format.toTrackChoice(C.TRACK_TYPE_TEXT, _player.value?.currentTracks).encode())
    }

    fun rememberSubtitlesOff() {
        trackMemoryKey?.let(trackMemory::saveSubtitlesOff)
    }

    // --- Velocidad y temporizador de apagado -------------------------------------------------------------
    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    /** Pasa a la siguiente velocidad (1x → 1,25x → 1,5x → 2x → 0,75x → 1x). */
    fun cyclePlaybackSpeed() {
        val next = PLAYBACK_SPEEDS[(PLAYBACK_SPEEDS.indexOf(_playbackSpeed.value) + 1) % PLAYBACK_SPEEDS.size]
        _playbackSpeed.value = next
        // Sin reproductor todavía: se crea ya con esta velocidad (y en PCM si no es 1x).
        val player = _player.value ?: return
        player.setPlaybackSpeed(next)
        maybeSwitchAudioModeForSpeed(player)
    }

    /**
     * Con audio directo (Dolby/DTS al amplificador) el reloj lo marca el audio y la velocidad no se aplica: hay que
     * decodificar a PCM. Solo se recrea el reproductor si el audio actual es de ese tipo; con AAC/Opus/PCM basta con
     * setPlaybackSpeed. Al volver a 1x se recupera el audio directo (surround).
     */
    private fun maybeSwitchAudioModeForSpeed(player: ExoPlayer) {
        val wantsPcm = _playbackSpeed.value != 1f
        if (wantsPcm == forcePcmAudio) return
        val audioMime = player.audioFormat?.sampleMimeType ?: player.currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.let { group -> (0 until group.length).firstOrNull(group::isTrackSelected)?.let { group.getTrackFormat(it).sampleMimeType } }
        if (!EncodedAudio.isPassthroughCapable(audioMime)) return
        if (wantsPcm) _notice.value = texts.get(StringsR.string.player_speed_stereo_notice)
        switchAudioOutput(player, wantsPcm)
    }

    /**
     * Cambia entre audio directo y PCM sin recrear el reproductor: se cambia la salida y se desactiva y reactiva
     * solo la pista de audio, para que el decodificador de audio se vuelva a montar. El vídeo sigue; como mucho hay
     * un instante sin sonido.
     */
    private fun switchAudioOutput(player: ExoPlayer, pcm: Boolean) {
        forcePcmAudio = pcm
        audioOutput.pcmOnly = pcm
        audioSwitchJob?.cancel()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        audioSwitchJob = viewModelScope.launch {
            // Tiene que dar tiempo a que el hilo de reproducción aplique la desactivación antes de reactivar.
            delay(AUDIO_SWITCH_GAP_MS)
            if (_player.value !== player) return@launch
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .build()
        }
    }

    private val _sleepTimer = MutableStateFlow<SleepTimer>(SleepTimer.Off)
    val sleepTimer: StateFlow<SleepTimer> = _sleepTimer.asStateFlow()
    /** Minutos que quedan, redondeados hacia arriba (null si no hay cuenta atrás). */
    private val _sleepTimerRemainingMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingMinutes: StateFlow<Int?> = _sleepTimerRemainingMinutes.asStateFlow()
    private var sleepTimerJob: Job? = null
    private var sleepDeadlineNs = 0L
    private val _sleepTimerFinished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sleepTimerFinished: SharedFlow<Unit> = _sleepTimerFinished.asSharedFlow()

    /** Pasa a la siguiente opción (desactivado → 15 → 30 → 45 → 60 → 90 → fin del episodio → desactivado). */
    fun cycleSleepTimer() {
        val next = when (val current = _sleepTimer.value) {
            SleepTimer.Off -> SleepTimer.Minutes(15)
            is SleepTimer.Minutes -> when (current.minutes) {
                15 -> SleepTimer.Minutes(30)
                30 -> SleepTimer.Minutes(45)
                45 -> SleepTimer.Minutes(60)
                60 -> SleepTimer.Minutes(90)
                else -> SleepTimer.EndOfEpisode
            }
            SleepTimer.EndOfEpisode -> SleepTimer.Off
        }
        setSleepTimer(next)
    }

    private fun setSleepTimer(timer: SleepTimer, remainingMs: Long? = null) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimer.value = timer
        when (timer) {
            SleepTimer.Off, SleepTimer.EndOfEpisode -> _sleepTimerRemainingMinutes.value = null
            is SleepTimer.Minutes -> {
                val total = remainingMs ?: (timer.minutes * 60_000L)
                sleepDeadlineNs = System.nanoTime() + total * 1_000_000
                _sleepTimerRemainingMinutes.value = ((total + 59_999L) / 60_000L).toInt()
                sleepTimerJob = viewModelScope.launch {
                    var remaining = total
                    while (isActive && remaining > 0) {
                        val step = minOf(remaining, 5_000L)
                        delay(step)
                        remaining -= step
                        val minutesLeft = ((remaining + 59_999L) / 60_000L).toInt()
                        if (minutesLeft != _sleepTimerRemainingMinutes.value) {
                            _sleepTimerRemainingMinutes.value = minutesLeft
                        }
                    }
                    if (isActive) finishSleepTimer()
                }
            }
        }
    }

    /** Para la reproducción y avisa a la pantalla para volver a Inicio. */
    private fun finishSleepTimer() {
        if (_sleepTimer.value == SleepTimer.Off) return
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimer.value = SleepTimer.Off
        _sleepTimerRemainingMinutes.value = null
        _player.value?.pause()
        _notice.value = texts.get(StringsR.string.player_sleep_timer_paused)
        _sleepTimerFinished.tryEmit(Unit)
    }

    // -----------------------------------------------------------------------
    // -----------------------------------------------------------------------

    fun searchExternalSubtitles(language: String) = subtitleCoordinator.search(language)

    fun downloadExternalSubtitle(item: ExternalSubtitle) {
        // Un subtítulo descargado también se recuerda: al reanudar se vuelve a bajar el mismo.
        trackMemoryKey?.let { trackMemory.saveSubtitle(it, TrackChoice.External(item).encode()) }
        subtitleCoordinator.download(item)
    }

    fun resetExternalSubtitles() = subtitleCoordinator.reset()

    fun onManualSubtitleSelection() = subtitleCoordinator.onManualSubtitleSelection()

    fun disableExternalSubtitle() = subtitleCoordinator.disable()

    fun adjustSubtitleOffset(deltaMs: Long) = subtitleCoordinator.adjustOffset(deltaMs)

    fun setSubtitleAppearance(appearance: SubtitleAppearance) {
        val normalized = appearance.normalized()
        _subtitleAppearance.value = normalized
        viewModelScope.launch { settings.setSubtitleAppearance(normalized) }
    }

    fun autoSyncNow() = subtitleCoordinator.autoSyncNow()

    /** Con el título, el episodio y la carátula, que es lo que enseña el mando del móvil. */
    private fun buildMediaItem(url: String): MediaItem = MediaItem.Builder()
        .setUri(url)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(if (logoSubtitle.isEmpty()) title.value else mediaSnapshot?.title)
                .setArtist(logoSubtitle.ifEmpty { null })
                .setArtworkUri(playbackSnapshot?.posterUrl?.toUri())
                .build(),
        )
        .build()

    private var closeSession: (() -> Unit)? = null

    /** Sin sesión se ve igual (solo no se maneja desde fuera): si el sistema no deja abrirla, no se corta nada. */
    private fun openSession(player: ExoPlayer) {
        closeSession?.invoke()
        closeSession = runCatching {
            sessions.open(player, onNext = nextSnapshot?.let { { playNextNow() } }, onStop = { _closeRequests.tryEmit(Unit) })
        }.onFailure { Log.w("PlayerVM", "Sin sesión multimedia: ${it.message}") }.getOrNull()
    }

    /** La sesión se cierra antes que su reproductor. */
    private fun release(player: ExoPlayer) {
        closeSession?.invoke()
        closeSession = null
        player.release()
    }

    // -----------------------------------------------------------------------
    // Progreso y ciclo de vida
    // -----------------------------------------------------------------------

    private fun savedResumePosition(): Long {
        if (playbackSnapshot?.fromStart == true) return 0L
        val key = progressKey ?: return 0L
        return watchProgress.get(key)?.takeIf { it.isResumable }?.positionMs ?: 0L
    }

    private fun startSegmentsWatcher() {
        if (segmentsJob?.isActive == true) return
        segmentsJob = viewModelScope.launch {
            while (isActive) {
                delay(500)
                val p = _player.value ?: continue
                val duration = p.duration
                val position = p.currentPosition
                if (duration <= 0) continue
                updateSkipPrompt(position)
                updateNextUp(position, duration)
            }
        }
    }

    private fun updateSkipPrompt(position: Long) {
        val recap = segments.recap
        val intro = segments.intro
        if (autoSkipIntro.value) {
            // Cada tramo se salta solo una vez: si alguien vuelve atrás a propósito, se le deja verlo.
            val auto = listOfNotNull(recap?.let { "recap" to it }, intro?.let { "intro" to it })
                .firstOrNull { (name, seg) -> position in seg && seg.endMs - position > 2_000 && name !in autoSkipped }
            if (auto != null) {
                val (name, seg) = auto
                autoSkipped += name
                _player.value?.seekTo(seg.endMs)
                _notice.value = texts.get(if (name == "recap") StringsR.string.player_recap_skipped else StringsR.string.player_intro_skipped)
                if (_skipPrompt.value != SkipPromptUiState.Hidden) _skipPrompt.value = SkipPromptUiState.Hidden
                return
            }
        }
        val prompt = when {
            recap != null && position in recap && recap.endMs - position > 2_000 ->
                SkipPromptUiState.Showing(texts.get(StringsR.string.player_skip_recap), recap.endMs)
            intro != null && position in intro && intro.endMs - position > 2_000 ->
                SkipPromptUiState.Showing(texts.get(StringsR.string.player_skip_intro), intro.endMs)
            else -> SkipPromptUiState.Hidden
        }
        if (prompt != _skipPrompt.value) _skipPrompt.value = prompt
    }

    private fun updateNextUp(position: Long, duration: Long) {
        val next = nextSnapshot
        if (next == null || !autoNext.value || duration <= MIN_EPISODE_MS || wentNext) {
            _nextUp.value = NextUpUiState.Hidden
            return
        }
        val s = segments
        val outro = s.outro?.takeIf { it.startMs < duration }
        val post = s.postCredits?.takeIf { it.startMs < duration }
        val outroEnd = outro?.endMs?.coerceAtMost(duration)
        val (cardFrom, autoAt) = when {
            post != null -> maxOf(post.endMs.coerceAtMost(duration), outro?.startMs ?: 0L) to duration
            outro != null && duration - outroEnd!! <= AFTER_CREDITS_SLACK_MS ->
                outro.startMs to minOf(outro.startMs + NEXT_UP_COUNTDOWN_MS, duration)
            outro != null -> outro.startMs to duration
            else -> duration - maxOf(duration / 100, NEXT_UP_FALLBACK_MIN_MS) to duration
        }
        if (position < cardFrom) {
            nextUpDismissed = false
            nextUpShownAt = -1L
            _nextUp.value = NextUpUiState.Hidden
            return
        }
        if (nextUpDismissed) {
            _nextUp.value = NextUpUiState.Hidden
            return
        }
        if (nextUpShownAt < 0) nextUpShownAt = position
        val goAt = if (autoAt < duration) minOf(maxOf(autoAt, nextUpShownAt + NEXT_UP_COUNTDOWN_MS), duration) else duration
        if (goAt < duration && position >= goAt) {
            playNextNow()
            return
        }
        val secondsLeft = ((goAt - position + 999) / 1000).toInt().coerceAtLeast(0)
        _nextUp.value = NextUpUiState.Showing(next.label, secondsLeft)
        if (!prefetched) {
            prefetched = true
            holder.prefetchNext(next)
        }
    }

    fun skipSegment() {
        val prompt = _skipPrompt.value as? SkipPromptUiState.Showing ?: return
        _player.value?.seekTo(prompt.targetMs)
        _skipPrompt.value = SkipPromptUiState.Hidden
    }

    private fun checkSpanishAudio(player: ExoPlayer, tracks: Tracks) {
        when (val action = sourceFailover.checkSpanishAudio(player.playbackState, tracks)) {
            SourceFailoverAction.Ignored -> Unit
            SourceFailoverAction.AudioAccepted -> if (spanishOnly) player.play()
            is SourceFailoverAction.Notice -> _notice.value = action.message
            is SourceFailoverAction.FatalError -> {
                player.stop()
                resolvedUrl = null
                sourceFailed(action.message)
            }
            is SourceFailoverAction.SwitchSource -> switchSource(player, action, savePosition = true)
        }
    }

    private fun checkErrorSlate(player: ExoPlayer): Boolean {
        val action = sourceFailover.checkErrorSlate(player.duration) ?: return false
        switchSource(player, action)
        return true
    }

    private fun switchSource(
        player: ExoPlayer,
        action: SourceFailoverAction.SwitchSource,
        savePosition: Boolean = false,
    ) {
        cancelRecovery()
        recovery.reset()
        action.notice?.let { _notice.value = it }
        if (savePosition) player.pause()
        viewModelScope.launch {
            if (savePosition) {
                saveProgress()
                resumePositionMs = player.currentPosition
            }
            release(player)
            if (_player.value === player) _player.value = null
            resolvedUrl = null
            playFrom(action.index)
        }
    }

    fun playNextNow() {
        if (_sleepTimer.value == SleepTimer.EndOfEpisode) {
            finishSleepTimer()
            return
        }
        val next = nextSnapshot ?: return
        if (wentNext) return
        wentNext = true
        markCurrentFinished()
        scrobble(ScrobbleAction.STOP, fraction = 1f)
        // Cada episodio abre un reproductor nuevo: sin pasárselo, el temporizador se perdía en el primer cambio.
        (_sleepTimer.value as? SleepTimer.Minutes)?.let { holder.carrySleepTimer(CarriedSleepTimer(next, it.minutes, sleepDeadlineNs)) }
        holder.requestNext(next)
        _nextUp.value = NextUpUiState.Hidden
        _goNext.tryEmit(Unit)
    }

    fun dismissNextUp() {
        nextUpDismissed = true
        _nextUp.value = NextUpUiState.Hidden
    }

    private fun startProgressSaver() {
        saverJob?.cancel()
        saverJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000)
                saveProgress()
            }
        }
    }

    private var lastScrobble: ScrobbleAction? = null

    private fun scrobble(action: ScrobbleAction, fraction: Float? = null) {
        val key = progressKey ?: return
        if (action == lastScrobble) return
        // Ya se pasó al siguiente y a Trakt se le dijo «visto»: una pausa al cerrarse lo dejaría otra vez a medias.
        if (wentNext && action != ScrobbleAction.STOP) return
        val value = fraction ?: _player.value?.let { p ->
            if (p.duration > 0) p.currentPosition.toFloat() / p.duration else null
        } ?: watchProgress.get(key)?.fraction ?: return
        lastScrobble = action
        trakt.scrobble(key, value, action)
    }

    private fun saveProgress() {
        // Al pasar al siguiente ya quedó como visto: guardar la posición real lo devolvía a «Seguir viendo».
        if (wentNext) return
        val key = progressKey ?: return
        val p = _player.value ?: return
        val duration = p.duration
        val position = p.currentPosition
        if (duration > 0 && position > 0) watchProgress.save(key, position, duration, currentSourceId)
    }

    /**
     * Playback reached the end (or moved on to the next episode), so the item is watched even when the
     * container reported no usable duration. Falling back to the previous duration (or 1 ms) keeps the saved
     * `fraction` at 1f, which is what [com.shieldstream.tv.model.WatchProgress.isWatched] reads.
     */
    private fun markCurrentFinished() {
        val key = progressKey ?: return
        val known = _player.value?.duration?.takeIf { it > 0 }
            ?: watchProgress.get(key)?.durationMs?.takeIf { it > 1 }
        val duration = known ?: 1L
        watchProgress.save(key, duration, duration, currentSourceId)
    }

    fun onStop() {
        playbackVisible = false
        cancelRecovery()
        subtitleCoordinator.onPlaybackStopped()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimer.value = SleepTimer.Off
        _sleepTimerRemainingMinutes.value = null
        playerGeneration++
        playerCreationJob?.cancel()
        playerCreationJob = null
        earlyPreparationPending = null
        saveProgress()
        scrobble(ScrobbleAction.PAUSE)
        _player.value?.let { p ->
            resumePositionMs = p.currentPosition
            trackSelectionToRestore = p.trackSelectionParameters
            release(p)
        }
        _player.value = null
        _videoInfo.value = null
    }

    fun onStart() {
        playbackVisible = true
        // Con el error en pantalla no se arranca por detrás: decide «Reintentar».
        if (_uiState.value is PlayerUiState.Error) return
        if (_player.value != null || playerCreationJob?.isActive == true) return
        val url = resolvedUrl ?: return
        launchPlayer(url, resumePositionMs)
    }

    fun onEarlyDisplayModeReady(player: ExoPlayer) {
        if (_player.value !== player) return
        if (earlyPreparationPending === player) {
            earlyPreparationPending = null
            player.prepare()
            trace("player_prepared")
        }
        player.playWhenReady = !spanishOnly || sourceFailover.spanishChecked
    }

    private fun launchPlayer(url: String, startPositionMs: Long) {
        // Antes de nada: si se sale mientras carga aún no hay reproductor del que leerla, y al volver empezaba de cero.
        resumePositionMs = startPositionMs
        if (!playbackVisible) return
        playerCreationJob?.cancel()
        val generation = ++playerGeneration
        playerCreationJob = viewModelScope.launch { createAndPlay(url, startPositionMs, generation) }
    }

    private suspend fun createAndPlay(url: String, startPositionMs: Long, generation: Long) {
        val policy = playbackPolicies.resolve(
            settings.deviceOptimization.first(),
            settings.maxBufferSeconds.first(),
            settings.seekThumbnails.first(),
        )
        if (!playbackVisible || generation != playerGeneration) return
        earlyPreparationPending = null
        earlyFrameRate = if (matchContentFrameRate) frameRateProbe.probe(url) else null
        if (matchContentFrameRate) trace("frame_rate_probe_finished", "rate=$earlyFrameRate")
        if (!playbackVisible || generation != playerGeneration) return
        forcePcmAudio = _playbackSpeed.value != 1f
        audioSwitchJob?.cancel()
        audioOutput = AudioOutputSwitch(forcePcmAudio)
        val player = media3Factory.createPlayer(policy, audioOutput)
        trace("player_created")
        if (matchContentFrameRate) {
            // PlayerScreen coordinates non-seamless Activity and surface display-mode changes.
            player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
        }
        if (!playbackVisible || generation != playerGeneration) {
            player.release()
            return
        }
        _videoInfo.value = null
        var activeDecoderName: String? = null
        val diagnostics = PlaybackDiagnostics()
        fun updateVideoInfo(format: Format? = player.videoFormat) {
            if (format != null) _videoInfo.value = VideoFormatInspector.inspect(format, activeDecoderName)
        }
        player.addAnalyticsListener(
            object : AnalyticsListener {
                override fun onVideoDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long,
                ) {
                    activeDecoderName = decoderName
                    updateVideoInfo()
                }

                override fun onVideoInputFormatChanged(
                    eventTime: AnalyticsListener.EventTime,
                    format: Format,
                    decoderReuseEvaluation: DecoderReuseEvaluation?,
                ) {
                    _videoInfo.value = VideoFormatInspector.inspect(format, activeDecoderName)
                }

                override fun onDroppedVideoFrames(
                    eventTime: AnalyticsListener.EventTime,
                    droppedFrames: Int,
                    elapsedMs: Long,
                ) {
                    diagnostics.onDroppedFrames(player.currentPosition, droppedFrames, elapsedMs)
                }
            },
        )
        if (spanishFirst) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setPreferredAudioLanguages("es", "spa")
                .build()
        }
        // Home/ON_STOP recrea el mismo recurso: conserva selección automática y manual de pistas.
        trackSelectionToRestore?.let { player.trackSelectionParameters = it }
        player.addListener(
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    trace("first_frame")
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_BUFFERING) {
                        diagnostics.onBuffering(player.currentPosition)
                    }
                    if (playbackState == Player.STATE_READY) {
                        _reconnecting.value = false
                        diagnostics.onReady(player.currentPosition)
                        updateVideoInfo()
                        subtitleCoordinator.onPlayerReady(player, player.currentTracks)
                        applyRememberedAudio(player, player.currentTracks)
                        checkSpanishAudio(player, player.currentTracks)
                        if (checkErrorSlate(player)) return
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        markCurrentFinished()
                        scrobble(ScrobbleAction.STOP, fraction = 1f)
                        if (_sleepTimer.value == SleepTimer.EndOfEpisode) {
                            finishSleepTimer()
                        } else if (!nextUpDismissed && autoNext.value) {
                            playNextNow()
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.w("PlayerVM", "Error de reproducción (${error.errorCodeName})", error)
                    saveProgress()
                    val sourceError = error.errorCode in
                        PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
                    if (sourceError) {
                        val action = sourceFailover.onSourceOpenError(error.errorCodeName)
                        if (action != null) {
                            // La siguiente sigue donde se iba, también si se eligió «Desde el inicio».
                            if (manualSwitchPositionMs == null) manualSwitchPositionMs = player.currentPosition.takeIf { it > 0 }
                            switchSource(player, action)
                            return
                        }
                        if (sourceFailover.everPlayed) {
                            if (!recover(player, error)) {
                                cancelRecovery()
                                sourceFailed(texts.get(StringsR.string.player_playback_stopped, error.errorCodeName))
                            }
                            return
                        }
                    }
                    if (playbackRetries < 1) {
                        playbackRetries++
                        player.prepare()
                    } else {
                        sourceFailed(texts.get(StringsR.string.player_playback_stopped, error.errorCodeName))
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        playbackRetries = 0
                        sourceFailover.everPlayed = true
                    }
                    if (!isPlaying) saveProgress()
                    if (isPlaying) scrobble(ScrobbleAction.START)
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady) scrobble(ScrobbleAction.PAUSE)
                }

                override fun onTracksChanged(tracks: Tracks) {
                    subtitleCoordinator.onTracksChanged(player, tracks)
                    applyRememberedAudio(player, tracks)
                    checkSpanishAudio(player, tracks)
                    // Se eligió la velocidad antes de saber qué audio traía la fuente.
                    // (Fuera del callback: recrear libera este mismo reproductor.)
                    if (_playbackSpeed.value != 1f) {
                        viewModelScope.launch { if (_player.value === player) maybeSwitchAudioModeForSpeed(player) }
                    }
                }

            },
        )
        rememberedTracksApplied = false
        player.setMediaItem(buildMediaItem(url), startPositionMs)
        sourceFailover.onPlayerCreated()
        if (_playbackSpeed.value != 1f) player.setPlaybackSpeed(_playbackSpeed.value) // al cambiar de fuente se mantiene
        _player.value = player
        openSession(player)
        if (earlyFrameRate != null) {
            earlyPreparationPending = player
            player.playWhenReady = false
        } else {
            player.playWhenReady = !spanishOnly
            player.prepare()
            trace("player_prepared")
        }
    }

    /** Aplica una sola vez la pista de audio recordada para esta serie/película. */
    private fun applyRememberedAudio(player: ExoPlayer, tracks: Tracks) {
        if (rememberedTracksApplied) return
        val key = trackMemoryKey ?: return
        val chosen = TrackChoice.decode(trackMemory.audio(key)) as? TrackChoice.Embedded ?: return
        val options = tracks.supported(C.TRACK_TYPE_AUDIO)
        val best = chosen.bestMatch(options.candidates(C.TRACK_TYPE_AUDIO)) ?: return
        val match = options[best]
        rememberedTracksApplied = true
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(match.first.mediaTrackGroup, match.second))
            .build()
    }

    private fun trace(stage: String, details: String = "") {
        val startedAtNs = playbackSnapshot?.requestedAtNs ?: return
        if (startedAtNs == 0L) return
        val totalMs = (System.nanoTime() - startedAtNs) / 1_000_000
        Log.i(STARTUP_TRACE_TAG, "stage=$stage totalMs=$totalMs" + if (details.isEmpty()) "" else " $details")
    }

    override fun onCleared() {
        playbackVisible = false
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        playerGeneration++
        playerCreationJob?.cancel()
        earlyPreparationPending = null
        saveProgress()
        scrobble(ScrobbleAction.STOP)
        _player.value?.let(::release)
        _player.value = null
        _videoInfo.value = null
        super.onCleared()
    }

    private companion object {
        val PLAYBACK_SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.75f)
        const val AUDIO_SWITCH_GAP_MS = 120L
        const val MIN_CARRIED_TIMER_MS = 1_000L
        const val STARTUP_TRACE_TAG = "StartupTrace"
        const val NEXT_UP_COUNTDOWN_MS = 10_000L
        const val NEXT_UP_FALLBACK_MIN_MS = 20_000L
        const val AFTER_CREDITS_SLACK_MS = 30_000L
        const val MIN_EPISODE_MS = 5 * 60_000L
    }

    private fun formatTime(ms: Long): String {
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
