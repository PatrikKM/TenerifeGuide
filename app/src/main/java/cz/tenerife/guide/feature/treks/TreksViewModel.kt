package cz.tenerife.guide.feature.treks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.domain.treks.FilterAndSortTreksUseCase
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.treks.NewCustomTrekInput
import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.TrekFilter
import cz.tenerife.guide.core.model.treks.TrekRegion
import cz.tenerife.guide.core.model.treks.TrekRepository
import cz.tenerife.guide.core.model.treks.TrekSortOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TreksViewModel @Inject constructor(
    private val trekRepository: TrekRepository,
    private val userPreferencesRepository: TrekPreferencesRepository,
    private val filterAndSortTreks: FilterAndSortTreksUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)

    private val filterFlow: StateFlow<TrekFilter> = combine(
        savedStateHandle.getStateFlow(KEY_REGION, RegionFilter.ANAGA.name),
        savedStateHandle.getStateFlow(KEY_ROUTE_TYPE, ""),
        savedStateHandle.getStateFlow(KEY_TITSA_ONLY, false),
        savedStateHandle.getStateFlow(KEY_FAVORITES_ONLY, false),
        savedStateHandle.getStateFlow(KEY_SORT, TrekSortOption.DEFAULT.name)
    ) { regionName, routeTypeName, titsaOnly, favoritesOnly, sortName ->
        TrekFilter(
            region = enumValueOrDefault(regionName, RegionFilter.ANAGA),
            routeType = routeTypeName.takeIf { it.isNotBlank() }?.let {
                runCatching { RouteType.valueOf(it) }.getOrNull()
            },
            onlyTitsaAccessible = titsaOnly,
            onlyFavorites = favoritesOnly,
            sortOption = enumValueOrDefault(sortName, TrekSortOption.DEFAULT)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrekFilter()
    )

    private val _effects = MutableSharedFlow<TreksUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<TreksUiEffect> = _effects.asSharedFlow()

    val uiState: StateFlow<TreksUiState> = reloadTrigger
        .flatMapLatest {
            combine(
                trekRepository.observeTreks(),
                userPreferencesRepository.observePreferences(),
                filterFlow
            ) { allTreks, preferences, filter ->
                val visibleTreks = filterAndSortTreks(
                    treks = allTreks,
                    filter = filter,
                    favoriteIds = preferences.favoriteTrekIds
                )
                TreksUiState.Success(
                    treks = visibleTreks,
                    totalAvailableCount = allTreks.size,
                    filter = filter,
                    favoriteIds = preferences.favoriteTrekIds,
                    highContrastEnabled = preferences.highContrastEnabled
                ) as TreksUiState
            }.catch { error ->
                emit(
                    TreksUiState.Error(
                        message = error.message ?: "Nepodařilo se načíst offline databázi tras."
                    )
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TreksUiState.Loading
        )

    fun onEvent(event: TreksUiEvent) {
        when (event) {
            is TreksUiEvent.SelectRegion -> {
                savedStateHandle[KEY_REGION] = event.region.name
            }
            is TreksUiEvent.ToggleRouteType -> {
                val current = savedStateHandle.get<String>(KEY_ROUTE_TYPE).orEmpty()
                savedStateHandle[KEY_ROUTE_TYPE] =
                    if (current == event.routeType.name) "" else event.routeType.name
            }
            TreksUiEvent.ToggleTitsaOnly -> {
                val current = savedStateHandle.get<Boolean>(KEY_TITSA_ONLY) ?: false
                savedStateHandle[KEY_TITSA_ONLY] = !current
            }
            TreksUiEvent.ToggleFavoritesOnly -> {
                val current = savedStateHandle.get<Boolean>(KEY_FAVORITES_ONLY) ?: false
                savedStateHandle[KEY_FAVORITES_ONLY] = !current
            }
            is TreksUiEvent.SelectSort -> {
                savedStateHandle[KEY_SORT] = event.sortOption.name
            }
            TreksUiEvent.ResetFilters -> {
                savedStateHandle[KEY_REGION] = RegionFilter.ANAGA.name
                savedStateHandle[KEY_ROUTE_TYPE] = ""
                savedStateHandle[KEY_TITSA_ONLY] = false
                savedStateHandle[KEY_FAVORITES_ONLY] = false
                savedStateHandle[KEY_SORT] = TrekSortOption.DEFAULT.name
            }
            is TreksUiEvent.ToggleFavorite -> {
                viewModelScope.launch {
                    userPreferencesRepository.toggleFavorite(event.trekId)
                }
            }
            TreksUiEvent.ToggleHighContrast -> {
                val current = (uiState.value as? TreksUiState.Success)?.highContrastEnabled ?: false
                viewModelScope.launch {
                    userPreferencesRepository.setHighContrast(!current)
                }
            }
            is TreksUiEvent.OpenTrek -> {
                _effects.tryEmit(TreksUiEffect.NavigateToDetail(event.trekId))
            }
            is TreksUiEvent.AddCustomTrek -> {
                viewModelScope.launch {
                    trekRepository.addCustomTrek(event.input)
                        .onSuccess { savedTrek ->
                            ensureFilterShowsNewTrek(savedTrek.region, savedTrek.routeType, savedTrek.titsaAccessible)
                            _effects.tryEmit(TreksUiEffect.CustomTrekAdded(savedTrek.name))
                        }
                        .onFailure { error ->
                            _effects.tryEmit(
                                TreksUiEffect.CustomTrekError(
                                    error.message ?: "Failed to save custom GPX trail."
                                )
                            )
                        }
                }
            }
            TreksUiEvent.Retry -> {
                viewModelScope.launch {
                    trekRepository.refresh()
                    reloadTrigger.value += 1
                }
            }
        }
    }

    private fun ensureFilterShowsNewTrek(
        region: TrekRegion,
        routeType: RouteType,
        titsaAccessible: Boolean
    ) {
        val currentRegion = enumValueOrDefault(
            savedStateHandle.get<String>(KEY_REGION) ?: RegionFilter.ANAGA.name,
            RegionFilter.ANAGA
        )
        val regionMatches = when (currentRegion) {
            RegionFilter.ALL -> true
            RegionFilter.ANAGA -> region == TrekRegion.ANAGA
            RegionFilter.LOS_GIGANTES -> region == TrekRegion.LOS_GIGANTES || region == TrekRegion.TENO
            RegionFilter.OTHER -> region != TrekRegion.ANAGA && region != TrekRegion.LOS_GIGANTES
        }
        if (!regionMatches) {
            savedStateHandle[KEY_REGION] = RegionFilter.ALL.name
        }
        val activeType = savedStateHandle.get<String>(KEY_ROUTE_TYPE).orEmpty()
        if (activeType.isNotEmpty() && activeType != routeType.name) {
            savedStateHandle[KEY_ROUTE_TYPE] = ""
        }
        if (savedStateHandle.get<Boolean>(KEY_TITSA_ONLY) == true && !titsaAccessible) {
            savedStateHandle[KEY_TITSA_ONLY] = false
        }
        if (savedStateHandle.get<Boolean>(KEY_FAVORITES_ONLY) == true) {
            savedStateHandle[KEY_FAVORITES_ONLY] = false
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)

    private companion object {
        const val KEY_REGION = "filter_region"
        const val KEY_ROUTE_TYPE = "filter_route_type"
        const val KEY_TITSA_ONLY = "filter_titsa_only"
        const val KEY_FAVORITES_ONLY = "filter_favorites_only"
        const val KEY_SORT = "filter_sort"
    }
}
