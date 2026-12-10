package com.shieldstream.tv.home

import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.strings.R as StringsR
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shieldstream.tv.domain.CatalogRepository
import com.shieldstream.tv.domain.SettingsRepository
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.strings.Texts
import com.shieldstream.tv.strings.categoryTitle
import com.shieldstream.tv.strings.localizedTitle
import com.shieldstream.tv.ui.component.onBackKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun CategoryScreen(
    category: Category,
    filter: HomeFilter,
    onItemClick: (CatalogItem) -> Unit,
    onBack: () -> Unit,
    viewModel: CategoryViewModel = hiltViewModel(key = "category_${category.name}_${filter.name}"),
) {
    LaunchedEffect(category, filter) { viewModel.load(category, filter) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(AppColors.Background).onBackKey(enabled = true) { onBack() }) {
        when (val s = state) {
            HomeUiState.Loading -> HomeSkeleton()
            is HomeUiState.Error -> HomeError(s.message, onRetry = { viewModel.load(category, filter, force = true) })
            is HomeUiState.Content -> RowsBrowser(
                rows = s.rows,
                onItemClick = onItemClick,
                onRemoveContinue = {},
                onRemoveMyList = {},
                onExitTop = null,
                onBack = onBack,
                // En Plataformas cada fila ya dice cuál es («Netflix»): sin «Plataformas ·» delante.
                header = if (category == Category.PLATFORMS) null else category.localizedTitle(),
                centeredFocus = true,
            )
        }
    }
}

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val texts: Texts,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = combine(_uiState, settings.homeRowItemLimit) { state, maxItems ->
        if (state !is HomeUiState.Content) return@combine state
        state.copy(rows = state.rows.map { it.withItemLimit(maxItems) })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState.Loading)
    private var loaded: Triple<Category, HomeFilter, Int>? = null

    fun load(category: Category, filter: HomeFilter, force: Boolean = false) {
        viewModelScope.launch {
            // Antes las filas se pedían siempre con una página de TMDB (20 títulos) y el ajuste solo podía recortar.
            val maxItems = settings.homeRowItemLimit.first()
            val key = Triple(category, filter, maxItems)
            if (!force && loaded == key && _uiState.value is HomeUiState.Content) return@launch
            loaded = key
            _uiState.value = HomeUiState.Loading
            runCatching { catalogRepository.getCategoryRows(category, filter, maxItems) }
                .onSuccess { rows ->
                    _uiState.value = if (rows.isEmpty()) {
                        HomeUiState.Error(texts.get(StringsR.string.home_category_empty, texts.categoryTitle(category)))
                    } else {
                        HomeUiState.Content(rows)
                    }
                }
                .onFailure { _uiState.value = HomeUiState.Error(it.message ?: texts.get(StringsR.string.home_category_load_error, texts.categoryTitle(category))) }
        }
    }
}
