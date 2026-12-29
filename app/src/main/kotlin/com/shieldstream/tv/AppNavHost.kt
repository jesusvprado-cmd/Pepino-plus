package com.shieldstream.tv

import androidx.compose.runtime.Composable
import com.shieldstream.tv.intro.ResumeIntro
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.shieldstream.tv.details.DetailsScreen
import com.shieldstream.tv.details.PersonScreen
import com.shieldstream.tv.domain.EpisodeTarget
import com.shieldstream.tv.domain.SelectedContentHolder
import com.shieldstream.tv.home.MainScreen
import com.shieldstream.tv.intro.IntroReveal
import com.shieldstream.tv.intro.IntroViewModel
import com.shieldstream.tv.intro.ProfileLoadingScreen
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.player.PlayerScreen
import com.shieldstream.tv.settings.AddonsScreen
import com.shieldstream.tv.settings.SettingsScreen
import com.shieldstream.tv.settings.SetupGateViewModel
import com.shieldstream.tv.settings.SetupScreen
import com.shieldstream.tv.settings.profiles.ProfileEditScreen
import com.shieldstream.tv.settings.profiles.ProfileEditViewModel
import com.shieldstream.tv.settings.profiles.ProfilePickerScreen
import com.shieldstream.tv.settings.profiles.ProfilesViewModel
import com.shieldstream.tv.settings.profiles.ProfilesUiState
import com.shieldstream.tv.settings.profiles.PinDialog
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.model.ProfilePin
import com.shieldstream.tv.model.ProfileManagement
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.settings.profiles.TraktConnectScreen
import com.shieldstream.tv.settings.requests.RequestsScreen
import com.shieldstream.tv.settings.phoneconfig.PhoneConfigMode
import com.shieldstream.tv.settings.phoneconfig.PhoneConfigScreen
import com.shieldstream.tv.settings.update.UpdatePrompt
import com.shieldstream.tv.ui.component.restartApp
import com.shieldstream.tv.watchnext.WatchNextNavigationViewModel
import com.shieldstream.tv.watchnext.WatchNextRequest
import kotlinx.coroutines.flow.StateFlow

@Composable
fun AppNavHost(
    holder: SelectedContentHolder,
    onExit: () -> Unit,
    watchNextRequest: StateFlow<WatchNextRequest?>,
    onWatchNextHandled: (WatchNextRequest) -> Unit,
    resumeIntro: StateFlow<ResumeIntro?>,
    onResumeIntroDone: (ResumeIntro) -> Unit,
) {
    val navController = rememberNavController()
    val gate: SetupGateViewModel = hiltViewModel()
    val watchNextNavigation: WatchNextNavigationViewModel = hiltViewModel()
    // Al abrir en frío, la intro de Bambi (mientras se precarga el Inicio) va ENCIMA de "¿Quién está viendo?", que ya
    // está debajo: al terminar, la película avanza y el fotograma siguiente es esa pantalla (reveal 0→1, IntroReveal).
    val start = remember { if (gate.needsSetup) "setup" else "profiles" }
    // Pepino+: sin la intro animada de Bambi; se abre directamente (el Inicio se sigue precargando).
    var coldIntro by remember { mutableStateOf(false) }
    var reveal by remember { mutableFloatStateOf(if (coldIntro) 0f else 1f) }
    // Para que el gato vaya fluido, lo pesado (montar la navegación y "¿Quién está viendo?") se hace con la intro
    // quieta en rojo: primero se pinta la intro, luego se monta lo de debajo y, ya montado, arranca la animación.
    var hostAllowed by remember { mutableStateOf(!coldIntro) }
    var hostComposed by remember { mutableStateOf(!coldIntro) }
    // Hasta que arranca la animación, lo de debajo se pinta en su sitio (tapado por la intro, que es opaca): así la
    // GPU ya lo tiene preparado y no da un tirón la primera vez que aparece en el fotograma de la película.
    var introRunning by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hostAllowed) {
            withFrameNanos { }
            withFrameNanos { }
            hostAllowed = true
        }
    }
    // La ventana arranca con el rojo de la intro (tema) para que no haya negro mientras abre la app; en cuanto la
    // intro termina (o si no hay intro) vuelve a negro, que es lo que debe asomar en las transiciones.
    val activity = LocalContext.current as? android.app.Activity
    LaunchedEffect(coldIntro) {
        if (!coldIntro) activity?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
    }
    val intro: IntroViewModel = hiltViewModel()
    LaunchedEffect(Unit) {
        if (!gate.needsSetup) intro.start()
    }
    // Mientras se ve la intro, la precarga deja para después lo que no corre prisa (ver HomePreloader.setUiBusy).
    LaunchedEffect(coldIntro) {
        intro.setUiBusy(coldIntro)
        if (!coldIntro) {
            kotlinx.coroutines.delay(ICON_WARM_DELAY_MS)
            intro.warmAllProfileIcons()
        }
    }
    val request by watchNextRequest.collectAsState()
    // Si se abre desde "Seguir viendo" de Android TV, la intro es más corta.
    val quickIntro = remember { watchNextRequest.value != null }
    val currentEntry by navController.currentBackStackEntryFlow.collectAsState(initial = null)

    LaunchedEffect(request?.requestedAtNs) {
        if (request != null && navController.currentDestination?.route in WATCH_NEXT_INTERRUPT_ROUTES) {
            navController.popBackStack("main", inclusive = false)
        }
    }

    LaunchedEffect(request, currentEntry?.destination?.route) {
        val pending = request ?: return@LaunchedEffect
        if (currentEntry?.destination?.route != "main") return@LaunchedEffect

        val resolved = watchNextNavigation.resolve(pending)
        if (resolved != null) {
            holder.selectItem(resolved.item, resolved.target, playImmediately = true)
            onWatchNextHandled(pending)
            navController.navigate("details") { launchSingleTop = true }
        } else {
            onWatchNextHandled(pending)
        }
    }
    // Perfil para el que ya se metió el PIN de Ajustes en esta sesión (se vuelve a pedir al cambiar de perfil).
    var settingsUnlockedFor by rememberSaveable { mutableStateOf<String?>(null) }
    val toMainFresh = {
        navController.navigate("main") { popUpTo(navController.graph.id) { inclusive = true } }
    }

    Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Durante la salida de la intro, esta pantalla es el fotograma siguiente de la tira de película.
                if (coldIntro && !introRunning) return@graphicsLayer
                val s = IntroReveal.scale(reveal)
                scaleX = s
                scaleY = s
                translationY = size.height * IntroReveal.appOffset(reveal)
            },
    ) {
    if (hostAllowed) {
    NavHost(navController = navController, startDestination = start) {
        composable("setup") {
            val toProfiles = {
                navController.navigate("profiles") { popUpTo("setup") { inclusive = true } }
            }
            SetupScreen(
                onFinish = toProfiles,
                onExit = toProfiles,
                onOpenPhone = { navController.navigate("phone_setup") },
                onCopyFromTv = { navController.navigate("config_receive") },
            )
        }
        composable("profile_loading") {
            val profiles: ProfilesViewModel = hiltViewModel()
            val active by profiles.active.collectAsState()
            ProfileLoadingScreen(
                initial = active.initial,
                avatar = active.avatar,
                image = active.avatarImage,
                awaitReady = intro::awaitReady,
                onReady = toMainFresh,
            )
        }
        composable("profiles") { entry ->
            ProfilePickerScreen(
                onSelected = {
                    if (entry.isVisible()) {
                        // Si el Inicio de este perfil ya está preparado se entra directo; si no, avatar + anillo.
                        if (intro.isReady()) toMainFresh() else navController.navigate("profile_loading")
                    }
                },
                onEdit = { id -> if (entry.isVisible()) navController.navigate("profile_edit/$id") },
                onAdd = { if (entry.isVisible()) navController.navigate("profile_edit/${ProfileEditViewModel.NEW}") },
            )
            // El aviso de actualización es un diálogo (va por encima de todo): que espere a que acabe la intro.
            if (!coldIntro) UpdatePrompt()
        }
        composable("profile_edit/{id}") { entry ->
            ProfileEditScreen(
                onDone = { if (entry.isVisible()) navController.popBackStack() },
                onConnectTrakt = { id -> if (entry.isVisible()) navController.navigate("trakt_connect/$id") },
            )
        }
        composable("trakt_connect/{id}") { entry ->
            TraktConnectScreen(onDone = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("setup_again") {
            SetupScreen(
                onFinish = { navController.popBackStack() },
                onExit = { navController.popBackStack() },
                onOpenPhone = { navController.navigate("phone_setup_again") },
                onCopyFromTv = { navController.navigate("config_receive") },
            )
        }
        composable("main") { entry ->
            val profiles: ProfilesViewModel = hiltViewModel()
            val active by profiles.active.collectAsState()
            val profileState by profiles.uiState.collectAsState()
            // Cambio directo de perfil desde el desplegable del menú de arriba: igual que en «¿Quién está viendo?»,
            // con el PIN si el perfil lo tiene.
            var pinFor by remember { mutableStateOf<Profile?>(null) }
            var pinError by remember { mutableStateOf<String?>(null) }
            val switchTo: (Profile) -> Unit = { profile ->
                profiles.select(profile.id)
                if (intro.isReady()) toMainFresh() else navController.navigate("profile_loading")
            }
            // Ajustes: con algún PIN en la app, se pide el de administración (una vez por perfil y sesión). En los
            // perfiles infantiles no se ofrece.
            val allProfiles = (profileState as? ProfilesUiState.Ready)?.profiles.orEmpty()
            LaunchedEffect(active.id) { if (settingsUnlockedFor != active.id) settingsUnlockedFor = null }
            var settingsPin by remember { mutableStateOf(false) }
            var settingsPinError by remember { mutableStateOf<String?>(null) }
            val openSettings: () -> Unit = {
                if (entry.isVisible()) {
                    if (settingsUnlockedFor != active.id && ProfileManagement.settingsNeedPin(active, allProfiles)) {
                        settingsPinError = null
                        settingsPin = true
                    } else {
                        navController.navigate("settings")
                    }
                }
            }
            MainScreen(
                onExit = onExit,
                onOpenDownloads = { if (entry.isVisible()) navController.navigate("downloads") },
                profileInitial = active.initial,
                profileAvatar = active.avatar,
                profileImage = active.avatarImage,
                onSwitchProfile = { if (entry.isVisible()) navController.navigate("profiles") },
                profiles = allProfiles,
                activeProfileId = active.id,
                showSettings = ProfileManagement.settingsVisible(active, allProfiles),
                onPickProfile = { profile ->
                    if (entry.isVisible()) {
                        if (profile.locked) {
                            pinError = null
                            pinFor = profile
                        } else {
                            switchTo(profile)
                        }
                    }
                },
                onOpenItem = { item ->
                    if (entry.isVisible()) {
                        holder.selectItem(item)
                        navController.navigate("details")
                    }
                },
                onContinue = { item, info ->
                    if (entry.isVisible()) {
                        val target = info.season?.let { season ->
                            info.episode?.let { episode -> EpisodeTarget(season, episode) }
                        }
                        holder.selectItem(item, target)
                        navController.navigate("details")
                    }
                },
                onOpenNewEpisode = { item, episode ->
                    if (entry.isVisible()) {
                        holder.selectItem(item, EpisodeTarget(episode.season, episode.number))
                        navController.navigate("details")
                    }
                },
                onUpNext = { item, episode ->
                    if (entry.isVisible()) {
                        holder.selectItem(
                            item,
                            EpisodeTarget(episode.season, episode.number),
                        )
                        navController.navigate("details")
                    }
                },
                onOpenSettings = openSettings,
            )
            val wrongPin = localizedStringResource(StringsR.string.settings_wrong_pin)
            if (settingsPin) {
                val manager = ProfileManagement.pinProfile(allProfiles)
                if (manager == null) {
                    // Ya no hay PIN (se quitó mientras tanto): se entra sin más.
                    LaunchedEffect(Unit) {
                        settingsPin = false
                        navController.navigate("settings")
                    }
                } else {
                    PinDialog(
                        title = localizedStringResource(StringsR.string.settings_management_pin),
                        subtitle = localizedStringResource(StringsR.string.settings_management_pin_for, manager.name),
                        error = settingsPinError,
                        onPin = { pin ->
                            if (ProfilePin.matches(manager, pin)) {
                                settingsPin = false
                                settingsPinError = null
                                settingsUnlockedFor = active.id
                                navController.navigate("settings")
                            } else {
                                settingsPinError = wrongPin
                            }
                        },
                        onDismiss = {
                            settingsPin = false
                            settingsPinError = null
                        },
                    )
                }
            }
            pinFor?.let { profile ->
                PinDialog(
                    title = localizedStringResource(StringsR.string.settings_profile_pin, profile.name),
                    subtitle = localizedStringResource(StringsR.string.settings_enter_the_4_digit_pin),
                    error = pinError,
                    onPin = { pin ->
                        if (ProfilePin.matches(profile, pin)) {
                            pinFor = null
                            pinError = null
                            switchTo(profile)
                        } else {
                            pinError = wrongPin
                        }
                    },
                    onDismiss = {
                        pinFor = null
                        pinError = null
                    },
                )
            }
            UpdatePrompt()
        }
        composable("details") { entry ->
            val context = LocalContext.current
            DetailsScreen(
                onBack = { if (entry.isVisible()) navController.popBackStack() },
                onPlay = { if (entry.isVisible()) navController.navigate("player") },
                onOpenPerson = { id -> if (entry.isVisible()) navController.navigate("person/$id") },
                onOpenTrailer = { keys -> if (entry.isVisible()) com.shieldstream.tv.player.TrailerActivity.start(context, keys) },
                onOpenItem = { item ->
                    if (entry.isVisible()) {
                        holder.selectItem(item)
                        navController.navigate("details")
                    }
                },
            )
        }
        composable("downloads") { entry ->
            com.shieldstream.tv.home.DownloadsRoute(
                onPlay = { if (entry.isVisible()) navController.navigate("player") },
            )
        }
        composable("person/{id}") { entry ->
            PersonScreen(
                onOpenItem = { item ->
                    if (entry.isVisible()) {
                        holder.selectItem(item)
                        navController.navigate("details")
                    }
                },
            )
        }
        composable("player") {
            PlayerScreen(
                onBack = { navController.popBackStack() },
                onSleepTimerFinished = {
                    if (!navController.popBackStack("main", inclusive = false)) toMainFresh()
                },
            )
        }
        composable("settings") { entry ->
            // Desde Ajustes → Perfiles se puede cambiar o borrar el perfil en uso, y el Inicio de debajo es el de antes.
            val profiles: ProfilesViewModel = hiltViewModel()
            val active by profiles.active.collectAsState()
            val profileState by profiles.uiState.collectAsState()
            val openedWith = rememberSaveable { active.id }
            val openedContent = rememberSaveable { active.homeContentKey() }
            LaunchedEffect(active, profileState) {
                val all = (profileState as? ProfilesUiState.Ready)?.profiles ?: return@LaunchedEffect
                // Perfil en uso borrado, o convertido en infantil: aquí ya no puede estar; se elige quién está viendo.
                if (active.id != openedWith || !ProfileManagement.settingsVisible(active, all)) {
                    navController.navigate("profiles") { popUpTo(navController.graph.id) { inclusive = true } }
                }
            }
            SettingsScreen(
                onBack = {
                    when {
                        !entry.isVisible() -> Unit
                        active.homeContentKey() == openedContent -> navController.popBackStack()
                        intro.isReady() -> toMainFresh()
                        else -> navController.navigate("profile_loading")
                    }
                },
                onEditProfile = { id -> if (entry.isVisible()) navController.navigate("profile_edit/$id") },
                onOpenSetup = { navController.navigate("setup_again") },
                onOpenPhoneConfig = { navController.navigate("phone_config") },
                onOpenSendConfig = { navController.navigate("config_send") },
                onOpenReceiveConfig = { navController.navigate("config_receive") },
                onOpenAddons = { navController.navigate("addons") },
                onOpenRequests = { navController.navigate("requests") },
                onOpenErrorLog = { navController.navigate("error_log") },
            )
        }
        composable("error_log") { entry ->
            com.shieldstream.tv.crash.ErrorLogScreen(onBack = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("addons") { entry ->
            AddonsScreen(onBack = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("requests") { entry ->
            RequestsScreen(onBack = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("config_send") { entry ->
            com.shieldstream.tv.settings.transfer.SendConfigScreen(onDone = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("config_receive") { entry ->
            com.shieldstream.tv.settings.transfer.ReceiveConfigScreen(onDone = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("phone_config") { entry ->
            PhoneConfigScreen(onDone = { if (entry.isVisible()) navController.popBackStack() })
        }
        composable("phone_setup") { entry ->
            val context = LocalContext.current
            PhoneConfigScreen(
                mode = PhoneConfigMode.SETUP,
                onDone = { if (entry.isVisible()) navController.popBackStack() },
                onFinishSetup = { language ->
                    if (language != Lang.current) {
                        restartApp(context)
                    } else {
                        navController.navigate("profiles") { popUpTo("setup") { inclusive = true } }
                    }
                },
            )
        }
        composable("phone_setup_again") { entry ->
            val context = LocalContext.current
            PhoneConfigScreen(
                mode = PhoneConfigMode.SETUP,
                onDone = { if (entry.isVisible()) navController.popBackStack() },
                onFinishSetup = { language ->
                    if (language != Lang.current) {
                        restartApp(context)
                    } else {
                        navController.popBackStack("settings", inclusive = false)
                    }
                },
            )
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        hostComposed = true
    }
    }
    }
    // Pepino+: sin la intro animada de Bambi (se quitó con sus imágenes); solo la recarga al volver a la app.
    ResumeIntroOverlay(resumeIntro, currentEntry?.destination?.route, intro, onResumeIntroDone) { reveal = it }
    }
}

@Composable
private fun ResumeIntroOverlay(
    resumeIntro: StateFlow<ResumeIntro?>,
    route: String?,
    intro: IntroViewModel,
    onDone: (ResumeIntro) -> Unit,
    onReveal: (Float) -> Unit,
) {
    val pending by resumeIntro.collectAsState()
    val request = pending ?: return
    // No tapa el reproductor ni la configuración inicial, ni repite la intro del arranque.
    if (route == null || route in NO_RESUME_INTRO_ROUTES) {
        LaunchedEffect(request) { onDone(request) }
        return
    }
    LaunchedEffect(request.at) {
        // Pepino+: sin animación al volver; solo se recarga el Inicio si lleva mucho tiempo fuera.
        if (request.reload) intro.refresh()
        onReveal(1f)
        onDone(request)
    }
}

/** Margen tras la intro antes de bajar los iconos de perfil que falten (que no coincida con la entrada al Inicio). */
private const val ICON_WARM_DELAY_MS = 8_000L

private val NO_RESUME_INTRO_ROUTES = setOf("intro", "player", "setup", "phone_setup", "profile_loading")

private val WATCH_NEXT_INTERRUPT_ROUTES = setOf("details", "player", "settings")

/** Lo que decide qué enseña el Inicio de un perfil: si cambia en Ajustes, al salir se vuelve a montar. */
private fun Profile.homeContentKey(): String = "$id|$kids|${hiddenCategories.sorted()}"

private fun NavBackStackEntry.isVisible() = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
