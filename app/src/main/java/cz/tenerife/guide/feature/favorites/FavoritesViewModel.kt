package cz.tenerife.guide.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.domain.transport.StationRegistry
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state for the dedicated `Oblíbené` screen aggregating favorite stations, favorite TITSA
 * bus lines, main `(T)` hubs, and favorite Tenerife treks.
 */
data class FavoritesUiState(
    val stations: List<StationConfig> = emptyList(),
    val favoriteStationIds: Set<String> = emptySet(),
    val favoriteLines: Set<String> = emptySet(),
    val favoriteTreks: List<Trek> = emptyList(),
    val stationWeatherMap: Map<String, StationWeatherInfo> = emptyMap()
) {
    val totalCount: Int
        get() = favoriteStationIds.size + favoriteLines.size + favoriteTreks.size
}

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val stationRegistry: StationRegistry,
    private val transportPreferencesRepository: TransportPreferencesRepository,
    trekRepository: TrekRepository,
    private val trekPreferencesRepository: TrekPreferencesRepository,
    private val weatherProvider: TenerifeStationWeatherProvider
) : ViewModel() {

    private val weatherState = MutableStateFlow(weatherProvider.getWeatherSnapshot())

    val uiState: StateFlow<FavoritesUiState> = combine(
        stationRegistry.observeStations(),
        transportPreferencesRepository.settingsFlow,
        trekRepository.observeTreks(),
        trekPreferencesRepository.observePreferences(),
        weatherState
    ) { stations, settings, allTreks, trekPrefs, weatherMap ->
        val favTreks = allTreks.filter { it.id in trekPrefs.favoriteTrekIds }
        FavoritesUiState(
            stations = stations,
            favoriteStationIds = settings.favoriteStationIds,
            favoriteLines = settings.favoriteLines,
            favoriteTreks = favTreks,
            stationWeatherMap = weatherMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FavoritesUiState(
            stations = stationRegistry.getStations(),
            stationWeatherMap = weatherProvider.getWeatherSnapshot()
        )
    )

    init {
        viewModelScope.launch {
            val hubKeys = stationRegistry.getStations().filter { !it.isCustom }.map { it.id }
            weatherState.value = weatherProvider.refreshLivePlainText(hubKeys)
        }
    }

    fun onToggleFavoriteStation(stationId: String) {
        viewModelScope.launch {
            transportPreferencesRepository.toggleFavoriteStation(stationId)
        }
    }

    fun onToggleFavoriteLine(lineNumber: String) {
        viewModelScope.launch {
            transportPreferencesRepository.toggleFavoriteLine(lineNumber)
        }
    }

    fun onToggleFavoriteTrek(trekId: String) {
        viewModelScope.launch {
            trekPreferencesRepository.toggleFavorite(trekId)
        }
    }
}
