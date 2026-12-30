package com.shieldstream.tv.home

import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.AppColors

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.PosterCard
import com.shieldstream.tv.ui.component.tvClickable
import kotlinx.coroutines.delay
import com.shieldstream.tv.ui.component.LineIcons
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.ActionMenuDialog
import androidx.compose.foundation.lazy.grid.GridItemSpan

private const val LETTERS = "abcdefghijklmnñopqrstuvwxyz"
private const val DIGITS = "1234567890"
private const val LETTER_COLUMNS = 7
private val QWERTY_ROWS = listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm")

/** 7 filas de 46 dp y los dos huecos caben bajo el menú en los 540 dp de alto de la Mi Box. */
private val KEY_HEIGHT = 46.dp
private val BLOCK_GAP = 10.dp

private val MIN_CARD_WIDTH = 118.dp
private val CARD_GAP = 24.dp

/** Ancho del teclado, y también del campo «Buscar». */
private fun keyboardWidth(qwerty: Boolean): Dp = if (qwerty) 44.dp * 10 + 4.dp * 9 else 44.dp * 7 + 4.dp * 6

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    onItemClick: (CatalogItem) -> Unit,
    /** false: abierta al pasar el cursor por la pestaña; el cursor se queda en el menú. */
    focusOnOpen: Boolean = true,
    /** Cada vez que cambia, el cursor va al teclado (OK sobre «Buscar» ya abierto). */
    focusTick: Int = 0,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var lockedPick by remember { mutableStateOf<CatalogItem?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(3_500)
            viewModel.consumeNotice()
        }
    }
    lockedPick?.let { item ->
        ActionMenuDialog(
            title = item.title,
            onDismiss = { lockedPick = null },
            actions = listOf(
                ActionMenuItem(localizedStringResource(StringsR.string.home_ask_an_adult_action), AppIcons.Lock) {
                    viewModel.requestTitle(item)
                    lockedPick = null
                },
                ActionMenuItem(localizedStringResource(StringsR.string.settings_close), LineIcons.Close) { lockedPick = null },
            ),
        )
    }
    val qwerty by viewModel.qwerty.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()

    val firstKey = remember { FocusRequester() }
    val layoutKey = remember { FocusRequester() }
    val cardRequester = remember { FocusRequester() }
    var lastCardKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            withFrameNanos { }
            runCatching { firstKey.requestFocus() }
        }
    }
    LaunchedEffect(Unit) {
        // Abierta al pasar el cursor: el cursor se queda en el menú, salvo al volver de un resultado (vuelve a él).
        if (!focusOnOpen && lastCardKey == null) return@LaunchedEffect
        withFrameNanos { }
        val backOnCard = lastCardKey != null && run {
            repeat(4) {
                if (runCatching { cardRequester.requestFocus() }.isSuccess) return@run true
                delay(60)
            }
            false
        }
        if (!backOnCard) runCatching { firstKey.requestFocus() }
    }

    val voiceProblems = mapOf(
        VoiceProblem.NOT_HEARD to localizedStringResource(StringsR.string.home_voice_not_heard),
        VoiceProblem.NO_PERMISSION to localizedStringResource(StringsR.string.home_voice_no_permission),
        VoiceProblem.UNAVAILABLE to localizedStringResource(StringsR.string.home_voice_unavailable),
    )
    // Busca igual que lo tecleado: en un perfil infantil, con sus mismos límites.
    val voiceButton = rememberVoiceSearch(onText = viewModel::setQuery, onProblem = { viewModel.showNotice(voiceProblems.getValue(it)) })
    val listening = voiceButton?.voice?.listening == true

    val keyboard = LocalSoftwareKeyboardController.current
    val fieldRequester = remember { FocusRequester() }
    var systemKeyboard by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    LaunchedEffect(query, systemKeyboard) {
        if (!systemKeyboard && field.text != query) field = TextFieldValue(query, TextRange(query.length))
    }
    LaunchedEffect(systemKeyboard) {
        if (systemKeyboard) {
            withFrameNanos { }
            runCatching { fieldRequester.requestFocus() }
            keyboard?.show()
        }
    }
    fun closeSystemKeyboard() {
        keyboard?.hide()
        systemKeyboard = false
        runCatching { layoutKey.requestFocus() }
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            // Al bajar desde el menú de arriba, el cursor va al teclado (a la «A»), no a la carátula que quede debajo
            // de la lupa: antes caía en una de «Lo más visto hoy». Solo al bajar: si no, también desviaba al teclado el
            // cursor que vuelve a la carátula al cerrar una ficha.
            .focusProperties { enter = { if (it == FocusDirection.Down) firstKey else FocusRequester.Default } }
            .focusGroup(),
    ) {
        Column(
            Modifier
                .width(40.dp + keyboardWidth(qwerty) + 28.dp)
                .fillMaxHeight()
                // En la Mi Box (540 dp de alto) el teclado ABC no cabía y la última fila quedaba fuera; si alguna tele
                // tiene aún menos alto, la columna se desplaza con el cursor en vez de esconder teclas.
                .verticalScroll(rememberScrollState())
                .padding(start = 40.dp, top = 24.dp, end = 28.dp, bottom = 12.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    // Sin caja, como las teclas: solo una línea fina debajo, verde mientras se escribe con el teclado del sistema.
                    .drawBehind {
                        val line = 1.dp.toPx()
                        drawRect(
                            if (systemKeyboard || listening) FocusStyle.Content else Color.White.copy(alpha = 0.25f),
                            topLeft = Offset(0f, size.height - line),
                            size = Size(size.width, line),
                        )
                    }
                    .padding(start = 14.dp, end = if (voiceButton == null) 14.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Search, contentDescription = null, tint = AppColors.TextSecondary)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        value = field,
                        onValueChange = {
                            field = it
                            viewModel.setQuery(it.text.replace("\n", ""))
                        },
                        singleLine = true,
                        // Mientras escucha, en su sitio se lee lo que va entendiendo.
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = if (listening) Color.Transparent else Color.White),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { closeSystemKeyboard() }, onDone = { closeSystemKeyboard() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(fieldRequester)
                            .focusProperties { canFocus = systemKeyboard }
                            .onPreviewKeyEvent { event ->
                                val exit = event.key == Key.DirectionDown || event.key == Key.Back || event.key == Key.Escape
                                if (!exit) return@onPreviewKeyEvent false
                                if (event.type == KeyEventType.KeyUp) closeSystemKeyboard()
                                true
                            }
                            .onFocusChanged { if (!it.isFocused && systemKeyboard) systemKeyboard = false },
                    )
                    if (query.isEmpty() || listening) {
                        val heard = voiceButton?.voice?.partial.orEmpty()
                        Text(
                            text = when {
                                !listening -> localizedStringResource(StringsR.string.home_search)
                                else -> heard.ifEmpty { localizedStringResource(StringsR.string.home_voice_listening) }
                            },
                            color = if (listening && heard.isNotEmpty()) Color.White else AppColors.TextTertiary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Encima de la «G». Solo en las teles con servicio de voz.
                voiceButton?.let { button ->
                    KeyButton(onClick = button.onClick, width = 44.dp, color = if (listening) FocusStyle.Content else Color.White) {
                        Icon(LineIcons.Mic, contentDescription = localizedStringResource(StringsR.string.home_voice_search), tint = it, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OnScreenKeyboard(
                qwerty = qwerty,
                firstKeyRequester = firstKey,
                layoutKeyRequester = layoutKey,
                onChar = viewModel::type,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clear,
                onToggleLayout = viewModel::toggleKeyboardLayout,
                onSystemKeyboard = { systemKeyboard = true },
            )
        }

        Column(Modifier.weight(1f).fillMaxHeight().padding(top = 24.dp, end = 24.dp)) {
            val header = when (val s = state) {
                SearchUiState.Loading -> localizedStringResource(StringsR.string.home_searching)
                is SearchUiState.Suggestions -> localizedStringResource(StringsR.string.home_most_watched_today)
                is SearchUiState.Results -> localizedStringResource(StringsR.string.home_search_results_for, s.query)
                is SearchUiState.Empty -> localizedStringResource(StringsR.string.home_no_results_for, s.query)
                is SearchUiState.Error -> s.message
            }
            // Encima del título: «Lo más visto hoy» va justo sobre sus carátulas.
            if (state is SearchUiState.Suggestions && recent.isNotEmpty()) {
                RecentSearches(recent, onPick = viewModel::setQuery, onClear = viewModel::clearRecent)
            }
            Text(
                text = header,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            val items = when (val s = state) {
                is SearchUiState.Suggestions -> s.items
                is SearchUiState.Results -> s.items
                else -> emptyList()
            }
            val results = state as? SearchUiState.Results
            val locked = results?.locked.orEmpty()
            val pending = results?.pending.orEmpty()
            notice?.let { message ->
                Text(
                    text = message,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .padding(start = 12.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            // Las carátulas llenan su columna (antes medían siempre 118 dp, con mucho hueco entre ellas y el título cortado).
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val room = maxWidth - 24.dp
            val columns = ((room + CARD_GAP) / (MIN_CARD_WIDTH + CARD_GAP)).toInt().coerceAtLeast(1)
            val cardWidth = (room - CARD_GAP * (columns - 1)) / columns
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.key }) { item ->
                    PosterCard(
                        item = item,
                        onClick = {
                            viewModel.rememberSearch(item)
                            onItemClick(item)
                        },
                        onFocused = { lastCardKey = item.key },
                        width = cardWidth,
                        showCaption = true,
                        modifier = if (item.key == lastCardKey) Modifier.focusRequester(cardRequester) else Modifier,
                    )
                }
                if (locked.isNotEmpty()) {
                    item(key = "locked_header", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(top = 12.dp)) {
                            Text(
                                localizedStringResource(StringsR.string.home_ask_an_adult),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                            )
                            Text(
                                localizedStringResource(StringsR.string.home_ask_an_adult_hint),
                                color = AppColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    items(locked, key = { "locked_" + it.key }) { item ->
                        val asked = item.key in pending
                        PosterCard(
                            item = item,
                            onClick = { if (!asked) lockedPick = item },
                            onFocused = { lastCardKey = "locked_" + item.key },
                            width = cardWidth,
                            showCaption = true,
                            modifier = if ("locked_" + item.key == lastCardKey) Modifier.focusRequester(cardRequester) else Modifier,
                            overlay = { LockedOverlay(asked) },
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun OnScreenKeyboard(
    qwerty: Boolean,
    firstKeyRequester: FocusRequester,
    layoutKeyRequester: FocusRequester,
    onChar: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleLayout: () -> Unit,
    onSystemKeyboard: () -> Unit,
) {
    var toggled by remember { mutableStateOf(false) }
    LaunchedEffect(qwerty) {
        if (toggled) {
            withFrameNanos { }
            runCatching { layoutKeyRequester.requestFocus() }
        }
    }
    val fullWidth = keyboardWidth(qwerty)
    Column {
        // Los números, en su propio bloque: en ABC, debajo de las letras; en QWERTY, encima, como en un teclado de verdad.
        if (qwerty) {
            KeyRow(DIGITS, 44.dp, 4.dp, onChar, firstKeyRequester)
            Spacer(Modifier.height(BLOCK_GAP))
            QWERTY_ROWS.forEach { KeyRow(it, 44.dp, 4.dp, onChar) }
        } else {
            LETTERS.chunked(LETTER_COLUMNS).forEachIndexed { index, row ->
                KeyRow(row, 44.dp, 4.dp, onChar, firstKeyRequester.takeIf { index == 0 })
            }
            Spacer(Modifier.height(BLOCK_GAP))
            KeyRow(DIGITS, fullWidth / DIGITS.length, 0.dp, onChar)
        }
        Spacer(Modifier.height(BLOCK_GAP))
        // Lo de la izquierda empieza bajo la «A» y lo de la derecha acaba bajo la «G», en las dos filas.
        Box(Modifier.width(fullWidth)) {
            KeyButton(onClick = { onChar(' ') }, modifier = Modifier.align(Alignment.CenterStart)) {
                Text(localizedStringResource(StringsR.string.home_space), style = KeyWordStyle, color = it)
            }
            KeyButton(onClick = onBackspace, modifier = Modifier.align(Alignment.Center), width = 52.dp) {
                Icon(LineIcons.Backspace, contentDescription = localizedStringResource(StringsR.string.home_clear), tint = it, modifier = Modifier.size(24.dp))
            }
            KeyButton(onClick = onClear, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(localizedStringResource(StringsR.string.home_clear_all), style = KeyWordStyle, color = it, maxLines = 1)
            }
        }
        // Más discreta (en gris): se usa poco.
        Box(Modifier.width(fullWidth)) {
            KeyButton(
                onClick = {
                    toggled = true
                    onToggleLayout()
                },
                modifier = Modifier.align(Alignment.CenterStart).focusRequester(layoutKeyRequester),
                color = AppColors.TextSecondary,
            ) {
                Text(if (qwerty) "ABC" else "QWERTY", style = MaterialTheme.typography.bodyMedium, color = it)
            }
            KeyButton(onClick = onSystemKeyboard, modifier = Modifier.align(Alignment.CenterEnd), color = AppColors.TextSecondary) {
                Text(localizedStringResource(StringsR.string.home_system_keyboard), style = MaterialTheme.typography.bodyMedium, color = it, maxLines = 1)
            }
        }
    }
}

private val KeyWordStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal)

@Composable
private fun KeyRow(keys: String, keyWidth: Dp, gap: Dp, onChar: (Char) -> Unit, firstRequester: FocusRequester? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        keys.forEachIndexed { index, c ->
            val mod = if (index == 0 && firstRequester != null) Modifier.focusRequester(firstRequester) else Modifier
            KeyButton(width = keyWidth, onClick = { onChar(c) }, modifier = mod) {
                Text(c.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal), color = it)
            }
        }
    }
}

/** Tecla sin caja ni negrita, como los menús: el recuadro tenue y la letra verde solo salen donde está el cursor. */
@Composable
private fun KeyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** null: lo que mida su texto. */
    width: Dp? = null,
    color: Color = Color.White,
    content: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier)
            .height(KEY_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) FocusStyle.Fill else Color.Transparent)
            .tvClickable(onClick = onClick)
            .padding(horizontal = if (width == null) 14.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        content(if (focused) FocusStyle.Content else color)
    }
}

/** Candado sobre la carátula: el título no es infantil; si ya se pidió, lo indica. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.LockedOverlay(asked: Boolean) {
    Box(
        Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.55f)),
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
    ) {
        Icon(if (asked) AppIcons.Check else AppIcons.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = localizedStringResource(if (asked) StringsR.string.home_requested else StringsR.string.home_locked),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
        )
    }
}

/** Búsquedas recientes como pastillas: OK repite la búsqueda; la última, «Borrar», vacía la lista. */
@Composable
private fun RecentSearches(recent: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val en = com.shieldstream.tv.model.Lang.isEnglish
    Column(Modifier.padding(start = 12.dp, bottom = 10.dp)) {
        Text(
            if (en) "Recent searches" else "Búsquedas recientes",
            color = AppColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(bottom = 8.dp),
        )
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(recent.size) { index -> RecentChip(recent[index], highlighted = false) { onPick(recent[index]) } }
            item { RecentChip(if (en) "Clear" else "Borrar", highlighted = true, onClick = onClear) }
        }
    }
}

@Composable
private fun RecentChip(text: String, highlighted: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text,
        color = when {
            focused -> FocusStyle.Content
            highlighted -> AppColors.TextTertiary
            else -> Color.White
        },
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(50))
            .background(if (focused) FocusStyle.Fill else AppColors.Surface)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}
