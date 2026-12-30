package com.shieldstream.tv.home

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.Texts
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shieldstream.tv.domain.CatalogRepository
import com.shieldstream.tv.domain.SettingsRepository
import com.shieldstream.tv.model.CatalogItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SearchUiState {
    data object Loading : SearchUiState
    data class Suggestions(val items: List<CatalogItem>) : SearchUiState
    /** [locked]: solo en perfiles infantiles, lo que hay que pedir a un adulto; [pending]: claves ya pedidas. */
    data class Results(
        val query: String,
        val items: List<CatalogItem>,
        val locked: List<CatalogItem> = emptyList(),
        val pending: Set<String> = emptySet(),
    ) : SearchUiState
    data class Empty(val query: String) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context,
    private val catalogRepository: CatalogRepository,
    private val settings: SettingsRepository,
    private val texts: Texts,
    private val requests: com.shieldstream.tv.domain.RequestRepository,
    private val myList: com.shieldstream.tv.domain.MyListRepository,
    private val watchProgress: com.shieldstream.tv.domain.WatchProgressRepository,
) : ViewModel() {

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun consumeNotice() {
        _notice.value = null
    }

    fun showNotice(message: String) {
        _notice.value = message
    }

    /** Perfil infantil: pide a un adulto un título bloqueado. */
    fun requestTitle(item: CatalogItem) {
        requests.request(item)
        val current = _uiState.value as? SearchUiState.Results
        if (current != null) _uiState.value = current.copy(pending = current.pending + item.key)
        _notice.value = texts.get(StringsR.string.home_request_sent)
    }

    val qwerty: StateFlow<Boolean> = settings.searchQwerty.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun toggleKeyboardLayout() {
        viewModelScope.launch { settings.setSearchQwerty(!qwerty.value) }
    }

    // Búsquedas recientes: al abrir un resultado se guarda su título, no lo tecleado (quedaban palabras a medias: «strai», «muf»).
    private val recentPrefs = context.getSharedPreferences("search_recent", android.content.Context.MODE_PRIVATE)
    private val _recent = MutableStateFlow(loadRecent())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    private fun loadRecent(): List<String> =
        recentPrefs.getString(RECENT_KEY, null)?.split(RECENT_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()

    /** Guarda el título del resultado abierto; lo abierto desde «Lo más visto hoy» no es una búsqueda. */
    fun rememberSearch(item: CatalogItem) {
        if (_uiState.value !is SearchUiState.Results) return
        val q = item.title.trim().takeIf { it.length >= 2 } ?: return
        val updated = (listOf(q) + _recent.value.filterNot { it.equals(q, ignoreCase = true) }).take(MAX_RECENT)
        _recent.value = updated
        recentPrefs.edit().putString(RECENT_KEY, updated.joinToString(RECENT_SEPARATOR)).apply()
    }

    fun clearRecent() {
        _recent.value = emptyList()
        recentPrefs.edit().remove(RECENT_KEY).apply()
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Loading)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var suggestions: List<CatalogItem> = emptyList()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            suggestions = runCatching { catalogRepository.trending() }.getOrDefault(emptyList())
            if (_query.value.isBlank()) _uiState.value = SearchUiState.Suggestions(suggestions)
        }
    }

    fun type(char: Char) = setQuery(_query.value + char)

    fun backspace() = setQuery(_query.value.dropLast(1))

    fun clear() = setQuery("")

    fun setQuery(value: String) {
        _query.value = value
        searchJob?.cancel()
        val q = value.trim()
        if (q.length < 2) {
            _uiState.value = SearchUiState.Suggestions(suggestions)
            return
        }
        searchJob = viewModelScope.launch {
            delay(450)
            _uiState.value = SearchUiState.Loading
            runCatching {
                coroutineScope {
                    val allowed = async { catalogRepository.search(q) }
                    val outside = async { runCatching { catalogRepository.searchOutsideKids(q) }.getOrDefault(emptyList()) }
                    allowed.await() to outside.await()
                }
            }
                .onSuccess { (allowed, outside) ->
                    // Lo que un adulto ya aprobó deja de estar bloqueado.
                    val (approved, locked) = outside.partition { requests.isApproved(it) }
                    val items = com.shieldstream.tv.domain.SearchRanking.rank(q, (allowed + approved).distinctBy { it.key }, knownKeys())
                    _uiState.value = if (items.isEmpty() && locked.isEmpty()) {
                        SearchUiState.Empty(q)
                    } else {
                        SearchUiState.Results(q, items, locked, locked.filter(requests::isPending).map { it.key }.toSet())
                    }
                }
                .onFailure { e -> _uiState.value = SearchUiState.Error(e.message ?: texts.get(StringsR.string.home_search_error)) }
        }
    }

    /** Lo que el perfil ya conoce (Mi lista y lo empezado), con la misma clave que [CatalogItem.key]. */
    private fun knownKeys(): Set<String> = buildSet {
        myList.entries.value.forEach { add(it.key) }
        watchProgress.progress.value.keys.forEach { key ->
            val parts = key.split(':')
            when (parts.firstOrNull()) {
                "movie" -> parts.getOrNull(1)?.let { add("MOVIE_$it") }
                "tv" -> parts.getOrNull(1)?.let { add("TV_$it") }
            }
        }
    }

    private companion object {
        const val RECENT_KEY = "queries"
        const val RECENT_SEPARATOR = "\u001F"
        const val MAX_RECENT = 6
    }
}
