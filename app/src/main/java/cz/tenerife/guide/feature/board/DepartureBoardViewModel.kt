package cz.tenerife.guide.feature.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncController
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.data.transport.gtfs.GtfsTimeParser
import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.gtfs.StopSearchGroup
import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.data.transport.repository.AdaptiveDepartureRepository
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.domain.transport.DepartureRepository
import cz.tenerife.guide.core.domain.transport.StationRegistry
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.transport.AppSettings
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.feature.lines.OfflineTimetableLookup
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DepartureBoardViewModel(
    private val stationRegistry: StationRegistry,
    private val departureRepository: DepartureRepository,
    private val canaryClock: CanaryClock,
    private val gtfsSyncController: GtfsSyncController? = null,
    private val userPreferencesRepository: TransportPreferencesRepository? = null,
    private val trekPreferencesRepository: TrekPreferencesRepository? = null,
    private val gtfsDao: GtfsDao? = null,
    private val weatherProvider: TenerifeStationWeatherProvider? = null,
    private val navigationBridge: TransitNavigationBridge? = null,
    coroutineScopeOverride: CoroutineScope? = null,
    enableClockTicker: Boolean = true,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val searchDebounceMs: Long = 120L
) : ViewModel() {

    @Inject
    constructor(
        stationRegistry: StationRegistry,
        departureRepository: DepartureRepository,
        canaryClock: CanaryClock,
        gtfsSyncController: GtfsSyncController,
        userPreferencesRepository: TransportPreferencesRepository,
        trekPreferencesRepository: TrekPreferencesRepository,
        gtfsDao: GtfsDao,
        weatherProvider: TenerifeStationWeatherProvider,
        navigationBridge: TransitNavigationBridge
    ) : this(
        stationRegistry = stationRegistry,
        departureRepository = departureRepository,
        canaryClock = canaryClock,
        gtfsSyncController = gtfsSyncController,
        userPreferencesRepository = userPreferencesRepository,
        trekPreferencesRepository = trekPreferencesRepository,
        gtfsDao = gtfsDao,
        weatherProvider = weatherProvider,
        navigationBridge = navigationBridge,
        coroutineScopeOverride = null,
        enableClockTicker = true,
        ioDispatcher = Dispatchers.IO,
        searchDebounceMs = 120L
    )

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val selectedStationId = MutableStateFlow(stationRegistry.getDefaultStation().id)
    private val searchQuery = MutableStateFlow("")
    private val onlyFavoritesFilter = MutableStateFlow(false)
    private val selectedDirectionFilter = MutableStateFlow<String?>(null)
    private val contextualLineDepartures = MutableStateFlow<Pair<String, List<Departure>>?>(null)
    private val transientCustomStations = MutableStateFlow<List<StationConfig>>(emptyList())
    private val isRefreshing = MutableStateFlow(false)
    private val currentCanaryTime = MutableStateFlow(canaryClock.now())
    private val refreshTrigger = MutableStateFlow(0)
    private var initialStationRestored = false

    private val _stopSearchResults = MutableStateFlow<List<StopSearchGroup>>(emptyList())
    val stopSearchResults: StateFlow<List<StopSearchGroup>> = _stopSearchResults.asStateFlow()

    private val _globalSearchState = MutableStateFlow(GlobalBoardSearchState())
    val globalSearchState: StateFlow<GlobalBoardSearchState> = _globalSearchState.asStateFlow()

    private val stationWeatherState = MutableStateFlow<Map<String, StationWeatherInfo>>(
        weatherProvider?.getWeatherSnapshot() ?: emptyMap()
    )

    private var stopSearchJob: Job? = null
    private var globalSearchJob: Job? = null

    @Volatile
    private var cachedGtfsStops: List<GtfsStopEntity>? = null

    @Volatile
    private var cachedStopsMetadataMillis: Long? = null

    @Volatile
    private var cachedBusRoutes: List<GlobalLineMatch>? = null

    @Volatile
    private var cachedRoutesMetadataMillis: Long? = null

    private val _syncErrorEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val syncErrorEvents: SharedFlow<String> = _syncErrorEvents.asSharedFlow()

    private val syncStateFlow: StateFlow<GtfsSyncState> =
        gtfsSyncController?.syncState ?: MutableStateFlow(GtfsSyncState.Idle)

    private val settingsFlow =
        userPreferencesRepository?.settingsFlow ?: flowOf(AppSettings())

    private val trekPreferencesFlow =
        trekPreferencesRepository?.observePreferences() ?: flowOf(UserPreferences())

    private val stationsFlow = combine(
        stationRegistry.observeStations(),
        transientCustomStations
    ) { registered, transient ->
        val seenIds = HashSet<String>(registered.size + transient.size)
        val combined = ArrayList<StationConfig>(registered.size + transient.size)
        for (st in registered) {
            if (seenIds.add(st.id)) combined.add(st)
        }
        for (st in transient) {
            if (seenIds.add(st.id)) combined.add(st)
        }
        combined
    }

    private val selectedStationFlow = combine(
        stationsFlow,
        selectedStationId
    ) { stations, chosenId ->
        stations.firstOrNull { it.id == chosenId }
            ?: stations.firstOrNull()
            ?: stationRegistry.getDefaultStation()
    }

    val chromeState: StateFlow<BoardChromeState> = combine(
        stationsFlow,
        selectedStationFlow,
        currentCanaryTime,
        searchQuery,
        isRefreshing,
        departureRepository.observeDataSourceMode(),
        departureRepository.observeLastUpdated(),
        departureRepository.observeLastLiveUpdated(),
        syncStateFlow,
        settingsFlow,
        onlyFavoritesFilter,
        trekPreferencesFlow,
        stationWeatherState,
        selectedDirectionFilter
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val stations = values[0] as List<StationConfig>
        val station = values[1] as StationConfig
        val now = values[2] as ZonedDateTime
        val query = values[3] as String
        val refreshing = values[4] as Boolean
        val mode = values[5] as DataSourceMode
        val lastGtfsUpdated = values[6] as ZonedDateTime?
        val lastLiveUpdated = values[7] as ZonedDateTime?
        val syncState = values[8] as GtfsSyncState
        val settings = values[9] as AppSettings
        val favoritesOnly = values[10] as Boolean
        val trekPrefs = values[11] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val weatherMap = values[12] as Map<String, StationWeatherInfo>
        val dirFilter = values[13] as String?

        val syncBusy = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing

        BoardChromeState(
            stations = stations,
            selectedStation = station,
            currentCanaryTime = now,
            currentCanaryTimeFormatted = now.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            currentCanaryDateFormatted = now.format(SystemCanaryClock.DATE_FORMATTER),
            dataSourceMode = mode,
            gtfsLastUpdatedFormatted = lastGtfsUpdated?.format(SystemCanaryClock.DATE_TIME_FORMATTER),
            lastLiveUpdatedFormatted = lastLiveUpdated?.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            gtfsSyncState = syncState,
            searchQuery = query,
            isRefreshing = refreshing || syncBusy,
            favoriteLines = settings.favoriteLines,
            favoriteStationIds = settings.favoriteStationIds,
            stationWeatherMap = weatherMap,
            onlyFavoritesFilter = favoritesOnly,
            selectedDirectionFilter = dirFilter,
            liveRefreshInterval = settings.liveRefreshInterval,
            highContrastEnabled = trekPrefs.highContrastEnabled
        )
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = createInitialChromeState()
    )

    val uiState: StateFlow<DepartureBoardUiState> = combine(
        selectedStationFlow,
        refreshTrigger
    ) { station, _ ->
        station
    }.flatMapLatest { station ->
        combine(
            departureRepository.observeDepartures(station.id),
            departureRepository.observeDataSourceMode(),
            departureRepository.observeLastUpdated(),
            searchQuery,
            settingsFlow,
            onlyFavoritesFilter,
            selectedDirectionFilter,
            contextualLineDepartures
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val rawDepartures = values[0] as List<Departure>
            val mode = values[1] as DataSourceMode
            val lastUpdated = values[2] as ZonedDateTime?
            val query = values[3] as String
            val settings = values[4] as AppSettings
            val favoritesOnly = values[5] as Boolean
            val directionFilter = values[6] as String?
            @Suppress("UNCHECKED_CAST")
            val contextualPair = values[7] as Pair<String, List<Departure>>?

            val departures = if (rawDepartures.isEmpty() && contextualPair != null && contextualPair.first == station.id) {
                contextualPair.second
            } else {
                rawDepartures
            }

            mapToUiState(
                station = station,
                departures = departures,
                mode = mode,
                lastUpdated = lastUpdated,
                query = query,
                settings = settings,
                favoritesOnly = favoritesOnly,
                directionFilter = directionFilter
            )
        }.catch { throwable ->
            emit(
                DepartureBoardUiState.Error(
                    message = throwable.message ?: "Neočekávaná chyba při načítání odjezdů."
                )
            )
        }
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DepartureBoardUiState.Loading
    )

    init {
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                val savedSettings = prefsRepo.settingsFlow.first()
                if (!initialStationRestored) {
                    initialStationRestored = true
                    val savedId = savedSettings.selectedStationId
                    if (savedId != null && stationRegistry.getStationById(savedId) != null) {
                        selectedStationId.value = savedId
                    }
                }
            }
        }

        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    delay(1_000L)
                    currentCanaryTime.value = canaryClock.now()
                }
            }
        }

        weatherProvider?.let { provider ->
            activeScope.launch {
                val targetKeys = stationRegistry.getStations()
                    .filter { !it.isCustom }
                    .map { it.id }
                stationWeatherState.value = provider.refreshLivePlainText(targetKeys)
            }
        }
    }

    fun onSelectStation(stationId: String) {
        val nextStation = findAnyStationById(stationId) ?: return
        if (nextStation.id != selectedStationId.value) {
            selectedStationId.value = nextStation.id
            searchQuery.value = ""
            selectedDirectionFilter.value = null
            contextualLineDepartures.value = null
            globalSearchJob?.cancel()
            _globalSearchState.value = GlobalBoardSearchState()
            activeScope.launch {
                userPreferencesRepository?.setSelectedStationId(nextStation.id)
            }
            onRefreshLive()
        }
    }

    private fun findAnyStationById(stationId: String): StationConfig? {
        return stationRegistry.getStationById(stationId)
            ?: transientCustomStations.value.firstOrNull { it.id == stationId }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        selectedDirectionFilter.value = null
        contextualLineDepartures.value = null
        scheduleGlobalSearch(query)
    }

    fun onInsertIntoSearch(text: String) {
        val cleaned = text.trim()
        searchQuery.value = cleaned
        selectedDirectionFilter.value = null
        contextualLineDepartures.value = null
        scheduleGlobalSearch(cleaned)
    }

    fun onApplyExternalLineFilter(lineNumber: String) {
        onOpenGlobalLineDepartures(lineNumber)
        scheduleGlobalSearch(lineNumber)
    }

    fun onClearSearch() {
        searchQuery.value = ""
        selectedDirectionFilter.value = null
        contextualLineDepartures.value = null
        globalSearchJob?.cancel()
        _globalSearchState.value = GlobalBoardSearchState()
    }

    fun onSelectDirectionFilter(direction: String?) {
        selectedDirectionFilter.value = direction
    }

    fun onOpenLineDeparturesWithContext(request: BoardLineLaunchRequest) {
        val cleanLine = request.lineNumber.trim()
        if (cleanLine.isEmpty()) return

        val explicitBoardStop = request.boardStopName?.trim()?.takeIf { it.isNotEmpty() }
        if (explicitBoardStop == null && request.boardStopIds.isEmpty()) {
            selectedDirectionFilter.value = request.targetDestinationName?.trim()?.takeIf { it.isNotEmpty() }
            onOpenGlobalLineDepartures(cleanLine)
            scheduleGlobalSearch(cleanLine)
            return
        }

        globalSearchJob?.cancel()
        _globalSearchState.value = GlobalBoardSearchState()
        onlyFavoritesFilter.value = false
        contextualLineDepartures.value = null
        searchQuery.value = cleanLine
        selectedDirectionFilter.value = request.targetDestinationName?.trim()?.takeIf { it.isNotEmpty() }

        activeScope.launch {
            val resolvedStation = try {
                withContext(ioDispatcher) {
                    resolveOrCreateBoardStation(
                        boardStopName = explicitBoardStop ?: cleanLine,
                        boardStopIds = request.boardStopIds
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                null
            }

            if (resolvedStation != null) {
                if (resolvedStation.id != selectedStationId.value) {
                    selectedStationId.value = resolvedStation.id
                    if (!resolvedStation.id.startsWith("transient_")) {
                        userPreferencesRepository?.setSelectedStationId(resolvedStation.id)
                    }
                }

                val gtfsHasMatch = hasGtfsDeparturesForStationAndLine(resolvedStation, cleanLine)
                if (!gtfsHasMatch) {
                    val syntheticDeps = OfflineTimetableLookup.buildContextualFallbackDepartures(
                        station = resolvedStation,
                        lineNumber = cleanLine,
                        targetDestinationName = request.targetDestinationName.orEmpty(),
                        routeStops = emptyList(),
                        directionId = request.directionId,
                        canaryClock = canaryClock
                    )
                    contextualLineDepartures.value = resolvedStation.id to syntheticDeps
                    navigationBridge?.cacheContextualDepartures(syntheticDeps)
                }
                onRefreshLive()
            }
            scheduleGlobalSearch(cleanLine)
        }
    }

    fun onReverseActiveDirection() {
        val currentUi = uiState.value
        val currentChrome = chromeState.value
        val currentDir = currentChrome.selectedDirectionFilter

        if (currentUi is DepartureBoardUiState.Success && currentUi.availableDirections.size >= 2) {
            val dirs = currentUi.availableDirections
            val currentIdx = dirs.indexOfFirst { dir ->
                currentDir != null && TitsaTextMatcher.matches(dir, currentDir)
            }
            val nextDir = if (currentIdx >= 0) {
                dirs[(currentIdx + 1) % dirs.size]
            } else {
                dirs[1]
            }
            selectedDirectionFilter.value = nextDir
            return
        }

        val activeDep = (currentUi as? DepartureBoardUiState.Success)?.filteredDepartures?.firstOrNull()
        val activeLine = activeDep?.lineNumber
            ?: currentChrome.searchQuery.trim().takeIf { it.isNotEmpty() }
            ?: return
        val nextOrigin = activeDep?.destination?.trim()?.takeIf { it.isNotEmpty() }
            ?: return
        val nextDest = currentChrome.selectedStation.stationName

        onOpenLineDeparturesWithContext(
            BoardLineLaunchRequest(
                lineNumber = activeLine,
                boardStopName = nextOrigin,
                boardStopIds = emptyList(),
                targetDestinationName = nextDest
            )
        )
    }

    private suspend fun resolveOrCreateBoardStation(
        boardStopName: String,
        boardStopIds: List<String>
    ): StationConfig {
        val allKnown = stationRegistry.getStations() + transientCustomStations.value
        val cleanIds = boardStopIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val targetNormKey = StopGroupingHelper.normalizeForSiblingMatch(boardStopName)

        allKnown.firstOrNull { st ->
            cleanIds.isNotEmpty() && st.titsaStopIds.any { it in cleanIds }
        }?.let { return it }

        allKnown.firstOrNull { st ->
            StopGroupingHelper.normalizeForSiblingMatch(st.stationName) == targetNormKey ||
                TitsaTextMatcher.matches(st.stationName, boardStopName) ||
                st.gtfsNameKeywords.any { kw -> TitsaTextMatcher.matches(boardStopName, kw) }
        }?.let { return it }

        val dao = gtfsDao
        val hasMetadata = dao?.getMetadata() != null
        if (dao != null && hasMetadata) {
            val gtfsStops = loadCachedGtfsStops(dao)
            val grouped = StopGroupingHelper.searchAndGroupStops(
                allStops = gtfsStops,
                query = boardStopName,
                limit = 10
            ).firstOrNull()
            if (grouped != null) {
                val prefsRepo = userPreferencesRepository
                if (prefsRepo != null) {
                    return prefsRepo.addCustomStation(
                        stopId = grouped.primaryStop.stopId,
                        stopCode = grouped.primaryStop.stopCode,
                        stopName = grouped.displayName,
                        extraStopIds = (grouped.allStopIds + grouped.allStopCodes + cleanIds).distinct()
                    )
                }
            }
        }

        val fallbackStopId = cleanIds.firstOrNull()
            ?: "ctx_${targetNormKey.replace(Regex("[^A-Z0-9]+"), "_").lowercase()}"
        val prefsRepo = userPreferencesRepository
        if (prefsRepo != null) {
            return prefsRepo.addCustomStation(
                stopId = fallbackStopId,
                stopCode = cleanIds.firstOrNull(),
                stopName = boardStopName,
                extraStopIds = cleanIds.toList()
            )
        }

        val transient = StationConfig(
            id = "transient_$fallbackStopId",
            city = boardStopName,
            stationName = boardStopName,
            titsaStopIds = (listOf(fallbackStopId) + cleanIds).distinct(),
            subtitle = "TITSA · $boardStopName",
            isCustom = true
        )
        transientCustomStations.update { existing ->
            (existing.filterNot { it.id == transient.id } + transient).takeLast(12)
        }
        return transient
    }

    private suspend fun hasGtfsDeparturesForStationAndLine(
        station: StationConfig,
        lineNumber: String
    ): Boolean {
        val dao = gtfsDao ?: return false
        if (dao.getMetadata() == null) return false
        val lineKey = TitsaBusLineFilter.normalizeLineKey(lineNumber)
        val routes = loadCachedBusRoutes().filter {
            TitsaBusLineFilter.normalizeLineKey(it.lineNumber) == lineKey
        }
        if (routes.isEmpty()) return false
        val stopKeys = (station.titsaStopIds + station.gtfsNameKeywords).filter { it.isNotBlank() }
        return stopKeys.isNotEmpty() && dao.findStopsByIdsOrCodesOrParent(station.titsaStopIds).isNotEmpty()
    }

    fun onSelectGlobalStationMatch(match: GlobalStationMatch) {
        if (match.existingStationId != null) {
            onSelectStation(match.existingStationId)
        } else if (match.gtfsStopGroup != null) {
            onAddCustomStation(match.gtfsStopGroup)
        }
    }

    fun onOpenGlobalLineDepartures(lineNumber: String) {
        val cleanLine = lineNumber.trim()
        if (cleanLine.isEmpty()) return

        globalSearchJob?.cancel()
        _globalSearchState.value = GlobalBoardSearchState()
        onlyFavoritesFilter.value = false
        searchQuery.value = cleanLine

        val targetKey = TitsaBusLineFilter.normalizeLineKey(cleanLine)
        val currentState = uiState.value
        val activeServesLine = currentState is DepartureBoardUiState.Success &&
            currentState.allDepartures.any {
                TitsaBusLineFilter.normalizeLineKey(it.lineNumber) == targetKey
            }
        if (activeServesLine) return

        activeScope.launch {
            val resolvedStationId = try {
                withContext(ioDispatcher) {
                    resolveServingStationForLine(targetKey)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                null
            }

            if (resolvedStationId != null && resolvedStationId != selectedStationId.value) {
                selectedStationId.value = resolvedStationId
                userPreferencesRepository?.setSelectedStationId(resolvedStationId)
                onRefreshLive()
            }
        }
    }

    private suspend fun resolveServingStationForLine(targetLineKey: String): String? {
        val stations = stationRegistry.getStations()
        val dao = gtfsDao
        val hasMetadata = dao?.getMetadata() != null

        if (dao != null && hasMetadata) {
            val matchingRoutes = loadCachedBusRoutes().filter {
                TitsaBusLineFilter.normalizeLineKey(it.lineNumber) == targetLineKey
            }
            for (route in matchingRoutes) {
                val tripCounts = dao.getTripStopCountsForRoute(route.routeId)
                val longestTripId = tripCounts.maxByOrNull { it.stopCount }?.tripId
                    ?: dao.getLongestTripIdForRoute(route.routeId)
                    ?: continue
                val tripStops = dao.getFullTripStops(longestTripId)
                if (tripStops.isEmpty()) continue

                val matchingStation = stations.firstOrNull { station ->
                    stationMatchesTripStops(station, tripStops.map { it.stopId to it.stopName }, tripStops.mapNotNull { it.stopCode })
                }
                if (matchingStation != null) {
                    return matchingStation.id
                }

                // If no built-in hub is on this local route, automatically open its starting terminal/stop
                val originStop = tripStops.firstOrNull { !it.stopName.isNullOrBlank() } ?: tripStops.first()
                val prefsRepo = userPreferencesRepository
                if (prefsRepo != null) {
                    val stopName = originStop.stopName.ifBlank { originStop.stopCode ?: originStop.stopId }
                    val added = prefsRepo.addCustomStation(
                        stopId = originStop.stopId,
                        stopCode = originStop.stopCode,
                        stopName = stopName,
                        extraStopIds = listOfNotNull(originStop.stopId, originStop.stopCode)
                    )
                    return added.id
                }
            }
        }

        // Simulation / pre-GTFS fallback: check Mock-served hubs first, then fallbackRouteNodeIds
        val nodeIds = TitsaIslandNetworkData.fallbackRouteNodeIds[targetLineKey].orEmpty()
        for (nodeId in nodeIds) {
            val mappedStationId = FALLBACK_NODE_TO_STATION_ID[nodeId] ?: continue
            if (stations.any { it.id == mappedStationId }) {
                return mappedStationId
            }
        }
        return null
    }

    private fun stationMatchesTripStops(
        station: StationConfig,
        stopIdNamePairs: List<Pair<String, String>>,
        stopCodes: List<String>
    ): Boolean {
        val stationCodes = station.titsaStopIds.toSet()
        if (stopIdNamePairs.any { it.first in stationCodes } || stopCodes.any { it in stationCodes }) {
            return true
        }
        val keywords = station.gtfsNameKeywords.ifEmpty { listOf(station.stationName) }
        return stopIdNamePairs.any { (_, stopName) ->
            keywords.any { kw -> TitsaTextMatcher.matches(stopName, kw) }
        }
    }

    fun onToggleFavoritesOnlyFilter() {
        onlyFavoritesFilter.value = !onlyFavoritesFilter.value
    }

    fun onDisableFavoritesFilter() {
        onlyFavoritesFilter.value = false
    }

    fun onToggleFavoriteLine(lineNumber: String) {
        val prefsRepo = userPreferencesRepository ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteLine(lineNumber)
        }
    }

    fun onToggleFavoriteStation(stationId: String) {
        val prefsRepo = userPreferencesRepository ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteStation(stationId)
        }
    }

    fun onToggleHighContrast() {
        val prefsRepo = trekPreferencesRepository ?: return
        val current = chromeState.value.highContrastEnabled
        activeScope.launch {
            prefsRepo.setHighContrast(!current)
        }
    }

    fun onSearchStopsForAdd(query: String) {
        val dao = gtfsDao ?: return
        stopSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _stopSearchResults.value = emptyList()
            return
        }
        stopSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val matches = try {
                withContext(ioDispatcher) {
                    val allStops = loadCachedGtfsStops(dao)
                    StopGroupingHelper.searchAndGroupStops(
                        allStops = allStops,
                        query = trimmed,
                        limit = 30
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptyList()
            }
            _stopSearchResults.value = matches
        }
    }

    fun onClearStopSearch() {
        stopSearchJob?.cancel()
        _stopSearchResults.value = emptyList()
    }

    fun onAddCustomStation(group: StopSearchGroup) {
        val prefsRepo = userPreferencesRepository ?: return
        activeScope.launch {
            val added = prefsRepo.addCustomStation(
                stopId = group.primaryStop.stopId,
                stopCode = group.primaryStop.stopCode,
                stopName = group.displayName,
                extraStopIds = group.allStopIds + group.allStopCodes
            )
            selectedStationId.value = added.id
            searchQuery.value = ""
            globalSearchJob?.cancel()
            _globalSearchState.value = GlobalBoardSearchState()
            _stopSearchResults.value = emptyList()
            onRefreshLive()
        }
    }

    fun onRefreshLive() {
        if (chromeState.value.isRefreshing) return
        activeScope.launch {
            isRefreshing.value = true
            try {
                val activeStationId = selectedStationId.value
                departureRepository.refreshDepartures(activeStationId)
                currentCanaryTime.value = canaryClock.now()
                refreshTrigger.value += 1
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun onRefresh() {
        onRefreshLive()
    }

    fun onSyncGtfs() {
        val controller = gtfsSyncController ?: return
        if (chromeState.value.isRefreshing) return

        activeScope.launch {
            isRefreshing.value = true
            try {
                val result = controller.syncGtfs()
                if (result.isSuccess) {
                    cachedGtfsStops = null
                    cachedBusRoutes = null
                    if (departureRepository is AdaptiveDepartureRepository) {
                        departureRepository.enableSimulationPreview(false)
                    }
                    departureRepository.refreshDepartures(selectedStationId.value)
                    currentCanaryTime.value = canaryClock.now()
                    refreshTrigger.value += 1
                } else {
                    val syncState = controller.syncState.value
                    val errorMessage = if (syncState is GtfsSyncState.Error) {
                        syncState.message
                    } else {
                        "Nepodařilo se stáhnout jízdní řády TITSA."
                    }
                    _syncErrorEvents.emit(errorMessage)
                }
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun onEnableSimulationPreview() {
        if (departureRepository is AdaptiveDepartureRepository) {
            departureRepository.enableSimulationPreview(true)
            refreshTrigger.value += 1
        }
    }

    fun onDismissSyncError() {
        gtfsSyncController?.clearError()
    }

    private fun scheduleGlobalSearch(query: String) {
        globalSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _globalSearchState.value = GlobalBoardSearchState()
            return
        }

        _globalSearchState.update { it.copy(query = trimmed, isSearching = true) }
        globalSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val resultState = try {
                withContext(ioDispatcher) {
                    performIndependentGlobalSearch(trimmed)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                GlobalBoardSearchState(query = trimmed, isSearching = false)
            }
            _globalSearchState.value = resultState
        }
    }

    private suspend fun performIndependentGlobalSearch(query: String): GlobalBoardSearchState {
        val expandedQuery = TitsaTextMatcher.expandedString(query)
        val queryTokens = TitsaTextMatcher.significantTokens(query)
        val normalizedLineQuery = TitsaBusLineFilter.normalizeLineKey(query)

        val allRoutes = loadCachedBusRoutes()
        val matchingRoutes = allRoutes
            .mapNotNull { route ->
                val routeKey = TitsaBusLineFilter.normalizeLineKey(route.lineNumber)
                val shortMatches = routeKey == normalizedLineQuery ||
                    route.lineNumber.equals(query, ignoreCase = true) ||
                    route.lineNumber.startsWith(query, ignoreCase = true) ||
                    routeKey.startsWith(normalizedLineQuery)
                val longMatches = TitsaBusLineFilter.matchesRouteQuery(
                    shortName = route.lineNumber,
                    longName = route.routeLongName,
                    query = query
                )
                if (!shortMatches && !longMatches) return@mapNotNull null

                val rank = when {
                    routeKey == normalizedLineQuery || route.lineNumber.equals(query, ignoreCase = true) -> 0
                    route.lineNumber.startsWith(query, ignoreCase = true) -> 1
                    else -> 2
                }
                rank to route
            }
            .sortedWith(
                compareBy<Pair<Int, GlobalLineMatch>>(
                    { it.first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.second.lineNumber).first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.second.lineNumber).second }
                )
            )
            .take(12)
            .map { it.second }

        val registeredStations = stationRegistry.getStations()
        val matchingExistingStations = registeredStations.filter { station ->
            station.titsaStopIds.any { it.equals(query, ignoreCase = true) } ||
                TitsaTextMatcher.matchesPrecomputed(
                    expandedCandidate = TitsaTextMatcher.expandedString("${station.stationName} ${station.city}"),
                    candidateSignificantTokens = TitsaTextMatcher.significantTokens("${station.stationName} ${station.city}"),
                    expandedQuery = expandedQuery,
                    querySignificantTokens = queryTokens
                )
        }.map { station ->
            val subtitle = if (station.titsaStopIds.isNotEmpty()) {
                "${station.city} · TITSA ${station.titsaStopIds.joinToString()}"
            } else {
                station.city
            }
            GlobalStationMatch(
                id = "station_${station.id}",
                name = station.stationName,
                subtitle = subtitle,
                existingStationId = station.id,
                gtfsStopGroup = null
            )
        }

        val registeredStopIds = registeredStations.flatMap { it.titsaStopIds }.toSet()
        val registeredNameKeys = registeredStations.map {
            StopGroupingHelper.normalizeForSiblingMatch(it.stationName)
        }.toSet()

        val dao = gtfsDao
        val gtfsMatches = if (dao != null) {
            val allStops = loadCachedGtfsStops(dao)
            if (allStops.isNotEmpty()) {
                StopGroupingHelper.searchAndGroupStops(
                    allStops = allStops,
                    query = query,
                    limit = 15
                ).filterNot { group ->
                    val sibKey = StopGroupingHelper.normalizeForSiblingMatch(group.displayName)
                    sibKey in registeredNameKeys || group.allStopIds.any { it in registeredStopIds }
                }.map { group ->
                    val subtitle = if (group.isBidirectional) {
                        "Oba směry (${group.stops.size} zastávky) · TITSA ${group.allStopCodes.take(3).joinToString()}"
                    } else {
                        "Zastávka GTFS · TITSA ${group.allStopCodes.firstOrNull() ?: group.primaryStop.stopId}"
                    }
                    GlobalStationMatch(
                        id = "gtfs_group_${group.primaryStop.stopId}",
                        name = group.displayName,
                        subtitle = subtitle,
                        existingStationId = null,
                        gtfsStopGroup = group
                    )
                }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }

        return GlobalBoardSearchState(
            query = query,
            isSearching = false,
            matchingRoutes = matchingRoutes,
            matchingStations = (matchingExistingStations + gtfsMatches).take(15)
        )
    }

    private suspend fun loadCachedGtfsStops(dao: GtfsDao): List<GtfsStopEntity> {
        val metaMillis = dao.getMetadata()?.lastUpdatedEpochMillis
        val existing = cachedGtfsStops
        if (existing != null && cachedStopsMetadataMillis == metaMillis) {
            return existing
        }
        return dao.getAllStops().also { loaded ->
            cachedGtfsStops = loaded
            cachedStopsMetadataMillis = metaMillis
        }
    }

    private suspend fun loadCachedBusRoutes(): List<GlobalLineMatch> {
        val dao = gtfsDao
        if (dao != null) {
            val metaMillis = dao.getMetadata()?.lastUpdatedEpochMillis
            val existing = cachedBusRoutes
            if (existing != null && cachedRoutesMetadataMillis == metaMillis) {
                return existing
            }
            val dbRoutes = dao.getBusRoutes()
                .filter { route ->
                    TitsaBusLineFilter.isBusRoute(
                        routeType = route.routeType,
                        shortName = route.routeShortName,
                        longName = route.routeLongName
                    )
                }
                .map { route ->
                    val short = route.routeShortName.ifBlank { route.routeId }.trim()
                    GlobalLineMatch(
                        routeId = route.routeId,
                        lineNumber = short,
                        routeLongName = route.routeLongName.trim().ifEmpty { "Linka $short" },
                        colorHex = GtfsTimeParser.parseRouteColor(route.routeColor, short),
                        fromGtfs = true
                    )
                }
                .sortedWith(
                    compareBy<GlobalLineMatch>(
                        { TitsaBusLineFilter.naturalRouteSortKey(it.lineNumber).first },
                        { TitsaBusLineFilter.naturalRouteSortKey(it.lineNumber).second }
                    )
                )
            if (dbRoutes.isNotEmpty()) {
                cachedBusRoutes = dbRoutes
                cachedRoutesMetadataMillis = metaMillis
                return dbRoutes
            }
        }

        return TitsaIslandNetworkData.fallbackBusRoutes.map { route ->
            GlobalLineMatch(
                routeId = route.routeId,
                lineNumber = route.shortName,
                routeLongName = route.longName,
                colorHex = route.colorHex,
                fromGtfs = false
            )
        }
    }

    private fun mapToUiState(
        station: StationConfig,
        departures: List<Departure>,
        mode: DataSourceMode,
        lastUpdated: ZonedDateTime?,
        query: String,
        settings: AppSettings,
        favoritesOnly: Boolean,
        directionFilter: String?
    ): DepartureBoardUiState {
        if (departures.isEmpty()) {
            val isMissingGtfs = mode != DataSourceMode.SIMULATION && lastUpdated == null
            val reason = if (isMissingGtfs) {
                "V lokální databázi zatím nejsou staženy oficiální jízdní řády TITSA (GTFS). Stáhněte je jedním kliknutím pro plně offline odjezdy."
            } else {
                "Pro stanici ${station.stationName} (${station.city}) nyní nejsou k dispozici žádné další odjezdy."
            }
            return DepartureBoardUiState.Empty(
                stationName = station.stationName,
                reason = reason,
                isMissingGtfsData = isMissingGtfs
            )
        }

        val decorated = departures.map { dep ->
            dep.copy(isFavorite = settings.isLineFavorite(dep.lineNumber))
        }

        val afterFavorites = if (favoritesOnly) {
            decorated.filter { it.isFavorite }
        } else {
            decorated
        }

        val filteredByQuery = if (query.trim().isEmpty()) {
            afterFavorites
        } else {
            afterFavorites.filter { departure ->
                TitsaTextMatcher.matches(departure.lineNumber, query) ||
                    TitsaTextMatcher.matches(departure.destination, query) ||
                    departure.tags.any { TitsaTextMatcher.matches(it.label, query) }
            }
        }

        val availableDirections = filteredByQuery
            .map { it.destination.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val filtered = if (!directionFilter.isNullOrBlank()) {
            val matchedDir = filteredByQuery.filter { dep ->
                TitsaTextMatcher.matches(dep.destination, directionFilter)
            }
            matchedDir.ifEmpty { filteredByQuery }
        } else {
            filteredByQuery
        }

        val favoritesEmpty = favoritesOnly && afterFavorites.isEmpty()

        return DepartureBoardUiState.Success(
            allDepartures = decorated,
            filteredDepartures = filtered,
            isFilteredEmpty = filtered.isEmpty(),
            isFavoritesFilterEmpty = favoritesEmpty,
            availableDirections = availableDirections
        )
    }

    private fun createInitialChromeState(): BoardChromeState {
        val initialNow: ZonedDateTime = canaryClock.now()
        val defaultStation = stationRegistry.getDefaultStation()
        return BoardChromeState(
            stations = stationRegistry.getStations(),
            selectedStation = defaultStation,
            currentCanaryTime = initialNow,
            currentCanaryTimeFormatted = initialNow.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            currentCanaryDateFormatted = initialNow.format(SystemCanaryClock.DATE_FORMATTER),
            dataSourceMode = departureRepository.dataSourceMode,
            gtfsLastUpdatedFormatted = null,
            lastLiveUpdatedFormatted = null,
            gtfsSyncState = GtfsSyncState.Idle,
            searchQuery = "",
            isRefreshing = false,
            stationWeatherMap = weatherProvider?.getWeatherSnapshot() ?: emptyMap()
        )
    }

    private companion object {
        val FALLBACK_NODE_TO_STATION_ID = mapOf(
            "santa_cruz" to DefaultStationRegistry.SANTA_CRUZ_ID,
            "puerto_cruz" to DefaultStationRegistry.PUERTO_DE_LA_CRUZ_ID,
            "la_laguna" to DefaultStationRegistry.LA_LAGUNA_ID,
            "costa_adeje" to DefaultStationRegistry.COSTA_ADEJE_ID,
            "los_cristianos" to DefaultStationRegistry.LOS_CRISTIANOS_ID,
            "tfs" to DefaultStationRegistry.AEROPUERTO_SUR_ID,
            "tfn" to DefaultStationRegistry.AEROPUERTO_NORTE_ID
        )
    }
}
