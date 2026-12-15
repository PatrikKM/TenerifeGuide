package cz.tenerife.guide.feature.trek_detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import cz.tenerife.guide.core.domain.treks.BuildMapyComUrlUseCase
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.TrekRepository
import cz.tenerife.guide.core.navigation.TrekDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrekDetailViewModel @Inject constructor(
    private val trekRepository: TrekRepository,
    private val userPreferencesRepository: TrekPreferencesRepository,
    private val buildMapyComUrl: BuildMapyComUrlUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val route: TrekDetailRoute = savedStateHandle.toRoute()
    private val trekId: String = route.trekId
    private val isCustomDeleted = MutableStateFlow(false)

    private val autoNavigateOverride = savedStateHandle.getStateFlow<Boolean?>(
        key = KEY_AUTO_NAVIGATE,
        initialValue = null
    )

    private val _effects = MutableSharedFlow<TrekDetailUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<TrekDetailUiEffect> = _effects.asSharedFlow()

    init {
        if (!savedStateHandle.contains(KEY_AUTO_NAVIGATE)) {
            viewModelScope.launch {
                val defaultValue = userPreferencesRepository.observePreferences().first().autoNavigateDefault
                if (!savedStateHandle.contains(KEY_AUTO_NAVIGATE)) {
                    savedStateHandle[KEY_AUTO_NAVIGATE] = defaultValue
                }
            }
        }
    }

    val uiState: StateFlow<TrekDetailUiState> = combine(
        trekRepository.observeTrekById(trekId),
        userPreferencesRepository.observePreferences(),
        autoNavigateOverride,
        isCustomDeleted
    ) { trek, preferences, overrideNavigate, deleted ->
        if (trek == null) {
            if (deleted) {
                TrekDetailUiState.Loading
            } else {
                TrekDetailUiState.Error("Trasa s ID \"$trekId\" nebyla v offline katalogu nalezena.")
            }
        } else {
            val autoNavigate = overrideNavigate ?: preferences.autoNavigateDefault
            val mapyUrl = buildMapyComUrl(
                coordinates = trek.coordinates,
                navigate = autoNavigate
            )
            TrekDetailUiState.Success(
                trek = trek,
                isFavorite = trek.id in preferences.favoriteTrekIds,
                autoNavigate = autoNavigate,
                mapyUrl = mapyUrl,
                demoModeEnabled = preferences.demoModeEnabled
            )
        }
    }
        .catch { error ->
            emit(
                TrekDetailUiState.Error(
                    error.message ?: "Nepodařilo se načíst detail trasy."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TrekDetailUiState.Loading
        )

    fun onEvent(event: TrekDetailUiEvent) {
        when (event) {
            TrekDetailUiEvent.NavigateBack -> {
                _effects.tryEmit(TrekDetailUiEffect.NavigateBack)
            }

            TrekDetailUiEvent.ToggleFavorite -> {
                viewModelScope.launch {
                    userPreferencesRepository.toggleFavorite(trekId)
                }
            }

            is TrekDetailUiEvent.SetAutoNavigate -> {
                savedStateHandle[KEY_AUTO_NAVIGATE] = event.enabled
                viewModelScope.launch {
                    userPreferencesRepository.setAutoNavigateDefault(event.enabled)
                }
            }

            TrekDetailUiEvent.OpenInMapyCom -> {
                val current = uiState.value as? TrekDetailUiState.Success ?: return
                _effects.tryEmit(TrekDetailUiEffect.OpenExternalUrl(current.mapyUrl))
            }

            TrekDetailUiEvent.CopyMapyUrl -> {
                val current = uiState.value as? TrekDetailUiState.Success ?: return
                _effects.tryEmit(TrekDetailUiEffect.CopyUrlToClipboard(current.mapyUrl))
            }

            is TrekDetailUiEvent.OpenTitsaLine -> {
                _effects.tryEmit(TrekDetailUiEffect.NavigateToTitsaLine(event.lineNumber))
            }

            TrekDetailUiEvent.DeleteCustomTrek -> {
                val current = uiState.value as? TrekDetailUiState.Success ?: return
                if (!current.trek.isUserCustom) return
                viewModelScope.launch {
                    trekRepository.deleteCustomTrek(trekId)
                        .onSuccess {
                            isCustomDeleted.value = true
                            if (current.isFavorite) {
                                userPreferencesRepository.toggleFavorite(trekId)
                            }
                            _effects.tryEmit(TrekDetailUiEffect.CustomTrekDeleted(current.trek.name))
                        }
                        .onFailure { error ->
                            _effects.tryEmit(
                                TrekDetailUiEffect.CustomTrekDeleteError(
                                    error.message ?: "Failed to delete custom trail."
                                )
                            )
                        }
                }
            }
        }
    }

    fun buildRouteFromOriginUrl(origin: GeoPoint): String? {
        val current = uiState.value as? TrekDetailUiState.Success ?: return null
        return buildMapyComUrl.buildRouteFromOrigin(
            origin = origin,
            trekCoordinates = current.trek.coordinates,
            navigate = current.autoNavigate
        )
    }

    private companion object {
        const val KEY_AUTO_NAVIGATE = "detail_auto_navigate"
    }
}
