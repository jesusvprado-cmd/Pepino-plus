package com.shieldstream.tv

import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.shieldstream.tv.ui.perf.FluencyBadge
import com.shieldstream.tv.ui.perf.FluencyMeter
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxSize

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.shieldstream.tv.crash.CrashDialog
import com.shieldstream.tv.crash.CrashLog
import com.shieldstream.tv.intro.IntroKeyGate
import com.shieldstream.tv.intro.ResumeIntro
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.domain.SelectedContentHolder
import com.shieldstream.tv.domain.SettingsRepository
import com.shieldstream.tv.domain.TraktRepository
import com.shieldstream.tv.domain.UpdateRepository
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import com.shieldstream.tv.ui.theme.LocalSoftBackdrops
import com.shieldstream.tv.ui.theme.LocalHighResBackdrops
import com.shieldstream.tv.ui.theme.ShieldStreamTheme
import com.shieldstream.tv.watchnext.WatchNextManager
import com.shieldstream.tv.watchnext.WatchNextRequest
import com.shieldstream.tv.watchnext.parseWatchNextRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val watchNextRequest = MutableStateFlow<WatchNextRequest?>(null)

    /** Intro al volver a la app desde segundo plano (no en el arranque, que ya empieza con ella). */
    private val resumeIntro = MutableStateFlow<ResumeIntro?>(null)
    private var stoppedAt = 0L

    @Inject
    lateinit var holder: SelectedContentHolder

    @Inject
    lateinit var trakt: TraktRepository

    @Inject
    lateinit var updates: UpdateRepository

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    lateinit var watchNext: WatchNextManager

    @Inject
    lateinit var profiles: ProfileRepository

    @Inject
    lateinit var releaseWindows: com.shieldstream.tv.domain.ReleaseWindowRepository

    @Inject
    lateinit var catalog: com.shieldstream.tv.domain.CatalogRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        StartupTrace.mark("Activity.onCreate")
        super.onCreate(savedInstanceState)
        StartupTrace.mark("Activity inyectada")
        if (savedInstanceState == null) {
            watchNextRequest.value = parseWatchNextRequest(intent)
        }
        AppColors.applyTheme(profiles.active.value.theme)
        StartupTrace.mark("Activity tema")
        lifecycleScope.launch {
            FluencyMeter.enabled.collect { on -> if (on) startFrameMetrics() else stopFrameMetrics() }
        }
        setContent {
            StartupTrace.mark("primera composición")
            val activeProfile by profiles.active.collectAsState()
            LaunchedEffect(activeProfile.theme) { AppColors.applyTheme(activeProfile.theme) }
            val lightweightUi by settings.lightweightUi.collectAsState(initial = settings.lightweightUiEnabled)
            val softBackdrops by settings.softBackdrops.collectAsState(initial = settings.softBackdropsEnabled)
            val highResBackdrops by settings.highResBackdrops.collectAsState(initial = settings.highResBackdropsEnabled)
            // Se pasa el State (sin leerlo aquí): solo se recompone cada carátula cuyo dato cambia.
            val releaseMap = releaseWindows.windows.collectAsState()
            val releaseLookup = remember { com.shieldstream.tv.ui.component.ReleaseWindowLookup(releaseMap, releaseWindows::request) }
            CompositionLocalProvider(
                com.shieldstream.tv.ui.component.LocalReleaseWindows provides releaseLookup,
                com.shieldstream.tv.ui.component.LocalTitleLogos provides catalog::titleLogo,
                LocalLightweightUi provides lightweightUi,
                LocalSoftBackdrops provides softBackdrops,
                LocalHighResBackdrops provides highResBackdrops,
            ) {
                ShieldStreamTheme {
                    var crash by remember { mutableStateOf(CrashLog.pending(this@MainActivity)) }
                    crash?.let { report ->
                        CrashDialog(report) {
                            CrashLog.markSeen(this@MainActivity, report)
                            crash = null
                        }
                    }
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    AppNavHost(
                        holder = holder,
                        onExit = { finish() },
                        watchNextRequest = watchNextRequest,
                        resumeIntro = resumeIntro,
                        onResumeIntroDone = { done -> if (resumeIntro.value == done) resumeIntro.value = null },
                        onWatchNextHandled = { handled ->
                            if (watchNextRequest.value?.requestedAtNs == handled.requestedAtNs) {
                                watchNextRequest.value = null
                            }
                        },
                    )
                    // Pantalla de arranque con la rodaja (una vez por sesión), encima de todo.
                    com.shieldstream.tv.intro.SplashOverlay()
                    // Medidor de fluidez (Ajustes › Sistema): solo se ve si está activado.
                    FluencyBadge(
                        androidx.compose.ui.Modifier
                            .align(androidx.compose.ui.Alignment.BottomEnd)
                            .padding(end = 24.dp, bottom = 16.dp),
                    )
                    }
                }
            }
        }
    }

    // Durante la intro las teclas del mando son para ella (OK/Atrás la saltan) y no para la pantalla de debajo.
    // Falso positivo conocido de lint: ComponentActivity marca dispatchKeyEvent como restringido, pero sobrescribirlo es legítimo.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val gate = IntroKeyGate.onKey ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP) gate()
        return true
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    // Medidor de fluidez: Android avisa de cada imagen que dibuja la ventana y lo que tardó (en un hilo aparte, para no
    // cargar el principal). Se cuenta como lenta si tarda más que una imagen de la pantalla a su frecuencia actual
    // (la del vídeo cambia la de la tele, p. ej. a 24 Hz).
    private var frameListener: Window.OnFrameMetricsAvailableListener? = null
    private val frameMetricsThread by lazy { HandlerThread("medidor-fluidez").apply { start() } }

    private fun startFrameMetrics() {
        if (frameListener != null) return
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val hz = window.decorView.display?.refreshRate?.takeIf { it >= 1f } ?: 60f
            FluencyMeter.record(metrics.getMetric(FrameMetrics.TOTAL_DURATION), (1_000_000_000.0 / hz).toLong())
        }
        runCatching { window.addOnFrameMetricsAvailableListener(listener, Handler(frameMetricsThread.looper)) }
            .onSuccess { frameListener = listener }
    }

    private fun stopFrameMetrics() {
        val listener = frameListener ?: return
        runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
        frameListener = null
    }

    private companion object {
        /** Lo que dura fresco el Inicio guardado: pasado esto, al volver se recarga. */
        const val RELOAD_AFTER_MS = 30 * 60_000L
        const val ALWAYS_MIN_AWAY_MS = 3_000L
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        watchNextRequest.value = parseWatchNextRequest(intent)
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0L) {
            val away = SystemClock.elapsedRealtime() - stoppedAt
            // Tras mucho rato fuera el Inicio está caducado: la intro sale siempre y lo recarga con sus carátulas.
            // Con "Intro siempre" sale además cada vez que se vuelve (salvo vueltas de un instante).
            val reload = away >= RELOAD_AFTER_MS
            if (reload || (settings.introAlwaysEnabled && away >= ALWAYS_MIN_AWAY_MS)) {
                resumeIntro.value = ResumeIntro(reload = reload, at = SystemClock.elapsedRealtime())
            }
        }
        watchNext.onForeground()
        trakt.syncActive()
        updates.check(manual = false)
    }
}
