package cz.tenerife.guide.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.domain.transport.DepartureRepository
import cz.tenerife.guide.core.domain.transport.StationRegistry
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.core.model.transport.DepartureDetail
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.navigation.DepartureDetailRoute
import cz.tenerife.guide.core.time.CanaryClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DepartureDetailViewModel(
    private val stationId: String,
    private val departureId: String,
    private val stationRegistry: StationRegistry,
    private val departureRepository: DepartureRepository,
    private val canaryClock: CanaryClock,
    private val userPreferencesRepository: TransportPreferencesRepository? = null,
    private val navigationBridge: TransitNavigationBridge? = null,
    coroutineScopeOverride: CoroutineScope? = null,
    enableClockTicker: Boolean = true
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        stationRegistry: StationRegistry,
        departureRepository: DepartureRepository,
        canaryClock: CanaryClock,
        userPreferencesRepository: TransportPreferencesRepository,
        navigationBridge: TransitNavigationBridge
    ) : this(
        stationId = savedStateHandle.toRoute<DepartureDetailRoute>().stationId,
        departureId = savedStateHandle.toRoute<DepartureDetailRoute>().departureId,
        stationRegistry = stationRegistry,
        departureRepository = departureRepository,
        canaryClock = canaryClock,
        userPreferencesRepository = userPreferencesRepository,
        navigationBridge = navigationBridge,
        coroutineScopeOverride = null,
        enableClockTicker = true
    )

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow<DepartureDetailUiState>(DepartureDetailUiState.Loading)
    val uiState: StateFlow<DepartureDetailUiState> = _uiState.asStateFlow()

    private var loadedStation: StationConfig? = null
    private var loadedDeparture: Departure? = null
    private var selectedTripId: String = departureId
    private var isLineFavorite: Boolean = false

    init {
        loadDetail()
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                prefsRepo.settingsFlow.collectLatest { settings ->
                    val currentDeparture = loadedDeparture
                    if (currentDeparture != null) {
                        isLineFavorite = settings.isLineFavorite(currentDeparture.lineNumber)
                        emitActiveDetail()
                    }
                }
            }
        }
        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    delay(1_000L)
                    val currentState = _uiState.value
                    if (currentState is DepartureDetailUiState.Success) {
                        _uiState.value = currentState.copy(currentCanaryTime = canaryClock.now())
                    }
                }
            }
        }
    }

    fun loadDetail() {
        activeScope.launch {
            _uiState.value = DepartureDetailUiState.Loading
            try {
                val station = stationRegistry.getStationById(stationId)
                if (station == null) {
                    _uiState.value = DepartureDetailUiState.Empty(
                        message = "Stanice nebyla v registru nalezena."
                    )
                    return@launch
                }

                val departure = departureRepository.getDepartureById(stationId, departureId)
                    ?: navigationBridge?.findContextualDeparture(stationId, departureId)
                if (departure == null) {
                    _uiState.value = DepartureDetailUiState.Empty(
                        message = "Vybraný spoj už není v aktuální nabídce odjezdů."
                    )
                    return@launch
                }

                loadedStation = station
                loadedDeparture = departure
                if (selectedTripId != departure.id &&
                    departure.upcomingTrips.none { it.tripId == selectedTripId }
                ) {
                    selectedTripId = departure.id
                }
                emitActiveDetail()
            } catch (e: Exception) {
                _uiState.value = DepartureDetailUiState.Error(
                    message = e.message ?: "Chyba při načítání detailu spoje."
                )
            }
        }
    }

    fun onToggleFavoriteLine() {
        val prefsRepo = userPreferencesRepository ?: return
        val lineNumber = loadedDeparture?.lineNumber ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteLine(lineNumber)
        }
    }

    fun onSelectUpcomingTrip(tripId: String) {
        if (selectedTripId == tripId) return
        val departure = loadedDeparture ?: return
        val exists = departure.id == tripId || departure.upcomingTrips.any { it.tripId == tripId }
        if (!exists) return
        selectedTripId = tripId
        emitActiveDetail()
    }

    fun onSelectOriginalTrip() {
        val departure = loadedDeparture ?: return
        if (selectedTripId == departure.id) return
        selectedTripId = departure.id
        emitActiveDetail()
    }

    private fun emitActiveDetail() {
        val station = loadedStation ?: return
        val baseDeparture = loadedDeparture ?: return
        val departure = baseDeparture.copy(isFavorite = isLineFavorite)
        val selectedUpcoming = departure.upcomingTrips.firstOrNull { it.tripId == selectedTripId }

        val detail = if (selectedUpcoming != null) {
            DepartureDetail(
                station = station,
                departure = departure,
                activeTripId = selectedUpcoming.tripId,
                activeScheduledDeparture = selectedUpcoming.scheduledDeparture,
                activeDelayMinutes = selectedUpcoming.delayMinutes,
                activeStops = selectedUpcoming.stops,
                upcomingTrips = departure.upcomingTrips,
                activeTravelDurationMinutes = selectedUpcoming.travelDurationMinutes
                    ?: departure.travelDurationMinutes,
                activePlatformLabel = selectedUpcoming.platformLabel
                    ?: departure.platformLabel,
                activeDestination = selectedUpcoming.destination
                    ?: departure.destination,
                activeDayNote = selectedUpcoming.dayNote,
                isLastTripOfDay = departure.isLastTripOfDay,
                activeIsLiveTracked = selectedUpcoming.isLiveTracked
            )
        } else {
            DepartureDetail(
                station = station,
                departure = departure,
                activeTripId = departure.id,
                activeScheduledDeparture = departure.scheduledDeparture,
                activeDelayMinutes = departure.delayMinutes,
                activeStops = departure.stops,
                upcomingTrips = departure.upcomingTrips,
                activeTravelDurationMinutes = departure.travelDurationMinutes,
                activePlatformLabel = departure.platformLabel,
                activeDestination = departure.destination,
                activeDayNote = null,
                isLastTripOfDay = departure.isLastTripOfDay,
                activeIsLiveTracked = departure.isLiveTracked
            )
        }

        _uiState.value = DepartureDetailUiState.Success(
            detail = detail,
            currentCanaryTime = canaryClock.now()
        )
    }
}
