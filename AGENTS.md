# Pepino+ agent guide

## Reglas principales (prioridad máxima)

- Responde siempre en castellano.
- NUNCA hagas `git push` ni subas nada a GitHub sin que el dueño lo pida expresamente: cada push a `main` publica una
  versión y actualiza la app en todas sus teles.
- La app se maneja con mando (D-pad): el foco tiene que verse siempre y la navegación debe ser cómoda desde el sofá.
  Color principal: verde pepino.
- Dispositivos de prueba, por adb wifi: Mi Box 4 en `192.168.1.129:5555` (la que mira el dueño) y Mi Box 3 en
  `192.168.1.128:5555` (`adb connect 192.168.1.129:5555`). Cada versión nueva se instala en las dos. Tras reiniciar
  la Mi Box o el portátil hay que volver a conectar; si no conecta, puede haber cambiado la IP. Es poco potente: cuida
  el rendimiento.

## Project overview

Pepino+ (a fork of Bambi 1.0.8; code namespace and Gradle root project still named `com.shieldstream.tv`/`ShieldStream`) is an Android TV streaming client written in Kotlin with Jetpack Compose, Hilt, Retrofit, AndroidX Media3, and Coil. It uses TMDB for catalog metadata, Trakt for synchronization, and user-configured debrid/source providers for playback. The app supports multiple local profiles, per-profile watch state and preferences, external subtitles, and episode release tracking.

- Stable application ID: `com.suso.pepinoplus`. The code namespace and Kotlin packages are `com.shieldstream.tv`;
  do not confuse the two (adb, `pm`, and `dumpsys` use the application ID).
- Debug application ID: `com.suso.pepinoplus.debug`; it is a separate installation with separate data. The
  `benchmark` build type shares this debug package and its data.
- Minimum SDK: 26 (Android 8; every device at home has it). Target SDK: 35. TV landscape UI.
- UI text lives in Android resources in `core:strings`: `res/values` (English) and `res/values-es` (Spanish). Add every
  new string to both. In Compose use `localizedStringResource(StringsR.string.…)` (`core/strings/.../Texts.kt`), not
  plain `stringResource`, so the app-wide language preference applies. Do not add new inline `if (Lang.isEnglish)`
  texts.
- The project is GPL-3.0. Third-party services and components retain their own terms and licenses.

## Visual style (shared with Pepino IPTV)

Pepino+ follows the look of Pepino IPTV, the owner's other app. All colors and the focus rule live in
`core/ui/.../theme/Tokens.kt`; do not add loose `Color(0x…)` values or white focus styles in screens.

- Background `#050906`; accent (progress, selection, active tab) light cucumber green `#A3D395` (`AppColors.Accent`).
- Focus is green, never white, and never bold: the cursor sits on the faint rounded `FocusStyle.Fill` veil with its
  text/icon in `FocusStyle.Content`, the same light cucumber green as the accent (`#A3D395`). Font weight never
  changes with focus. Green text without a veil = the section you are in; veil plus green text = where the cursor is.
  Never two greens in the same menu while moving: the item you leave turns back to grey/white at once (so a
  `TvButton` `Primary` is white, not green, without focus). The state green `#7DB56F` (`AppColors.Success`) is only
  for states (switch on, something active). No green vertical bar
  beside focused rows, menu entries or dialog options (removed in Settings, the profile dropdown, dialogs and the
  Details synopsis): veil plus green text is the whole focus cue.
- Cast and crew (`PersonCard`): round photo, clean (no name over it, no shading, no frame, no white «DIRECCIÓN»
  label); under it the name (medium weight, 13 sp like the character line, one line, green with the cursor) and the character, or «Dirección», in grey, one line.
- Posters and cards (posters, Up Next cards, episode stills, cast cards): no frame; with the cursor they grow to
  `FocusStyle.PosterScale` (1.12×) and their title, if they have one, turns `FocusStyle.Content`. Poster corners are
  8 dp. In category screens (roulette → a category) the focused poster is also centred horizontally in its row and
  grows to 1.22× (`RowsBrowser(centeredFocus = true)` → `LocalPosterFocus`, `ProvideCenterScroll`); every Inicio section
  does the same, Seguir viendo and Nuevos episodios included, so their posters never look smaller.
- Posters in the Inicio and category rows (`RowsBrowser`) have nothing under them (`PosterFocus(captions = false)`),
  like Netflix: the focused title, «Película · year · ★ rating · up to two genres» and «Solo en cines» /
  «Próximamente» are in the header above. Search, Mi lista and a Details collection have no header, so their posters
  keep the title (white, `FocusStyle.Content` with the cursor, one line) and «year · first genre» under them
  (`PosterCard(showCaption = true)`, `PosterCaption`), moved down by what the poster grows. TMDB lists only carry
  genre numbers: `CatalogItem.genreIds` keeps them and `tmdbGenreResource` (`core:strings`, `genres.xml`) names them.
- Rows backdrop (`HeroBackdrop`, behind `RowsBrowser`): the whole screen, dark on the left for the text and darkening
  from the middle down to ~88 % behind the posters (it used to cover only the top right and leave a flat black third).
- Rows header title is the title's TMDB logo (`TitleLogoOr`, `CatalogRepository.titleLogo`, same choice as Details),
  up to 340×76 dp, always in the same 76 dp slot aligned bottom left (logo, one- or two-line written title, or empty
  while it is looked up), and the synopsis is always exactly 2 lines: the header never changes height, so the rows
  below never move (they used to jump with each logo). The written title when there is no logo or it fails to load. A
  black logo («Yo soy Rocky») is painted white (`ColorFilter.tint`), like the platforms do: dark = average of the
  strongest colour channel of its visible pixels < 0.3 (not luminance, which took the bright red Spider-Man for dark).
- Rows header data line, same look as Details (owner's choice): «★ 7,3 · 2026 · Película · Comedia · Crimen», grey and not
  bold, only the rating in green; «8 episodios nuevos» goes last, also in green.
- Mi lista: a series with new episodes says «3 episodios nuevos» under its poster, in white, instead of «year · genre».
- «Aclamadas · De todos los tiempos» only takes titles older than 5 years (newer ones are in «De los últimos años»):
  this year's releases with a burst of votes crept in.
- Rows header (`RowsBrowser`, Inicio and categories): 212 dp with 24 dp above the title, title first («★»-line and up to 3 synopsis lines, 2 when
  the title takes two), so the focused row fits whole and the next one peeks in below. The text is top-aligned: the
  title stays in the same place whatever the synopsis length. In a category its name goes
  with each row title («Españolas · Lo más popular»), not above the film title.
- Details: no source count under the buttons or the progress bar (removed at the owner's request; it is in the
  Sources section). That line only says why there are none (one line), never «Buscando fuentes…», and keeps a fixed
  28 dp slot (24 under a progress bar) whether empty or not, so nothing below moves when it appears or goes. For
  series that slot is the whole gap before the seasons. The collection row shows only the other films of the saga
  (no current film, no white marker bar).
- Details season chips follow the tabs rule: the chosen season is green text only (no veil, no bold) while the cursor
  is elsewhere; with the cursor in the season row only the focused chip is green, on the veil. Going down into the row,
  the cursor lands on the chosen season, not the first. The row runs edge to edge (margin inside the list, like the
  episodes), so chips scroll under the screen edges instead of being cut short; no border or fill,
  white text like the Details buttons, the pill only under the cursor.
- Player seeking shows no frame thumbnails (removed at the owner's request: they loaded slowly and made the app feel
  broken); ◀ ▶ pause and pick the point on the bar; 1.2 s after the last press it jumps there and plays on its own
  (OK jumps at once). A tap moves 10 s; holding moves continuously by real time held (`holdSeekStepMs`: 30, 75, 150,
  then 300 s of film per second), not by key repeats, so you can stop where you want. Holding always moves the bar
  and jumps on release, even with «Elegir punto» off. The «10 s» box in the middle shows only for a tap, never while holding. Do not bring thumbnails back.
- Billboard carousel indicator: only 4 dp dots, like Pepino IPTV: the current slide's in `AppColors.Accent`, the others
  faint white. No bar filling with time (owner's request).
- Progress bars are thin: 2 dp on posters, cards and episode rows, 3 dp in Details and the player. The watched part is
  white everywhere (posters, Seguir viendo, episodes, Details, player), owner's request: green is for the cursor. In
  the player only the 12 dp dot is green (the dot is what you move).
- Player controls: the times sit at both ends of the bar (elapsed left, remaining right); below it, play/pause
  and three line icons (audio, subtitles, playback), no help text. Play/pause is selectable like the icons (◀ from
  Audio; OK pauses or resumes). With the cursor on the icons the bar dims (thinner, grey times, no green dot). ▼ with the controls showing moves the cursor
  to the icons (on Subtitles), ◄ ► pick one and OK opens that icon's own small panel (only audio, only subtitles or
  only playback), in the top left corner, over the lightly dimmed film (`TracksPanel(initialColumn)`), not
  one big panel with three columns. Menu/Captions open the subtitles one directly. While the controls show, subtitles
  glide up (`SUBTITLE_LIFT`, 220 ms) so they never overlap, as Netflix and Apple TV do.
- Title logos (billboard, Details, player): the Spanish one from Spain (TMDB `iso_3166_1 = ES`, not the Mexican
  «Mi pobre angelito»); without one, the original in the production language, then a textless one
  (`TmdbImages.logo`). When the original language is not written in the Latin alphabet (Korean, Japanese…), the
  English logo goes before the original; without an English one, the original stays (owner's choice: no big written title). A
  logo in neither the app language nor English is marked (`TitleLogos`) and the title is written first in the small data
  line of the billboard, the rows header and Details («Signal • Serie • Crimen • 2016»), same size as the rest.
- The «3 NUEVOS» label is never drawn over a poster in Inicio, Series or Mi lista: the count is in the rows header.
- Coming back from a person or a saga film opened from Details, or from a page opened in Ajustes → Sistema, the cursor
  returns to the card or row that opened it.
- Profile editor: Ajustes style. Options are text, green when chosen, no fill or bold; the veil only under the cursor;
  round ring around the chosen colour.
- Player header, like Prime Video: the title's TMDB logo (`PlaybackRequest.logoUrl`, from Details) with only the
  episode («T1 E3 · Name») under it; the written title only when there is no logo or it fails to load. No technical
  badges on screen: resolution, HDR, codec and HW/CPU are the «Vídeo» line in the Reproducción panel.
- Film sources whose name has only the original title of a foreign film and states no language are copies in that language
  and are dropped (`withoutForeignCopies`, «Skrzat.Nowy.poczatek…» for «Pixie»).
- Playing has a media session (`PlaybackSessions`), one per ExoPlayer and always closed before it (`PlayerViewModel.release`):
  the Assistant and the phone can pause, seek, go to the next episode (`playNextNow`) and stop (closes the player), never
  change the item, tracks or speed. The player takes Android's audio focus. No `setHandleAudioBecomingNoisy`: that notice
  also fires for HDMI, which drops when the TV changes refresh rate.
- Player subtitles: only Spanish, English or unlabelled tracks are listed, and external search offers only Spanish and
  English (`SubtitleLanguages`). The file's own subtitles are drawn full screen (`EmbeddedSubtitleOverlay`), not in
  PlayerView's subtitle view, which only covers the picture: that made them smaller and higher than the appearance
  preview in widescreen films.
- Downloaded Spanish subtitles are read to tell Castilian from Latin American (`SpanishVariant`: vosotros/os/-áis
  vs ustedes and regional words), since sites tag both as «es». A Latin one is labelled «Español (Latino)», goes to
  the end of the search list, and the automatic pick skips to the next result (up to 3 more).
- Age rating (`AgeRatings`, `AgeBadge`): billboards and the Details fact line show the same coloured badge. TMDB's
  Spanish rating first, then US, DE, FR, GB, PT («7/i», «M/12», «12A» are understood); unrated titles show nothing.
- Track memory: the audio and subtitle picked by hand are remembered per title (`TrackMemoryRepository`, per
  profile) as a whole track (`TrackChoice`: language, label, forced, format and its position among same-language
  tracks), not just the language, and restored on resume (castellano vs latino, forced vs full, two identical
  Spanish subtitles). A downloaded subtitle is remembered too and downloaded again on resume; it shows as soon as it is downloaded
  (automatic sync runs behind it, quietly), since waiting for the sync left the film without subtitles for a minute or
  more. Its sync adjustment (by hand or automatic) is remembered too (`SavedTiming`) and reapplied, without
  syncing again, only for the same subtitle and the same video file. A remembered file subtitle waits for the text tracks instead of giving up on the first track list.
- Player track panel (audio, subtitles, playback): the chosen option only carries the green ✓; the veil and green
  text belong to the cursor (no green frame or fill on the selected option).
- Horizontal rows of posters/cards (Inicio and category rows, Details cast/collection/episodes, episode center) use
  `Modifier.keepHorizontalFocus()` (or the same `exit` rule): ▶ on the last item and ◀ on the first do nothing, so a
  short (non-looping) row never sends the cursor to another row.
- Mi lista hides the filters and the order button under 6 titles (`showsMyListControls`) and shows the backdrop of the
  title under the cursor, darker than in the rows because captions cover the whole screen.
- Mi lista focus: ▼ from the menu and ▲ from the posters always land on «Todo»; ▼ from any button goes to the first poster.
- Mi lista has one row above the posters: Todo · Series · Películas on the left and one «Orden: …» button on the right
  that cycles Recientes → Nuevos primero → A-Z. They follow the tabs rule: no fill or bold, the pill only under the cursor;
  the chosen filter is green text without pill while the cursor is on the posters, and only the focused word is green
  while the cursor is in that row. No «Mi lista» title, no «Mantén OK para opciones» hint, no «Ocultar
  completadas»: finished shows simply go to the end (`EpisodeReleaseRepository.isComplete` first checks the local
  watched list, so it only asks TMDB for shows that are nearly finished).
- «Elementos por fila» (Settings) applies to the Inicio sections and every category row: categories ask TMDB
  for the pages they need (`HomeExtrasSource.categoryRows(maxItems)`), splitting pages among rows that share a query
  so titles do not repeat.
- Genre names always come from the app's own table by TMDB id (`Texts.tmdbGenre`), because TMDB leaves some TV genres
  in English («Sci-Fi & Fantasy»).
- Billboard image (Inicio, Películas, Series) starts just under the menu (not behind it: heads behind the tabs were
  distracting) and runs down behind the category row (`FeaturedCarousel(bottomInset)` keeps the text and dots above
  it). Aligned to the top (`Alignment.TopCenter`), so the crop comes off the bottom: centred it cut heads. Faded to the
  background (black) at the top and at the bottom. ▼ from the tabs is set by hand (`LocalTopBarDown`).
- The billboard line under the title is not bold (only the age badge is). It is «Película · Comedia · 2026 [16+]»: no rating and no duration/seasons (owner's
  request; they are in Details and the rows header).
- The billboard carousel has 5 titles in Inicio, Películas and Series alike and they change every day
  (owner's request): a weekly pool of ~30 (`HomeExtrasSource.weeklyPool`, `kidsPool`) gives 5 a day, never repeating while others
  are left (`BillboardRotation.kt`). Not shown: what the profile has started or watched, nor in Series/Películas what Inicio has that day.
  No movie without good links goes on the billboard of Inicio or Películas: recent ones (last year) are checked on
  Torrentio (`hasGoodMovieLinks`: no cinema rips, dead or other-language links; English is fine) and that decides,
  whatever TMDB says; if the check fails, the TMDB release dates decide. Picks are chosen once a week. A movie TMDB
  still has only in cinemas is left out for its first 45 days without checking (fake «1080p» links are cinema
  recordings), and after that only links that say where they come from count (`UnwantedSources.saysHomeRelease`).
  Category rows (Películas and Series tabs) also drop movies still only in cinemas (`withoutCinemaOnlyItems`): they
  appear only in «En cines», in grey: the Inicio section and the Películas category `Category.IN_THEATERS` (second,
  after Plataformas: «En cartelera» and «Próximamente» rows, exempt from that filter).
- Removing a title from a row («Seguir viendo»…): its right-hand neighbour takes the same place on screen with the cursor
  (`RemoveFromRowTest`). Give the cursor back to the card BEFORE hiding a menu, or it jumps to the first visible card.
- Inicio billboards are a showcase only: the half-watched title was tried there (2.289) and removed at the owner's request,
  so whoever is watching does not see it. It is only behind «Seguir viendo».
- The billboard has no badge («La más popular», «Serie del momento»…): removed at the owner's request, it added nothing
  and cluttered the picture. `FeaturedBadge` still exists only to vary which titles the carousel picks.
- Media badges (4K, DV, Atmos…) are text only: white, 11 sp, thin border, no icon and no per-kind colours (only «CPU»,
  software decoding, is in `AppColors.Warning`). They never break into two lines; in the Details header they move together to the next
  line when they do not fit.
- Ratings: always the TMDB score with one decimal in the interface language (`String.format(Lang.locale, "%.1f", …)`,
  so «8,3» in Spanish), with a star, in `AppColors.Accent`: Details and the rows' hero (not the billboard). Never a
  percentage.
- Details buttons: only the main one («Reproducir»/«Reanudar») has an icon (▶); «Desde el inicio», «Fuentes»,
  «Tráiler» and «Más» are text only (owner's request: mixed icons looked uneven).
  Without the cursor they are white, not grey, and the lower half of the backdrop gets an extra left-to-right veil
  (masked to the bottom half), so the buttons read over bright images while the top right of the image stays clear.
- Details of a series: logo, buttons, seasons and the episode row (with title and duration) fit on screen together, so
  going down to the episodes barely scrolls and never cuts the logo (it used to rise 64 dp): 28 dp top padding (44 for
  movies), 12 dp before the seasons, `ProvideMinimalScroll(margin = 56.dp)` Episode cards are 180 dp wide and the
  Details logo at most 70 dp high (owner's choice: everything a bit smaller), so the focused episode grows from its
  centre, like every other card, without nudging the page down.
- Details progress bar: 26 dp under the buttons (the cursor pill made it look glued to «Reanudar»); only «Quedan 21 min» beside it, no episode code (the button above already says «Reanudar T7:E2»).
  Details rows that grow with the cursor leave room for it: 28 dp between episodes and collection posters, 24 dp
  between cast cards, so the focused one never touches its neighbours.
  An episode without a TMDB still (not aired yet) shows the series backdrop darkened, never an empty box.
  Episode cards always show their duration under the title, never «Quedan X min» (it would repeat the line above).
- Details Sources: providers and sources are clean rows (no grey bands, no bold), the pill only under the cursor. The
  panel has no box (like «Más»), is 480 dp wide on the right over `SourcesMenuScrim` and has no title (you just pressed «Fuentes»): only «Mostrar todas» and «Solo en español» as
  plain words (pill only under the cursor; «Solo en español» green when on, grey when off, no ✓), the episode («T1:E3 · Name», grey) on the left for series, and
  the list. Each source is one line («1080p DD+ 4.5 GB EN · ES · 38 semillas ⚡»; a Stremio addon's name goes last) and the
  file name shows only under the one with the cursor. The size of each source has the same size and weight as its languages («ES», «EN · ES»).
  No «Mantén OK en una fuente para descartarla» and no «59 visibles · 84 en total». No chevron. A cached source shows a thin line bolt (`LineIcons.Bolt`, 18 dp,
  `AppColors.Accent`; owner's choice over the «Al instante» text, the old filled bolt was too heavy), and a provider
  says «12 fuentes · 5 ⚡» with the same bolt in grey; it opens/closes with OK. Media badges stay text only.
- Details: holding OK on an episode plays it like OK (no options menu: download, watched and rating are in «Más»,
  which acts on the last focused episode). «Más» has no «Episodio al azar».
- Details «Más» for a series has five options at most and no section titles (owner's request: it was too long):
  «Sinopsis» (when cut), «Marcar como visto ›» (this episode / whole season, ✓ when done), «Borrar progreso» (only
  half-watched), «Descargar ›» (the download choices; pause/delete of this episode at their top), «Valorar ›» (this
  episode / the show) and «Mi lista». «Mi lista» and «Seguir» are one option: adding a series to Mi lista follows it
  for new-episode notices, removing it stops them. While «Más» or «Fuentes» is open only the backdrop and the logo (exactly where it was)
  show, bright on the left and dark behind the menu; the rest of Details is hidden at once (`hiddenWhile`) and comes back
  on closing. The page's buttons are disabled only after the menu has the cursor (`menuTookFocus`) and the page refuses
  focus while a menu is open: disabling them earlier dropped the cursor on a poster and the page jumped.
  Options that only mark or unmark (visto, Mi lista) leave «Más» open and the ✓ changes at once; Back from «Sinopsis»
  or the rating window returns to «Más» (the rating shows beside «Valorar»); starting a download returns to the menu;
  only «Borrar progreso» closes it.
  Movies use the same order: «Sinopsis», «Marcar vista», «Borrar progreso», «Descargar ›», «Valorar», «Mi lista».
- Details «Más» opens with «Sinopsis» when the synopsis is cut (`FullSynopsis`); the synopsis itself never takes the
  cursor. «Descargar varios ›» opens the download choices (no «…», no explanation line).
- Sources from Stremio addons say which addon brought them at the end of the line («12 semillas · Nebula»): the name from the
  addon's manifest (`StreamSource.addon`, read once per addon), else its host.
- Details text: no «Próximamente: T2:E5 · …» line under the header (the date is already on the episode card) and no
  «Creada por» / «Dirigida por» line (it is in «Reparto y equipo») and no «Mantén OK en un episodio…»
  hint. The synopsis is always 3 lines at most; when cut it ends in «…», is read whole from «Más» → «Sinopsis» (it used to take
  the cursor with ▲, which nobody found), which opens it whole in a window (`FullSynopsis`, ▼ ▲ scroll, Back closes). It used to unfold in place and the end fell
  off the screen with no way to reach it.
- Details header: the title, then one line «★ rating · year · duration · genre» (two genres at most) followed by the
  media badges of the source «Reproducir» will play (`autoPlaySource`), never of a broken or failed one.
- Details text sizes, like Netflix (logo and buttons stand out, the rest is small and light): the «★ …» line and the
  synopsis 14 sp, normal weight (the synopsis grey, `TextSecondary`); buttons stay 16 sp; season tabs 14 sp; «0/13
  vistos» 12 sp; episode titles 14 sp not bold and their duration/date 12 sp.
- The exit prompt (Back in the Inicio menu, `ExitConfirmationDialog`) is not a menu box: «¿Salir de Pepino+?» centred
  over the dimmed screen and two text buttons in a row, «Volver» and «Salir», with the tabs' pill; no logo, no icons,
  the cursor starts on «Volver» (owner's request: the list box looked cheap).
- Search keyboard (`SearchScreen`): bare letters on the background, no key boxes or bold; the faint pill and green letter only
  under the cursor. A–Z with Ñ in 7 columns and the digits as their own row; «Espacio», ⌫ and «Borrar todo», then «QWERTY»
  and «Teclado del sistema» in grey. The field is as wide as the keyboard and has no box, only a thin line below; the words of
  the last two rows start under the «A» and end under the «G»; ⌫ is the outline `LineIcons.Backspace`. Posters fill their column. Recent searches sit above «Lo más visto hoy» and
  store the title of the result opened, never what was typed. Coming down from the menu lands on the «A»; coming back from
  Details lands on the poster that was opened. The microphone at the end of the field (above the «G») dictates with the TV's
  own voice service (`VoiceSearch`, `SpeechRecognizer`; on the Mi Box Google's dictation window cannot be opened from another
  app); it is hidden where there is none, asks for the permission on first use and searches exactly like typed text.
- The profile PIN window (`PinDialog`) follows the same style: no box, border or lock icon; title, dots and a keypad
  of bare numbers centred over the dimmed screen, the pill only under the cursor. Every place that asks for a PIN uses
  `UnlockPinDialog`, which checks it through `ProfilePinChecker` (never `ProfilePin.matches` directly): it says how many
  tries are left and, after 5 failures, makes you wait 30 s, 1, 2 and then 5 min (kept on disk). PINs are stored as
  salted PBKDF2; the old SHA-256 ones still work and are converted when the right PIN is entered.
- Android TV's own home («Seguir viendo» rows, `WatchNextManager`) never gets titles from a profile with PIN. Opening one
  of those rows closes whatever is open over Inicio (`watchNextInterrupts`); a request older than 2 minutes is dropped.
- Details «Más» (`MoreSidePanel`) has no box and no icons: the options sit on the right over `MoreMenuScrim`
  (the backdrop and logo on the left, 95 % dark behind the options), text only, not bold, the pill under the cursor as wide as its text; the
  block always starts at the same point, 64 % of the width (`MORE_MENU_START`), submenus too; coming back from a submenu the cursor lands on
  the option that opened it, and closing «Más» or «Fuentes» returns it to that button; Details section titles are not bold; what is already done («En mi lista», «Visto») carries a green ✓ at
  the end. Row titles in Inicio (Seguir viendo, A continuación…) have no «Mantén OK para opciones» hint.
- Pill width: in text-only menus (Details «Más», the profile dropdown, the Settings side menu, option menus) the pill is
  as wide as the text. Rows with something on the right (Settings rows with a switch/value, Details providers and
  sources, player rows, downloads, categories) keep a full-width pill so the value reads as part of the row. No grey
  card behind unfocused rows (player track options and downloads had one).
- Option menus (`ActionMenuDialog`: Details «Más», long-press on a poster or an episode, broken source…) have no box,
  border or icons (owner's request: the icons looked templated): the options are centred text over a dimmed screen
  (at least 92 %, so the text behind does not show through), the pill (as wide as its text, not the whole menu) and green text under
  the cursor, like the exit prompt. The cursor cannot leave the menu (it used to fall on a poster behind), no «Atrás para cerrar» hint, and «Cerrar» is the
  last option (no «Cancelar» first). Long-press menus on a poster have no title.
- The updater falls back to the public `github.com/…/releases/latest` redirect when the GitHub API refuses (60
  requests an hour per home connection). Never poll the GitHub API in a tight loop from this network: it locks the
  TVs out of updates.
- The start-up screen (`SplashOverlay`) shows only the mark and «Pepino+»: no «CINE · SERIES» line, no progress bar
  and no green glow, on the flat app background (removed at the owner's request).
- The profile loading screen shows the avatar still: no spinning ring and no beat (both removed at the owner's request).
- Loading spinners are light cucumber green (`AppColors.Accent`), never white.
- Text fields: green border (`FocusStyle.Frame`) when focused.
- One flat background everywhere (`AppColors.Background`): no grey-to-black gradients behind the top bar or screens,
  and artwork scrims fade into `AppColors.Background`, not pure black.
- Profile avatars are round everywhere (`ProfileAvatar` defaults to `CircleShape`): «¿Quién está viendo?» (88 dp tiles,
  26 sp title), the top bar and its dropdown, the profile loading screen and profile editing.
- Top bar: the active profile avatar sits at the top left (no app logo or name there); tabs (16 sp) in the centre with Search last;
  a small grey clock, downloads and the app logo (`BrandMark`) on the right. ◀ from the first tab opens a Netflix-like dropdown under the
  avatar without OK (the avatar itself never takes focus, so focus falling top-left during a screen swap cannot flash
  it); the cursor starts on «Ajustes» («Salir» when it is not offered), never on another profile (the other profiles with PIN, then Settings and «Salir»; adding and editing profiles is in Settings → Perfiles, owner's request; the current profile is not listed, it shows top left; no box or border: a soft dark veil grows from the avatar's corner and fades out right and down; only the other profiles carry their avatar, «Ajustes» and «Salir» are text only, with the tabs' pill, like the exit prompt); Settings
  lives there (not in the exit dialog), not as a gear in the bar. Settings asks for the management
  PIN when any profile has one (`ProfileManagement.settingsNeedPin`) and is not offered in kids profiles. Tabs: only the
  focused tab sits on a pill (`FocusStyle.Fill`, `AppShapes.Pill`) with `FocusStyle.Content` text; with the cursor
  elsewhere the open tab is green text without the pill; while the cursor is in the tabs only the focused one is
  green. No bold, no scaling. Switching screens from the menu rebuilds the bar and focus comes back a few frames later:
  meanwhile the open tab keeps its pill (`TopBar(holdSelectedFocus)`), so it does not blink. Home
  category roulette: with focus on the row the centre category is green (`FocusStyle.Content`) on the same
  `FocusStyle.Fill` pill (no solid green box); with the cursor elsewhere it is white like the rest (owner's request: a
  green word below looked like a second cursor; being in the centre already marks it). Its labels are 16 sp, not bold, like the tabs. «Reproduce algo» and
  «Sorpréndeme» were removed at the owner's request: do not bring back random-pick entries.
- Inicio, Películas and Series are one floor: the billboard and the roulette, nothing below (▼ on the roulette does
  nothing; there is no lower floor of rows, removed at the owner's request). In Inicio the roulette holds its own
  sections (`HomeSection`): Seguir viendo (Continue + A continuación), Nuevos episodios, Para ti (Trakt), En cines,
  Novedades películas, Novedades series, Películas top, Series top; a section with nothing to show is not listed.
  Cinema-only or unreleased movies (no links) appear in Inicio only under «En cines», in grey: the owner uses it to see
  what is coming. The billboard takes its new movies from the home releases (`newMoviesQuery`) and the top rows and Para ti
  drop them (`withoutCinemaOnly`, `ReleaseWindowRepository.window`). OK
  opens the section's rows in place (`RowsBrowser`, like a category; Back returns to the roulette). Películas and
  Series keep the genre categories. Every time you enter Inicio, Películas or Series the roulette cursor lands on «Seguir viendo»
  when something is half-watched, else «Novedades películas» (Inicio) or «Estrenos» of the year (Películas; in January, last year's), else the first
  entry (`LocalTabVisit`); only coming back from a category, a section or Details keeps the one you left. Only Inicio asks TMDB for rows (`CatalogRepository.getHome`);
  the other tabs and kids profiles get none.
- «Aclamadas» in Películas and Series has three really different rows, not one list cut in pages: «De todos los
  tiempos» (≥ 7.5 with many votes), «De los últimos años» (≥ 7.5, released in the last 5 years) and «Joyas por
  descubrir» (≥ 7.5 with few votes); each row drops the titles of the rows above (`SharedRow`). Row names never repeat
  the category word («Aclamadas · Series aclamadas» was removed). The same goes for every category: the name goes in
  front once («Estrenos 2026 · Más vistos»), never again in the row title. «Clásicas» goes by era (Edad de oro up to
  1959, Años 60 y 70, Años 80 y 90; ≥ 7.5), so no film repeats. «Estrenos» has two categories whose year is worked out
  by itself: this year (`NEW_RELEASES`) and last year (`LAST_YEAR_RELEASES`), since the new one starts the year empty.
- «Plataformas» (`Category.PLATFORMS`) is the first category in Películas and Series, not in Inicio (the owner did not
  want movies and series mixed): one row per platform (Netflix, Prime Video, Max, Disney+, Apple TV+) with the most
  popular titles included in the subscription in Spain (`watch_region=ES`, flatrate). Names only, no logos. A title shows in
  one platform only, the first in that order that has it (owner's request: «El mentalista» in Netflix, Prime and Max
  made them look like the same catalogue); lower rows ask one more page per row above to fill the gaps. Its row titles
  are just the platform name, without the «Plataformas ·» prefix other categories get.
- Movie posters without sources yet (only in cinemas, or not released) are grey and a bit darker, and their caption says
  «Solo en cines» / «Próximamente» instead of «year · genre»; with the cursor they get their colour back. Decided from
  TMDB release dates (`ReleaseWindows.classify`: a digital/physical/TV date already past = available; cinema-only for
  at most 180 days, since TMDB misses digital dates of old films; festival screenings, which TMDB often files as cinema,
  and premieres never count as a release, not even filed as digital, so festival shorts stay grey). A film without an IMDb
  page never counts as available, because no provider can find it: «Solo en cines» if it reached a cinema in the last 180
  days, «Sin fuentes» otherwise; its Details says «… todavía no tiene fuentes». When the dates only suggest it is available
  (`ReleaseWindows.isGuess`: under 3 years old and no home release in Spain or an English-speaking country, e.g. only on
  Netflix Poland) the real links are checked (`CatalogRepository.hasUsableLinks`), and always for anything shown in a Spanish cinema or festival in the last 180 days,
  however old. Asked only for the posters on screen
  (`ReleaseWindowRepository`, 3 at a time, saved; non-available rechecked after 12 h) and handed to `PosterCard` through
  `LocalReleaseWindows`.
- Series with no episode aired yet get the same grey poster and «Próximamente» (`ReleaseWindowRepository` key
  `tv_<id>`, from TMDB TV details: no `last_episode_to_air` and first air date in the future or unknown).
- Turkish, Indian and Nepali films and series (`isUnwantedOrigin` on the TMDB DTOs: original language `tr` or country TR; an
  Indian language or Nepali, or India or Nepal as the only country, so English co-productions stay) are dropped from every TMDB list for
  all profiles (owner's request): rows, categories, billboard, search, a person's credits. Titles already in
  Seguir viendo or Mi lista are left alone.
- «Nuevos episodios» in Inicio uses clean posters (no «8 EPISODIOS NUEVOS» label, no episode text on the image): the
  header adds «8 episodios nuevos» in green to the data line and «Último: T1:E8 · 24 nov.» in grey under it.
- No «3 NUEVOS» label on posters in Seguir viendo or Mi lista either: in the Inicio rows the count goes in the
  header's green line.
- Trakt rating window (`RatingPickerDialog`, `BottomActionDialog`): centred over the dimmed screen like the other
  menus, title not bold, the stars on the soft pill under the cursor (no green frame), «◀ ▶ para elegir · OK para guardar».
- Top 10 rows show plain posters with title and caption like any row: no big rank numbers (removed at the owner's
  request).
- Settings rows (`FocusCard` and the rest) are clean rows on the background: no grey cards, no green frames, titles
  not bold; under the cursor the row gets the soft pill (`FocusStyle.Fill`) and a green title, like every other list.
- Settings → Perfiles (`ProfilesSection`), the first section: each profile opens its editor, plus «Añadir perfil». Not reachable from
  kids profiles (no Settings there); whoever entered with their own PIN needs the management PIN for the others
  (`ProfileManagement.profilesPin`). Deleting the active profile, or making it a kids one, goes to «¿Quién está viendo?».
- The Settings side menu (Perfiles, Servicios, Fuentes, Aspecto, Reproducción, Sistema) is text only, no icons (owner's
  request); the › at the end of rows that open another screen stays.
- Settings «Carpeta de descargas» shows no path: only, on the
  right, the disk with its arrows and «X libres de Y»: no explanation lines.
- Settings → Sistema rows that open a screen show only the title and a › (no «OK para abrir», no explanation line);
  OK on the version row opens `AboutLogoScreen`: the big logo with the start-up animation, «Pepino+» and the version.
- Settings → Fuentes: each source finder and each hideable source is its name plus a `SettingSwitch` (on = active /
  shown); no «Activado/Desactivado» or «Se muestra/Oculta» words and no grey description line.
- Settings values on the right (AllDebrid, 100, 1080p, 40 s, «Restaurar») are white, title size, never bold or green. A
  service's status always goes under its name. Playback and System are split with section titles.
- Switches (`SettingSwitch`): on = white knob on the right over a solid `AppColors.Success` track; off = white knob
  on the left over a grey track. Never the cursor green.
- Settings texts are short: most options have no grey line at all (`OnOffCard`/`CyclingSettingCard` skip a blank
  summary); at most one line of 6–8 plain words, only when the name is not enough (a warning, a non-obvious effect);
  a Settings page has no title of its own (its name is already green in the left menu) and no description sentence;
  no explanation paragraphs, no «Activado: … Desactivado: …», no jargon (caché, códecs, demux). Longer help goes on the
  screen the option opens.
- Type scale stays Pepino+'s own (`TypeScale`, a bit larger than Pepino IPTV's, for reading from the sofa). Lowered
  one step at the owner's request: body 16, secondary 14, section 22, screen title 28, cover 38, label 12 sp.

## Modules

- `app`: `MainActivity`, Hilt application/configuration, navigation, app-level DI, update handling, and episode-notification WorkManager code.
- `core:model`: JVM models and pure model logic. No Android UI dependencies.
- `core:domain`: JVM repository contracts, playback/source rules, episode rules, navigation holder, and coroutine helpers.
- `core:strings`: string resources (English/Spanish), `localizedStringResource`, and the mappings from model/domain enums to string resources (`ModelStrings.kt`, `DomainStrings.kt`, `ResolveStrings.kt`), so `core:model` and `core:domain` stay free of Android resources.
- `core:network`: Retrofit APIs and TMDB/Torrentio/Real-Debrid DTOs.
- `core:data`: Android repositories, profile-aware persistence, Trakt, subtitles, updates, and Hilt bindings.
- `core:media`: Media3 playback infrastructure and device capability detection.
- `core:ui`: shared Compose components, TV focus/scrolling behavior, icons, and theme.
- `feature:home`: Home, search, My List, episode center, and top navigation.
- `feature:details`: catalog Details, episode/season selection, source resolution, and playback handoff.
- `feature:player`: playback, audio/subtitle tracks, external subtitles, skip segments, and next episode.
- `feature:settings`: setup, settings, profiles, Trakt linking, and update UI.

Keep domain/model logic free of Android UI dependencies. New repository implementations usually need a `@Binds` binding in `core/data/.../di/DataModule.kt`.

## Important behavior and ownership

### Profiles and preferences

Watch progress, My List, followed shows, dismissed/notified episodes, and playback preferences are profile-aware. Interface language is app-wide and takes effect after restart; audio and subtitle preferences belong to the active profile.

The setup has four numbered steps: catalog, debrid, extra subtitles, then language/audio/subtitle preferences. A language change made in step 4 is deliberately deferred until Finish so it does not restart the setup midway. Do not move these preferences back into Welcome: doing so previously pushed Start/Later off-screen. Welcome tiles use equal weights, not fixed widths that overflow a 1080p TV.

### Navigation and playback

`SelectedContentHolder` carries the selected item, optional episode target, playback queue, and one-shot autoplay state. Continue Watching uses Details as an autoplay handoff so source resolution, Spanish-source policy, and resume-position behavior stay centralized. Do not build a second playback-resolution path in Home.

Some sources are never offered (owner's request, `UnwantedSources`, applied in `PrioritizeSourcesUseCase`, so Details,
Play, the player queue and downloads): cinema recordings (CAM, HDCAM, CAMRip, HDCAMRip, HQCAM, TS, HD-TS, HDTSRip, TeleSync, HDTC, TCRip, telecine;
bare CAM/TS only in capitals, because «.ts» is a file extension) and Latin-American-only Spanish (says latino/LAT and
nothing of castellano or the Spanish flag), and other languages: with the addon's flags one must be ES or EN (or
MULTI); without flags only a name that says another language (FRENCH, ITA, Dublado…) and nothing of Spanish or English
is dropped, since unlabelled releases are usually English.
Movies also drop sources whose name says another year (`isOtherYear`, one year of slack, file name first; numbers in the
title do not count): «Amanecer en la cosecha» (2026) offered «Mockingjay Part 2 (2015)» first because of its DV label.
Sources with 0 seeds are dropped too unless the debrid already has them («Al instante»), which play anyway.
Stremio addons that say things their own way are read too: `behaviorHints.cached` counts as «Al instante» (the Play
fallback queue only keeps addon sources that are), `behaviorHints.videoSize` is the size, «1,5 GB» has a decimal
comma, and a «🗣 Castellano · Japonés» line gives the languages (Nebula), since the title becomes the file name.

Details puts Nebula's sources first (`nebulaFirst`, owner's request), so they are the suggested one and what Play uses, only when
cached, inside the preferred quality, in castellano if the usual first one is, and not under 1080p if that one reaches it.
In «Fuentes» every finder starts folded.

«Fuentes» tidies what each finder shows (`tidySources`, view only: the player keeps every copy as a fallback): sources that
look identical are one line, cached ones go first, and only 10 show until «Ver las demás».

Resuming plays the same source as last time: the player saves it in `WatchProgress.sourceId` as a `SourcePick`
(id, file name, title, size), because some addons (MediaFusion, link-based ones) give a new id on every search, and
Details waits for it while providers are still pending (`waitingForSavedSource`) instead of starting the first one.

A source you leave for another one picked by hand (within 6 h of watching that title with it: bad audio sync, cuts…)
is remembered per profile and title (`SourceRejectionRepository`, series share it across episodes) and goes to the end
of the list next time, in Play, the «will play» pick and the fallback queue. It is not hidden; picking it again by hand
forgives it.

The player panel (Reproducción column) has «Fuente ›» when the queue has more than one source: it lists the queue
(quality · HDR · castellano, then size · provider · «Al instante») with the current one ticked, and picking one
switches without leaving, at the same position (`PlayerViewModel.pickSource`), re-applying your tracks and recording
the left source as rejected, like a switch from Details.

A cut once playback has started (`PlaybackRecovery`) is retried five times at the same position, waiting longer each
time (about 40 s in all); links refused by the server, or still failing after two tries, are resolved again for the
same source, since debrid links expire during long pauses. What was paused stays paused. Attempts start over only if
playback moved on since the last cut. After that, the error screen offers «Reintentar» and «Probar otra fuente» (back
to the Details source list; not for downloads). The sleep timer in minutes keeps counting in the next episode
(`SelectedContentHolder.carrySleepTimer`), since each episode opens a new player.

Details «Más» offers «Borrar progreso» for a half-watched movie or the selected episode (`DetailsViewModel.clearProgress`);
it never touches something already watched («Marcar como no visto» is for that).

Comet results get it only when one of the title's names has 5 letters or fewer (`matchesShortName`): it gave «Cider
Vinegar» for «C.I.D.». The title only has to appear as whole words («House MD», «Dr House» are fine). Long names it
gets right, and anime under its Japanese name must stay.
Recent movies (this year or last) get the title check (`ShowNameFilter`) on every Torrentio result, not just the
Spanish sites: Torrentio hangs other films on new ids («El gato con sombrero» 2026 brought «Chlapec / The Child»,
«Cat Cam»). Addons with their own format (Nebula) skip it, since their first line is not a release name.

In the «Seguir viendo» row OK opens Details on «Reanudar»; long-press offers Details, Remove, and Cancel. One-shot holder flags must be consumed/reset to prevent delayed playback on a later Details screen.

### Episode tracking

Use these shared paths rather than duplicating release/watched logic:

- `EpisodeReleaseRepository`: recent unwatched episodes and upcoming releases.
- `EpisodeTrackingRepository`: followed shows, dismissed episodes, notified episodes, and opt-in notification setting.
- `NewEpisodes`: pure candidate/date/release rules and date windows.

Recent releases use a 60-day window (it was 30; with 30 the Inicio section rarely showed more than one show); upcoming releases use the next 30 days. Dismissal is per episode, so a newer episode can produce a new badge. Counts currently inspect the latest aired season, not the show's complete history. The episode center loads only after its tab is first opened; the top-bar count appearing after that first visit is intentional and avoids startup request bursts.

Notifications are opt-in, followed-shows-only, and run through periodic WorkManager checks (12 hours with network). The first run establishes a baseline to avoid notifying for old releases. Preserve watched/dismissed filtering and Trakt synchronization. `@HiltWorker` requires the AndroidX Hilt compiler, worker factory, and `Configuration.Provider` wiring in `App.kt`.

### Changes for Trakt and downloads without space

Changes for Trakt (Mi lista, watched, removed progress, and scrobbles that fail) go through an on-disk queue per profile
(`PendingTraktChanges`): saved first, removed only when Trakt answers, sent again when the network returns and before
each sync, with the date they were made. While something is queued, `pull` never undoes it with what Trakt still says.
Do not call Trakt directly for a new kind of change: add it to the queue.

A download checks the space left before writing (`fitsOnDisk`) and counts what is already queued for that disk. A full
disk is not a network error: it stops with a clear message, keeps what it has and goes on with «Reanudar».

### Copying settings between TVs

Settings → Sistema has «Copiar a otra tele» (send) and «Copiar de otra tele» (receive); Welcome also offers «Copiar de
otra tele». `settings/transfer/ConfigTransfer` serves `ConfigBackupRepository.export()` on the home network only
(NanoHTTPD on port 47321 or a random one, announced by mDNS as `_pepinoplus._tcp`) for 10 minutes behind a 6-digit
code; 5 wrong codes lock it. The receiving TV finds it (or takes a typed address), restores and restarts. Nothing goes
through the internet or GitHub.

### Persistence and credentials

The repository is public. The release signing key comes from the `SIGNING_KEY_B64` Actions secret (base64 of the
`.p12`); never commit a keystore. Release APKs carry no secrets: CI only passes the Trakt client ID.

Most persistence uses profile-specific `SharedPreferences`; there is no Room database for watch state. If the encrypted store cannot be opened after three tries, `TokenStore` rebuilds it empty and the setup asks for the keys again; it never falls back to plain text. Tokens and user keys belong in `TokenStore` and the gitignored `local.properties`. Never print, commit, or copy credentials into notes, tests, screenshots, or documentation.

## Performance rules learned on the physical TV box

These are measured project-specific rules, not generic Compose advice. The reference device is the Nokia Streaming Box 8010. Lightweight UI was Off during several measurements, so the normal path must also be efficient.

### Full-screen artwork

- Do not add continuous backdrop zoom or a full-screen crossfade. Removing a 12-second zoom and a 350 ms crossfade reduced a measured path from 133 ms to 48 ms.
- The featured carousel uses static artwork and immediate slide changes. Preserve this unless a physical-device A/B test proves an alternative is faster.
- Lightweight mode skips changing row backdrops. Normal mode retains them. Do not request a new backdrop on every focus movement; the existing delayed hero update avoids that.
- Avoid new full-screen shadows, blur, entrance animations, or simultaneous backdrop compositing without measurement.

### Screen changes (measured on the Mi Box 4, worst frame)

- `NavHost` has no enter/exit transition on purpose: the default 700 ms fade draws two full screens at once. Together with
  composing the saga and cast two frames later (`showRest`), reopening Details went from ~190 ms to ~125 ms. When returning
  to a card or to a scrolled page, everything must be composed at once or focus/scroll are not restored.
- Details appears whole, not in parts (owner's request): the backdrop is up from the first frame, also while loading
  (`DetailsViewModel.openingItem`), so there is no black gap; texts, buttons and cast stay hidden until logo, saga and
  episodes are in (`detailsReady`, at most `REVEAL_MAX_MS`) and then fade in together in 150 ms. It must request the same
  backdrop URL as Home (`BackdropUrls.fullScreen`), which is already cached; it used to download a different size.
- The Home/Series/Movies wheel (`CategoryChipsRow`) measures each label once and draws only the visible ones on a Canvas.
  It used to be six `Text` per category (~120 in Movies); tab changes went from ~170 ms to ~110 ms. Keep it drawn.

### Recomposition and focus

- Cache formatted episode/date labels with `remember` at the item level. Caching these labels reduced a measured path from 97 ms to 44 ms. Do not repeatedly construct `SimpleDateFormat` during row recomposition.
- Avoid reading rapidly changing focus state during whole-screen composition. `RowsBrowser` deliberately uses snapshots/listeners for saved focus and delayed hero updates.
- Playback position updates are frequent. Episode-release flows should react to meaningful watched-key/dismissal/candidate changes, not every position update.
- Keep visible poster focus feedback (now `FocusStyle.PosterScale`, 1.12×, at the owner's request); removing scaling previously gave no speed improvement and made feedback worse.
- Preserve the order of clickable/focus handling before scaling in `PosterCard`; changing it caused vertical list jumps.
- Use explicit focus requesters/properties where geometric focus chooses the wrong TV destination. Test Back, held Up/Down, and returning from Details/player.

### R8 (release and benchmark builds)

- Release is minified and resource-shrunk with R8, without obfuscation; rules live in `app/proguard-rules.pro`. Anything
  created by name (reflection, JNI) needs a keep rule **with its constructor**: `-keep class X` alone does not keep it.
  The first attempt crashed on start because WorkManager's Room database had lost its constructor.
- Unit tests do not run minified code. After adding a library or reflection, install `:app:assembleBenchmark` (separate
  package, `.debug` suffix) on a TV before publishing, and check `app/build/outputs/mapping/benchmark/usage.txt`.
- Never relax the Tink/`security.crypto` rules: if the key store cannot be opened, `TokenStore` rebuilds it empty.

### Regex over long texts

- Never use `Regex.findAll` on a long text (a whole subtitle, a web page): on Android every match creates a new native
  matcher with its own copy of the full text, outside the Java heap. Reading a film subtitle word by word took
  1.48 GB and the TV killed the app (2.294). Scan the characters, or loop over one `Matcher` with `find()`.

### Storage

- The image disk cache is 150 MB on every device (`DeviceProfile.imageDiskCacheBytes`; it was 512 MB outside the Nokia
  and reached 585 MB on the Mi Box 4, which had ~950 MB free). On start, `App` deletes update APKs older than a day and
  downloaded subtitles older than 30 days. There is no «Borrar caché» button (owner's choice: automatic limits instead).

### Audio output

- Dolby/DTS goes untouched (passthrough) only when there is a digital audio output (HDMI, ARC/eARC, optical, USB).
  A TV playing on its own speakers decodes it to PCM (`Media3Factory.hasDigitalAudioOutput`): on the Xiaomi TV
  (MediaTek m7632) AC3 went through the chip's compress-offload output to the speakers and audio sometimes drifted
  from the picture after seeking.

### Network and concurrency

- Use `mapConcurrent(concurrency = 4)` for batches of show/season requests. Do not launch 40–50 unrestricted TMDB calls.
- `CatalogRepositoryImpl` caches airing and season data for six hours and uses per-key mutexes to deduplicate in-flight requests. Preserve both behaviors.
- Do not eagerly load all episode statuses at app startup merely to populate a badge.
- Full-season completion checks are expensive and should remain user-triggered and bounded.
- Image loads and full-screen composition are different costs; avoid new image requests unless they solve a measured problem.

### Changes that did not help in testing

Do not repeat these as presumed optimizations without new evidence:

- `w500` instead of `w780` hero images: no frame-time gain and extra image requests.
- Nested prefetch reduced from two cards to one: effectively unchanged. Keep two.
- Removing poster scaling: no improvement and worse visual feedback.
- A longer hero debounce: no improvement in the tested path.

Memory was not the observed bottleneck. Prioritize UI-thread work, draw submission, frame deadlines, and input latency.

## Compose/TV layout pitfalls

- Design for D-pad navigation and 1920x1080 output on the Nokia, not touch or phone layouts.
- Use `verticalScroll` for preference forms that can exceed the available height. Use equal-weight choices when every option must have the same width.
- Checkmark text changes intrinsic button width; use fixed/equal-weight containers for aligned options.
- Some Shield rendering paths lose clipping on scaled layers. Existing code often draws a shaped background directly instead of relying on clip; preserve that pattern where noted in comments.
- Full-width artwork cropped into a shorter box (carousel slide, rows backdrop) uses `Modifier.clipToBoundsOnCanvas()`
  (`core/ui/.../component/CanvasClip.kt`): if a layer clip is lost, a cropped 16:9 image would otherwise cover the top
  bar and the category row.
- `onBackKey` handles Compose TV focus-group behavior; do not replace it casually with a generic back listener.
- Row keys and virtual indexes preserve focus in looping rows and after item removal. Do not replace them with unstable positional keys.

## Build and tests

`gradlew` may not be executable in this checkout; invoke it through `bash`. The Android SDK comes from `sdk.dir` in
`local.properties` or from `ANDROID_HOME` (on macOS, `ANDROID_HOME="$HOME/Library/Android/sdk"`).

```bash
bash ./gradlew assembleDebug                               # "Pepino+ (pruebas)", com.suso.pepinoplus.debug
bash ./gradlew :app:assembleRelease -PsigningPassword=...  # signs with app/pepino.p12 (not in git: CI writes it from SIGNING_KEY_B64)
bash ./gradlew :app:assembleBenchmark                      # release-like, non-debuggable, debug package; for perf A/B tests

# Same test set CI runs, serially:
bash ./gradlew testDebugUnitTest :core:model:test :core:domain:test --continue --no-parallel

# One module / one class / one test:
bash ./gradlew :core:data:testDebugUnitTest
bash ./gradlew :core:domain:test --tests "com.shieldstream.tv.domain.NewEpisodesTest"
bash ./gradlew :core:domain:test --tests "*NewEpisodesTest.some test name"
```

`core:model` and `core:domain` are plain JVM modules (`test`); the rest are Android modules (`testDebugUnitTest`,
Robolectric). Run Robolectric tests with `--no-parallel`: parallel runs that download the Android jar collide.

Unit tests exist mainly in `core:model`, `core:domain`, `core:data`, and `core:media`. Add focused tests there for pure rules, persistence mappings, date filtering, and source/playback policy. There is no comprehensive Compose/UI or end-to-end suite. Compilation and unit tests do not validate D-pad focus, direct playback, notification delivery, or setup layout; verify those on a device.

Before changing code, inspect `git status` and relevant diffs. Multiple agents may edit this tree; do not revert unrelated work. Keep one measurable change per test build when evaluating performance.

## CI and releases

- `.github/workflows/build.yml` runs on every push: tests, then `:app:assembleRelease`. On `main` it also publishes a
  GitHub Release `vN` with `PepinoPlus.apk`, where N is the Actions run number; the in-app updater installs it.
  Pushing to `main` therefore ships an update to every TV in the house.
- Versioning is automatic: `versionCode = buildNumber` and `versionName = "2.$buildNumber"` from `-PbuildNumber`.
  Do not bump versions by hand. `docs/RELEASING.md` describes the old Bambi process and is outdated.
- Commit messages are short, in Spanish, and describe the user-visible change: they become the release notes shown on
  the TV (CI and the app drop trailer lines such as `Co-Authored-By:` and `Claude-Session:`).
- Signing: CI decodes the `SIGNING_KEY_B64` secret into `app/pepino.p12` and uses `SIGNING_PASSWORD`. The key is never
  committed (`*.p12` is ignored); it is the same key as always, so updates install over the existing app.
- CI writes only the Trakt client ID into `local.properties`; the Trakt secret is never passed because the APK is
  public. Locally `local.properties` holds keys and is never committed.
