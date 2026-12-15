package cz.tenerife.guide.feature.lines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.data.transport.gtfs.GtfsTimeParser
import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsRouteEntity
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.data.transport.local.RawTripStopRow
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class TitsaLinesViewModel(
    private val gtfsDao: GtfsDao,
    private val preferencesRepository: TransportPreferencesRepository? = null,
    private val weatherProvider: TenerifeStationWeatherProvider? = null,
    private val canaryClock: CanaryClock = SystemCanaryClock(),
    coroutineScopeOverride: CoroutineScope? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val searchDebounceMs: Long = 120L
) : ViewModel() {

    @Inject
    constructor(
        gtfsDao: GtfsDao,
        preferencesRepository: TransportPreferencesRepository,
        weatherProvider: TenerifeStationWeatherProvider,
        canaryClock: CanaryClock
    ) : this(
        gtfsDao = gtfsDao,
        preferencesRepository = preferencesRepository,
        weatherProvider = weatherProvider,
        canaryClock = canaryClock,
        coroutineScopeOverride = null,
        ioDispatcher = Dispatchers.IO,
        searchDebounceMs = 120L
    )

    private data class IndexedSearchPlace(
        val place: PlannerPlace,
        val isMajorNode: Boolean,
        val isTransferHub: Boolean,
        val expandedName: String,
        val significantTokens: List<String>,
        val rawCodesUpper: Set<String>,
        val minorMapStop: MinorMapStop?
    )

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow(
        TitsaLinesUiState(
            stationWeatherMap = weatherProvider?.getWeatherSnapshot() ?: emptyMap()
        )
    )
    val uiState: StateFlow<TitsaLinesUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedIndexedPlaces: List<IndexedSearchPlace> = buildFallbackIndexedPlaces()

    @Volatile
    private var cachedGtfsPatterns: List<GtfsRoutePattern>? = null

    private var routeStopSearchJob: Job? = null
    private var routeDeparturesJob: Job? = null
    private var plannerOriginSearchJob: Job? = null
    private var plannerDestSearchJob: Job? = null
    private var diagramSearchJob: Job? = null
    private var nearestStopsJob: Job? = null

    init {
        observeGtfsAndLoad()
        observePreferences()
        refreshTransferHubWeather()
    }

    private fun observePreferences() {
        val prefsRepo = preferencesRepository ?: return
        activeScope.launch {
            prefsRepo.settingsFlow.collectLatest { settings ->
                _uiState.update {
                    it.copy(
                        favoriteLines = settings.favoriteLines,
                        favoriteStationIds = settings.favoriteStationIds
                    )
                }
            }
        }
    }

    private fun refreshTransferHubWeather() {
        val provider = weatherProvider ?: return
        activeScope.launch {
            val hubKeys = TitsaIslandNetworkData.nodes
                .filter { it.isTransferHub }
                .map { it.id }
            val updated = provider.refreshLivePlainText(hubKeys)
            _uiState.update { it.copy(stationWeatherMap = updated) }
        }
    }

    fun onToggleFavoriteLine(lineNumber: String) {
        val prefsRepo = preferencesRepository ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteLine(lineNumber)
        }
    }

    fun onToggleFavoriteStation(stationId: String) {
        val prefsRepo = preferencesRepository ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteStation(stationId)
        }
    }

    fun resolveWeatherForTransferStop(
        stopName: String,
        lat: Double? = null,
        lon: Double? = null
    ): StationWeatherInfo? {
        return weatherProvider?.resolveForTransferStop(stopName, lat, lon)
    }

    private fun observeGtfsAndLoad() {
        activeScope.launch {
            gtfsDao.observeMetadata().collectLatest { metadata ->
                try {
                    reloadBusData(hasMetadata = metadata != null)
                } catch (c: CancellationException) {
                    throw c
                } catch (_: Exception) {
                    // Preserve safe fallback state if transient DB read fails
                }
            }
        }
    }

    private suspend fun reloadBusData(hasMetadata: Boolean) {
        cachedGtfsPatterns = null
        val (loadedRoutes, indexedPlaces) = withContext(ioDispatcher) {
            val routes = mapAndSortBusRoutes(gtfsDao.getBusRoutes(), fromGtfs = true)
            val stops = if (hasMetadata || routes.isNotEmpty()) {
                gtfsDao.getAllStops()
            } else {
                emptyList()
            }
            val places = if (stops.isNotEmpty()) {
                buildCombinedIndexedPlaces(stops)
            } else {
                buildFallbackIndexedPlaces()
            }
            routes to places
        }

        cachedIndexedPlaces = indexedPlaces

        if (loadedRoutes.isNotEmpty()) {
            val previousSelectedShort = _uiState.value.selectedRoute?.shortName
            _uiState.update {
                it.copy(
                    hasGtfsData = true,
                    busRoutes = loadedRoutes
                )
            }
            val currentSearch = _uiState.value.routeSearchQuery
            if (currentSearch.trim().length >= 2) {
                refreshStopMatchedRoutes(currentSearch)
            }
            if (previousSelectedShort != null) {
                val rematched = loadedRoutes.firstOrNull { route ->
                    TitsaBusLineFilter.normalizeLineKey(route.shortName) ==
                        TitsaBusLineFilter.normalizeLineKey(previousSelectedShort)
                }
                if (rematched != null) {
                    loadSelectedRouteDetails(rematched)
                }
            }
        } else {
            val fallback = TitsaIslandNetworkData.fallbackBusRoutes
            val prevSelected = _uiState.value.selectedRoute
            _uiState.update {
                it.copy(
                    hasGtfsData = false,
                    busRoutes = fallback,
                    stopMatchedRouteIds = emptySet()
                )
            }
            if (prevSelected != null) {
                val fallbackMatch = fallback.firstOrNull { route ->
                    TitsaBusLineFilter.normalizeLineKey(route.shortName) ==
                        TitsaBusLineFilter.normalizeLineKey(prevSelected.shortName)
                }
                if (fallbackMatch != null) {
                    loadFallbackRouteDetails(fallbackMatch)
                }
            }
        }
    }

    fun onSelectTab(tab: TitsaLinesTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onSelectCorridor(corridorId: String?) {
        _uiState.update { current ->
            val next = if (current.selectedCorridorId == corridorId) null else corridorId
            current.copy(selectedCorridorId = next)
        }
    }

    fun onSelectNode(nodeId: String) {
        _uiState.update {
            it.copy(
                selectedNodeId = nodeId,
                selectedMinorStop = null,
                selectedMinorStopLines = emptyList(),
                isLoadingMinorStopLines = false
            )
        }
    }

    fun onSelectMinorStop(minorStop: MinorMapStop) {
        _uiState.update {
            it.copy(
                selectedMinorStop = minorStop,
                selectedMinorStopLines = emptyList(),
                isLoadingMinorStopLines = true
            )
        }

        activeScope.launch {
            val servingRoutes = try {
                withContext(ioDispatcher) {
                    val raw = minorStop.stopIds
                        .chunked(SQL_CHUNK_SIZE)
                        .flatMap { chunk -> gtfsDao.getRoutesServingStopIds(chunk) }
                        .distinctBy { it.routeId }
                    mapAndSortBusRoutes(raw, fromGtfs = true)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptyList()
            }
            if (_uiState.value.selectedMinorStop?.id == minorStop.id) {
                _uiState.update {
                    it.copy(
                        selectedMinorStopLines = servingRoutes,
                        isLoadingMinorStopLines = false
                    )
                }
            }
        }
    }

    fun onDiagramSearchQueryChange(query: String) {
        _uiState.update { it.copy(diagramSearchQuery = query) }
        diagramSearchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(diagramSearchMatches = emptyList()) }
            return
        }
        diagramSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val matches = findPlacesMatching(query, limit = 40)
            _uiState.update { it.copy(diagramSearchMatches = matches) }
        }
    }

    fun onDismissDiagramSearch(restoreQuery: String) {
        diagramSearchJob?.cancel()
        _uiState.update {
            it.copy(
                diagramSearchQuery = restoreQuery,
                diagramSearchMatches = emptyList()
            )
        }
    }

    fun onClearDiagramSearch() {
        diagramSearchJob?.cancel()
        _uiState.update {
            it.copy(
                diagramSearchQuery = "",
                diagramSearchMatches = emptyList(),
                selectedMinorStop = null,
                selectedMinorStopLines = emptyList(),
                isLoadingMinorStopLines = false
            )
        }
    }

    fun onPickDiagramSearchPlace(place: PlannerPlace) {
        val state = _uiState.value
        val nodeMatch = place.nodeId?.let { id -> state.nodes.firstOrNull { it.id == id } }
        val indexedMinor = cachedIndexedPlaces.firstOrNull { entry ->
            entry.place.id == place.id ||
                (entry.minorMapStop != null && entry.place.stopIds.any { it in place.stopIds })
        }?.minorMapStop

        if (nodeMatch != null) {
            _uiState.update {
                it.copy(
                    selectedNodeId = nodeMatch.id,
                    selectedMinorStop = null,
                    selectedMinorStopLines = emptyList(),
                    diagramSearchQuery = place.name,
                    diagramSearchMatches = emptyList(),
                    diagramFocusTarget = nodeMatch.x to nodeMatch.y
                )
            }
        } else if (indexedMinor != null) {
            _uiState.update {
                it.copy(
                    diagramSearchQuery = place.name,
                    diagramSearchMatches = emptyList(),
                    diagramFocusTarget = indexedMinor.x to indexedMinor.y
                )
            }
            onSelectMinorStop(indexedMinor)
        } else {
            val focus = if (place.x != null && place.y != null) place.x to place.y else null
            _uiState.update {
                it.copy(
                    diagramSearchQuery = place.name,
                    diagramSearchMatches = emptyList(),
                    diagramFocusTarget = focus
                )
            }
        }
    }

    fun onRouteSearchQueryChange(query: String) {
        _uiState.update { it.copy(routeSearchQuery = query) }
        refreshStopMatchedRoutes(query)
    }

    private fun refreshStopMatchedRoutes(query: String) {
        routeStopSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2 || !_uiState.value.hasGtfsData) {
            _uiState.update { it.copy(stopMatchedRouteIds = emptySet()) }
            return
        }
        routeStopSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val routeIds = try {
                withContext(ioDispatcher) {
                    val matchedPlaces = findPlacesMatching(trimmed, limit = 40)
                    val stopIds = matchedPlaces.flatMap { it.stopIds }.distinct().take(120)
                    if (stopIds.isEmpty()) {
                        emptySet()
                    } else {
                        stopIds.chunked(SQL_CHUNK_SIZE)
                            .flatMap { chunk -> gtfsDao.getRoutesServingStopIds(chunk) }
                            .map { it.routeId }
                            .toSet()
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptySet()
            }
            _uiState.update { it.copy(stopMatchedRouteIds = routeIds) }
        }
    }

    fun onClearRouteSearch() {
        routeStopSearchJob?.cancel()
        _uiState.update {
            it.copy(
                routeSearchQuery = "",
                stopMatchedRouteIds = emptySet()
            )
        }
    }

    fun onToggleOnlyTransferStopsOnRoute() {
        _uiState.update { it.copy(onlyTransferStopsOnRoute = !it.onlyTransferStopsOnRoute) }
    }

    fun onSelectRoute(routeId: String) {
        val current = _uiState.value
        if (current.selectedRouteId == routeId) {
            onClearSelectedRoute()
            return
        }
        val route = current.busRoutes.firstOrNull { it.routeId == routeId } ?: return
        if (!route.fromGtfs) {
            loadFallbackRouteDetails(route)
            return
        }
        loadSelectedRouteDetails(route)
    }

    private fun loadFallbackRouteDetails(route: BusRouteSummary) {
        val forward = TitsaIslandNetworkData.buildFallbackStopsForLine(route.shortName)
        val directions = if (forward.size >= 2) {
            val reverse = forward.reversed().mapIndexed { idx, s -> s.copy(sequence = idx + 1) }
            listOf(
                RouteDirectionOption(
                    tripId = "fallback_${route.routeId}_0",
                    directionId = 0,
                    label = "${forward.first().name} → ${forward.last().name}",
                    stops = forward
                ),
                RouteDirectionOption(
                    tripId = "fallback_${route.routeId}_1",
                    directionId = 1,
                    label = "${reverse.first().name} → ${reverse.last().name}",
                    stops = reverse
                )
            )
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                selectedRouteId = route.routeId,
                selectedRouteStops = forward,
                selectedRouteDirections = directions,
                selectedDirectionIndex = 0,
                isLoadingRouteStops = false,
                onlyTransferStopsOnRoute = false
            )
        }
        loadDeparturesForSelectedRoute(
            route = route,
            direction = directions.firstOrNull(),
            boardingStop = forward.firstOrNull()
        )
    }

    private fun loadSelectedRouteDetails(route: BusRouteSummary) {
        routeDeparturesJob?.cancel()
        _uiState.update {
            it.copy(
                selectedRouteId = route.routeId,
                selectedRouteStops = emptyList(),
                selectedRouteDirections = emptyList(),
                selectedDirectionIndex = 0,
                isLoadingRouteStops = true,
                onlyTransferStopsOnRoute = false,
                selectedRouteDepartureStopName = null,
                selectedRouteDepartures = emptyList(),
                isLoadingRouteDepartures = false
            )
        }

        activeScope.launch {
            val directions = try {
                withContext(ioDispatcher) {
                    val tripCounts = gtfsDao.getTripStopCountsForRoute(route.routeId)
                    val bestByDirection = tripCounts
                        .groupBy { it.directionId }
                        .values
                        .mapNotNull { list -> list.maxByOrNull { it.stopCount } }
                        .sortedBy { it.directionId ?: 0 }

                    val candidates = LinkedHashMap<String, Int?>()
                    bestByDirection.forEach { candidates[it.tripId] = it.directionId }
                    if (candidates.size < 2 && tripCounts.isNotEmpty()) {
                        tripCounts.sortedByDescending { it.stopCount }.take(5).forEach {
                            candidates.putIfAbsent(it.tripId, it.directionId)
                        }
                        tripCounts.takeLast(5).forEach {
                            candidates.putIfAbsent(it.tripId, it.directionId)
                        }
                    }
                    if (candidates.isEmpty()) {
                        gtfsDao.getLongestTripIdForRoute(route.routeId)?.let {
                            candidates[it] = null
                        }
                    }

                    val loaded = candidates.entries.mapNotNull { (tripId, dirId) ->
                        val rawStops = gtfsDao.getFullTripStops(tripId)
                        if (rawStops.isEmpty()) return@mapNotNull null
                        val mapped = mapRawTripStops(rawStops)
                        val first = mapped.first().name
                        val last = mapped.last().name
                        RouteDirectionOption(
                            tripId = tripId,
                            directionId = dirId,
                            label = if (first != last) "$first → $last" else last,
                            stops = mapped
                        )
                    }

                    val distinctByEndpoints = LinkedHashMap<Pair<String, String>, RouteDirectionOption>()
                    for (option in loaded) {
                        val firstKey = StopGroupingHelper.normalizeForSiblingMatch(option.stops.first().name)
                        val lastKey = StopGroupingHelper.normalizeForSiblingMatch(option.stops.last().name)
                        val pair = firstKey to lastKey
                        val existing = distinctByEndpoints[pair]
                        if (existing == null || option.stops.size > existing.stops.size) {
                            distinctByEndpoints[pair] = option
                        }
                    }

                    val finalDirs = distinctByEndpoints.values.take(2).toMutableList()
                    if (finalDirs.size == 1 && finalDirs.first().stops.size >= 2) {
                        val primary = finalDirs.first()
                        val fKey = StopGroupingHelper.normalizeForSiblingMatch(primary.stops.first().name)
                        val lKey = StopGroupingHelper.normalizeForSiblingMatch(primary.stops.last().name)
                        if (fKey != lKey) {
                            val reversed = primary.stops.reversed().mapIndexed { idx, s ->
                                s.copy(sequence = idx + 1)
                            }
                            finalDirs.add(
                                RouteDirectionOption(
                                    tripId = "reverse_${primary.tripId}",
                                    directionId = if (primary.directionId == 0) 1 else 0,
                                    label = "${reversed.first().name} → ${reversed.last().name}",
                                    stops = reversed,
                                    isSyntheticReverse = true
                                )
                            )
                        }
                    }
                    finalDirs
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptyList()
            }

            if (_uiState.value.selectedRouteId == route.routeId) {
                val activeDir = directions.firstOrNull()
                val activeStops = activeDir?.stops.orEmpty()
                _uiState.update {
                    it.copy(
                        selectedRouteDirections = directions,
                        selectedDirectionIndex = 0,
                        selectedRouteStops = activeStops,
                        isLoadingRouteStops = false
                    )
                }
                loadDeparturesForSelectedRoute(
                    route = route,
                    direction = activeDir,
                    boardingStop = activeStops.firstOrNull()
                )
            }
        }
    }

    fun onSelectRouteDirection(index: Int) {
        val current = _uiState.value
        val dir = current.selectedRouteDirections.getOrNull(index) ?: return
        val route = current.selectedRoute ?: return
        _uiState.update {
            it.copy(
                selectedDirectionIndex = index,
                selectedRouteStops = dir.stops
            )
        }
        loadDeparturesForSelectedRoute(
            route = route,
            direction = dir,
            boardingStop = dir.stops.firstOrNull()
        )
    }

    fun onReverseSelectedRouteDirection() {
        val current = _uiState.value
        if (current.selectedRouteDirections.size < 2) return
        val nextIndex = (current.selectedDirectionIndex + 1) % current.selectedRouteDirections.size
        onSelectRouteDirection(nextIndex)
    }

    fun onSelectRouteStopForDepartures(stop: RouteDiagramStop) {
        val current = _uiState.value
        val route = current.selectedRoute ?: return
        val activeDir = current.selectedRouteDirections.getOrNull(current.selectedDirectionIndex)
        loadDeparturesForSelectedRoute(
            route = route,
            direction = activeDir,
            boardingStop = stop
        )
    }

    private fun loadDeparturesForSelectedRoute(
        route: BusRouteSummary,
        direction: RouteDirectionOption?,
        boardingStop: RouteDiagramStop?
    ) {
        routeDeparturesJob?.cancel()
        val stops = direction?.stops ?: _uiState.value.selectedRouteStops
        val chosenStop = boardingStop ?: stops.firstOrNull() ?: return
        val chosenIdx = stops.indexOfFirst {
            it.stopId == chosenStop.stopId && it.sequence == chosenStop.sequence
        }.let { if (it >= 0) it else 0 }
        val alightStop = if (chosenIdx < stops.lastIndex) stops.last() else stops.lastOrNull()
        val effectiveDirId = if (direction?.isSyntheticReverse == true) null else direction?.directionId

        _uiState.update {
            it.copy(
                selectedRouteDepartureStopName = chosenStop.name,
                isLoadingRouteDepartures = true
            )
        }

        routeDeparturesJob = activeScope.launch {
            val times = try {
                withContext(ioDispatcher) {
                    OfflineTimetableLookup.findUpcomingDeparturesForLeg(
                        gtfsDao = gtfsDao,
                        canaryClock = canaryClock,
                        routeId = route.routeId,
                        lineNumber = route.shortName,
                        directionId = effectiveDirId,
                        boardStopIds = listOf(chosenStop.stopId, chosenStop.stopCode),
                        boardStopName = chosenStop.name,
                        alightStopIds = alightStop?.let { listOf(it.stopId, it.stopCode) }.orEmpty(),
                        alightStopName = alightStop?.name.orEmpty(),
                        stopsCount = (stops.size - chosenIdx).coerceAtLeast(2),
                        limit = 5
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptyList()
            }

            if (_uiState.value.selectedRouteId == route.routeId &&
                _uiState.value.selectedRouteDepartureStopName == chosenStop.name
            ) {
                _uiState.update {
                    it.copy(
                        selectedRouteDepartures = times,
                        isLoadingRouteDepartures = false
                    )
                }
            }
        }
    }

    fun onClearSelectedRoute() {
        routeDeparturesJob?.cancel()
        _uiState.update {
            it.copy(
                selectedRouteId = null,
                selectedRouteStops = emptyList(),
                selectedRouteDirections = emptyList(),
                selectedDirectionIndex = 0,
                isLoadingRouteStops = false,
                onlyTransferStopsOnRoute = false,
                selectedRouteDepartureStopName = null,
                selectedRouteDepartures = emptyList(),
                isLoadingRouteDepartures = false
            )
        }
    }

    fun onOpenLineFromDiagram(lineNumber: String) {
        val targetKey = TitsaBusLineFilter.normalizeLineKey(lineNumber)
        val matched = _uiState.value.busRoutes.firstOrNull { route ->
            TitsaBusLineFilter.normalizeLineKey(route.shortName) == targetKey
        }
        _uiState.update {
            it.copy(
                activeTab = TitsaLinesTab.ROUTE_LIST,
                routeSearchQuery = lineNumber
            )
        }
        if (matched != null && _uiState.value.selectedRouteId != matched.routeId) {
            onSelectRoute(matched.routeId)
        }
    }

    fun onPlannerOriginQueryChange(query: String) {
        _uiState.update {
            it.copy(
                plannerOriginQuery = query,
                plannerOrigin = if (it.plannerOrigin?.name.equals(query, ignoreCase = true)) it.plannerOrigin else null
            )
        }
        plannerOriginSearchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(plannerOriginSuggestions = emptyList()) }
            return
        }
        plannerOriginSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val suggestions = findPlacesMatching(query, limit = 40)
            _uiState.update { it.copy(plannerOriginSuggestions = suggestions) }
        }
    }

    fun onPlannerDestinationQueryChange(query: String) {
        _uiState.update {
            it.copy(
                plannerDestinationQuery = query,
                plannerDestination = if (it.plannerDestination?.name.equals(query, ignoreCase = true)) it.plannerDestination else null
            )
        }
        plannerDestSearchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(plannerDestinationSuggestions = emptyList()) }
            return
        }
        plannerDestSearchJob = activeScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            val suggestions = findPlacesMatching(query, limit = 40)
            _uiState.update { it.copy(plannerDestinationSuggestions = suggestions) }
        }
    }

    fun onRestorePlannerOrigin(place: PlannerPlace?, query: String) {
        plannerOriginSearchJob?.cancel()
        _uiState.update {
            it.copy(
                plannerOrigin = place,
                plannerOriginQuery = query,
                plannerOriginSuggestions = emptyList()
            )
        }
    }

    fun onRestorePlannerDestination(place: PlannerPlace?, query: String) {
        plannerDestSearchJob?.cancel()
        _uiState.update {
            it.copy(
                plannerDestination = place,
                plannerDestinationQuery = query,
                plannerDestinationSuggestions = emptyList()
            )
        }
    }

    fun onSelectPlannerOrigin(place: PlannerPlace) {
        plannerOriginSearchJob?.cancel()
        _uiState.update {
            it.copy(
                plannerOrigin = place,
                plannerOriginQuery = place.name,
                plannerOriginSuggestions = emptyList()
            )
        }
    }

    fun onSelectPlannerDestination(place: PlannerPlace) {
        plannerDestSearchJob?.cancel()
        _uiState.update {
            it.copy(
                plannerDestination = place,
                plannerDestinationQuery = place.name,
                plannerDestinationSuggestions = emptyList()
            )
        }
    }

    fun onSwapPlannerPlaces() {
        _uiState.update { current ->
            current.copy(
                plannerOrigin = current.plannerDestination,
                plannerDestination = current.plannerOrigin,
                plannerOriginQuery = current.plannerDestinationQuery,
                plannerDestinationQuery = current.plannerOriginQuery,
                plannerOriginSuggestions = emptyList(),
                plannerDestinationSuggestions = emptyList()
            )
        }
    }

    fun onQuickSetOriginFromPlace(place: PlannerPlace) {
        _uiState.update {
            it.copy(
                plannerOrigin = place,
                plannerOriginQuery = place.name,
                plannerOriginSuggestions = emptyList()
            )
        }
    }

    fun onQuickSetDestinationFromPlace(place: PlannerPlace) {
        _uiState.update {
            it.copy(
                plannerDestination = place,
                plannerDestinationQuery = place.name,
                plannerDestinationSuggestions = emptyList()
            )
        }
    }

    fun onApplyExternalPlannerPlaces(origin: PlannerPlace?, destination: PlannerPlace?) {
        if (origin == null && destination == null) return
        _uiState.update { current ->
            current.copy(
                plannerOrigin = origin ?: current.plannerOrigin,
                plannerOriginQuery = origin?.name ?: current.plannerOriginQuery,
                plannerOriginSuggestions = emptyList(),
                plannerDestination = destination ?: current.plannerDestination,
                plannerDestinationQuery = destination?.name ?: current.plannerDestinationQuery,
                plannerDestinationSuggestions = emptyList()
            )
        }
    }

    fun onSwapAndReplanJourney() {
        onSwapPlannerPlaces()
        onPlanJourney()
    }

    fun onPlanJourney() {
        val current = _uiState.value
        val origin = current.plannerOrigin
            ?: current.plannerOriginSuggestions.firstOrNull()
            ?: findPlacesMatching(current.plannerOriginQuery, limit = 1).firstOrNull()
        val destination = current.plannerDestination
            ?: current.plannerDestinationSuggestions.firstOrNull()
            ?: findPlacesMatching(current.plannerDestinationQuery, limit = 1).firstOrNull()

        if (origin == null || destination == null) {
            _uiState.update {
                it.copy(
                    plannerHasSearched = true,
                    plannerResults = emptyList(),
                    isPlanningJourney = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                plannerOrigin = origin,
                plannerDestination = destination,
                plannerOriginQuery = origin.name,
                plannerDestinationQuery = destination.name,
                plannerOriginSuggestions = emptyList(),
                plannerDestinationSuggestions = emptyList(),
                isPlanningJourney = true,
                plannerHasSearched = true
            )
        }

        activeScope.launch {
            val journeys = try {
                withContext(ioDispatcher) {
                    val baseJourneys = if (_uiState.value.hasGtfsData) {
                        val patterns = getOrBuildGtfsPatterns()
                        val fromGtfs = if (patterns.isNotEmpty()) {
                            TitsaTripPlanner.planFromGtfs(
                                origin = origin,
                                destination = destination,
                                patterns = patterns,
                                maxResults = 8,
                                fromGtfs = true
                            )
                        } else {
                            emptyList()
                        }
                        if (fromGtfs.isNotEmpty()) {
                            fromGtfs
                        } else {
                            val oNode = origin.nodeId ?: findBestNodeId(origin.name)
                            val dNode = destination.nodeId ?: findBestNodeId(destination.name)
                            if (oNode != null && dNode != null) {
                                TitsaTripPlanner.planFromFallback(oNode, dNode)
                            } else {
                                emptyList()
                            }
                        }
                    } else {
                        val oNode = origin.nodeId ?: findBestNodeId(origin.name)
                        val dNode = destination.nodeId ?: findBestNodeId(destination.name)
                        if (oNode != null && dNode != null) {
                            TitsaTripPlanner.planFromFallback(oNode, dNode)
                        } else {
                            emptyList()
                        }
                    }
                    enrichJourneysWithTimes(baseJourneys, origin, destination)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                emptyList()
            }

            _uiState.update {
                it.copy(
                    plannerResults = journeys,
                    isPlanningJourney = false,
                    plannerHasSearched = true
                )
            }
        }
    }

    fun onShowJourneyOnDiagram(journey: PlannedJourney) {
        _uiState.update { it.copy(activeJourneyForDiagram = journey) }
    }

    fun onDismissJourneyDiagram() {
        _uiState.update { it.copy(activeJourneyForDiagram = null) }
    }

    fun onFindNearestStops(origin: GeoPoint, isDemoLocation: Boolean = false) {
        nearestStopsJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingNearestStops = true,
                nearestStopsOrigin = origin,
                nearestStopsUsingDemoLocation = isDemoLocation
            )
        }
        nearestStopsJob = activeScope.launch {
            val resolved = try {
                withContext(ioDispatcher) {
                    val gtfsStops = gtfsDao.getAllStops()
                    val nearestGtfs = TitsaNearestStopFinder.findNearestFromGtfsStops(
                        origin = origin,
                        stops = gtfsStops,
                        limit = 3
                    )
                    if (nearestGtfs.isNotEmpty()) {
                        nearestGtfs.map { stop ->
                            val servingLines = stop.stopIds
                                .chunked(SQL_CHUNK_SIZE)
                                .flatMap { chunk -> gtfsDao.getRoutesServingStopIds(chunk) }
                                .filter { route ->
                                    TitsaBusLineFilter.isBusRoute(
                                        routeType = route.routeType,
                                        shortName = route.routeShortName,
                                        longName = route.routeLongName
                                    )
                                }
                                .map { it.routeShortName.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .sortedWith(compareBy { TitsaBusLineFilter.naturalRouteSortKey(it).first })
                                .take(6)
                            stop.copy(linesPreview = servingLines)
                        }
                    } else {
                        TitsaNearestStopFinder.findNearestFromOfflineFallback(
                            origin = origin,
                            limit = 3
                        )
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                TitsaNearestStopFinder.findNearestFromOfflineFallback(
                    origin = origin,
                    limit = 3
                )
            }

            _uiState.update {
                it.copy(
                    nearestStops = resolved,
                    isLoadingNearestStops = false
                )
            }
        }
    }

    private suspend fun enrichJourneysWithTimes(
        journeys: List<PlannedJourney>,
        origin: PlannerPlace,
        destination: PlannerPlace
    ): List<PlannedJourney> {
        if (journeys.isEmpty()) return emptyList()
        val now = canaryClock.now().withZoneSameInstant(canaryClock.zoneId)

        return journeys.map { journey ->
            var legAnchor = now
            val enrichedLegs = journey.legs.mapIndexed { idx, leg ->
                val boardIds = buildList {
                    if (idx == 0) addAll(origin.stopIds)
                    leg.stops.firstOrNull()?.let {
                        add(it.stopId)
                        add(it.stopCode)
                    }
                }.distinct()
                val alightIds = buildList {
                    if (idx == journey.legs.lastIndex) addAll(destination.stopIds)
                    leg.stops.lastOrNull()?.let {
                        add(it.stopId)
                        add(it.stopCode)
                    }
                }.distinct()

                val times = OfflineTimetableLookup.findUpcomingDeparturesForLeg(
                    gtfsDao = gtfsDao,
                    canaryClock = canaryClock,
                    routeId = leg.routeId,
                    lineNumber = leg.lineNumber,
                    directionId = leg.directionId,
                    boardStopIds = boardIds,
                    boardStopName = leg.boardStopName,
                    alightStopIds = alightIds,
                    alightStopName = leg.alightStopName,
                    stopsCount = leg.stops.size,
                    afterTime = legAnchor,
                    limit = 4
                )

                val firstLegTime = times.firstOrNull()
                if (firstLegTime != null) {
                    val waitMin = (firstLegTime.minutesUntil ?: 5L).coerceAtLeast(1L)
                    val durMin = (firstLegTime.durationMinutes ?: ((leg.stops.size - 1) * 3)).toLong().coerceAtLeast(2L)
                    legAnchor = now.plusMinutes(waitMin + durMin + 3L)
                }

                leg.copy(upcomingDepartures = times)
            }
            journey.copy(legs = enrichedLegs)
        }
    }

    private suspend fun getOrBuildGtfsPatterns(): List<GtfsRoutePattern> {
        cachedGtfsPatterns?.let { return it }
        val routeById = _uiState.value.busRoutes.associateBy { it.routeId }
        val tripCounts = gtfsDao.getBusTripStopCounts()
        if (tripCounts.isEmpty()) return emptyList()

        val selectedTrips = tripCounts
            .filter { it.routeId in routeById }
            .groupBy { it.routeId }
            .values
            .flatMap { routeTrips ->
                val byDir = routeTrips
                    .groupBy { it.directionId }
                    .values
                    .mapNotNull { grp -> grp.maxByOrNull { it.stopCount } }
                if (byDir.size >= 2) {
                    byDir.take(2)
                } else {
                    val extras = (byDir + routeTrips.sortedByDescending { it.stopCount }.take(3) + listOf(routeTrips.last()))
                        .distinctBy { it.tripId }
                    extras.take(4)
                }
            }

        val tripIds = selectedTrips.map { it.tripId }.distinct()
        if (tripIds.isEmpty()) return emptyList()

        val linksByTrip = tripIds
            .chunked(SQL_CHUNK_SIZE)
            .flatMap { chunk -> gtfsDao.getTripStopLinksForTrips(chunk) }
            .groupBy { it.tripId }

        val rawPatterns = selectedTrips.mapNotNull { tripMeta ->
            val route = routeById[tripMeta.routeId] ?: return@mapNotNull null
            val rawLinks = linksByTrip[tripMeta.tripId].orEmpty()
            if (rawLinks.size < 2) return@mapNotNull null
            val diagramStops = rawLinks.map { link ->
                val name = link.stopName.ifBlank { link.stopCode ?: link.stopId }
                val coords = if (link.stopLat != null && link.stopLon != null) {
                    TenerifeGeoProjection.project(link.stopLat, link.stopLon)
                } else {
                    null
                }
                RouteDiagramStop(
                    stopId = link.stopId,
                    stopCode = link.stopCode?.takeIf { it.isNotBlank() } ?: link.stopId,
                    name = name,
                    isTransferHub = TitsaBusLineFilter.isTransferStopName(name),
                    platformCode = link.platformCode?.takeIf { it.isNotBlank() },
                    sequence = link.stopSequence,
                    lat = link.stopLat,
                    lon = link.stopLon,
                    x = coords?.first,
                    y = coords?.second
                )
            }
            GtfsRoutePattern(
                routeId = route.routeId,
                shortName = route.shortName,
                longName = route.longName,
                colorHex = route.colorHex,
                directionId = tripMeta.directionId,
                stops = diagramStops
            )
        }

        val built = ArrayList<GtfsRoutePattern>(rawPatterns.size * 2)
        for ((_, groupPatterns) in rawPatterns.groupBy { it.routeId }) {
            val distinctByDir = LinkedHashMap<Pair<String, String>, GtfsRoutePattern>()
            for (p in groupPatterns) {
                val firstKey = StopGroupingHelper.normalizeForSiblingMatch(p.stops.first().name)
                val lastKey = StopGroupingHelper.normalizeForSiblingMatch(p.stops.last().name)
                val pair = firstKey to lastKey
                val prev = distinctByDir[pair]
                if (prev == null || p.stops.size > prev.stops.size) {
                    distinctByDir[pair] = p
                }
            }
            val selected = distinctByDir.values.take(2)
            built.addAll(selected)
            if (selected.size == 1) {
                val primary = selected.first()
                val firstKey = StopGroupingHelper.normalizeForSiblingMatch(primary.stops.first().name)
                val lastKey = StopGroupingHelper.normalizeForSiblingMatch(primary.stops.last().name)
                if (firstKey != lastKey) {
                    val reversed = primary.stops.reversed().mapIndexed { idx, s -> s.copy(sequence = idx + 1) }
                    built.add(
                        primary.copy(
                            directionId = if (primary.directionId == 0) 1 else 0,
                            stops = reversed
                        )
                    )
                }
            }
        }
        cachedGtfsPatterns = built
        return built
    }

    private fun findPlacesMatching(query: String, limit: Int): List<PlannerPlace> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val expandedQuery = TitsaTextMatcher.expandedString(trimmed)
        val queryTokens = TitsaTextMatcher.significantTokens(trimmed)
        val rawUpper = trimmed.uppercase()

        val ranked = ArrayList<Pair<Int, IndexedSearchPlace>>()
        for (entry in cachedIndexedPlaces) {
            val codeExact = rawUpper in entry.rawCodesUpper
            val textMatched = TitsaTextMatcher.matchesPrecomputed(
                expandedCandidate = entry.expandedName,
                candidateSignificantTokens = entry.significantTokens,
                expandedQuery = expandedQuery,
                querySignificantTokens = queryTokens
            )
            if (!codeExact && !textMatched) continue

            val priority = when {
                codeExact -> 0
                expandedQuery.isNotEmpty() && entry.expandedName == expandedQuery -> 1
                entry.isMajorNode && expandedQuery.isNotEmpty() && entry.expandedName.startsWith(expandedQuery) -> 2
                expandedQuery.isNotEmpty() && entry.expandedName.startsWith(expandedQuery) -> 3
                entry.isMajorNode -> 4
                else -> 5
            }
            ranked.add(priority to entry)
        }

        return ranked
            .sortedWith(
                compareBy<Pair<Int, IndexedSearchPlace>>(
                    { it.first },
                    { !it.second.isTransferHub },
                    { it.second.place.name.length },
                    { it.second.expandedName }
                )
            )
            .take(limit)
            .map { it.second.place }
    }

    private fun findBestNodeId(name: String): String? {
        val normalizedTarget = StopGroupingHelper.normalizeForSiblingMatch(name)
        return TitsaIslandNetworkData.nodes.firstOrNull { node ->
            StopGroupingHelper.normalizeForSiblingMatch(node.name) == normalizedTarget ||
                TitsaTextMatcher.matches(node.name, name)
        }?.id
    }

    private fun mapAndSortBusRoutes(
        routes: List<GtfsRouteEntity>,
        fromGtfs: Boolean
    ): List<BusRouteSummary> {
        return routes
            .filter { route ->
                TitsaBusLineFilter.isBusRoute(
                    routeType = route.routeType,
                    shortName = route.routeShortName,
                    longName = route.routeLongName
                )
            }
            .map { route ->
                val short = route.routeShortName.ifBlank { route.routeId }.trim()
                BusRouteSummary(
                    routeId = route.routeId,
                    shortName = short,
                    longName = route.routeLongName.trim().ifEmpty { "Linka $short" },
                    colorHex = GtfsTimeParser.parseRouteColor(route.routeColor, short),
                    fromGtfs = fromGtfs
                )
            }
            .sortedWith(
                compareBy<BusRouteSummary>(
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).second }
                )
            )
    }

    private fun mapRawTripStops(rawStops: List<RawTripStopRow>): List<RouteDiagramStop> {
        return rawStops.map { stop ->
            val name = stop.stopName.ifBlank { stop.stopCode ?: stop.stopId }
            val coords = if (stop.stopLat != null && stop.stopLon != null) {
                TenerifeGeoProjection.project(stop.stopLat, stop.stopLon)
            } else {
                null
            }
            RouteDiagramStop(
                stopId = stop.stopId,
                stopCode = stop.stopCode?.takeIf { it.isNotBlank() } ?: stop.stopId,
                name = name,
                isTransferHub = TitsaBusLineFilter.isTransferStopName(name),
                platformCode = stop.platformCode?.takeIf { it.isNotBlank() },
                sequence = stop.stopSequence,
                lat = stop.stopLat,
                lon = stop.stopLon,
                x = coords?.first,
                y = coords?.second
            )
        }
    }

    private fun buildFallbackIndexedPlaces(): List<IndexedSearchPlace> {
        return TitsaIslandNetworkData.nodes.map { node ->
            IndexedSearchPlace(
                place = PlannerPlace(
                    id = "node_${node.id}",
                    name = node.name,
                    subtitle = if (node.isTransferHub) "Přestupní uzel (T) · ${node.region}" else node.region,
                    nodeId = node.id,
                    x = node.x,
                    y = node.y
                ),
                isMajorNode = true,
                isTransferHub = node.isTransferHub,
                expandedName = TitsaTextMatcher.expandedString(node.name),
                significantTokens = TitsaTextMatcher.significantTokens(node.name),
                rawCodesUpper = setOf(node.id.uppercase()),
                minorMapStop = null
            )
        }
    }

    private fun buildCombinedIndexedPlaces(stops: List<GtfsStopEntity>): List<IndexedSearchPlace> {
        val nodeMetaById = TitsaIslandNetworkData.nodes.associate { node ->
            val sib = StopGroupingHelper.normalizeForSiblingMatch(node.name)
            val tokens = TitsaTextMatcher.significantTokens(sib)
            node.id to (node to tokens)
        }

        // Fast O(N) sibling stop clustering by normalized name + proximity <= 350m
        val buckets = stops.groupBy { StopGroupingHelper.normalizeForSiblingMatch(it.stopName) }
        val result = ArrayList<IndexedSearchPlace>(buckets.size + TitsaIslandNetworkData.nodes.size)
        val matchedNodeStopIds = HashMap<String, MutableSet<String>>()
        val matchedNodeCoords = HashMap<String, Pair<Double, Double>>()

        for ((sibNorm, bucket) in buckets) {
            val used = BooleanArray(bucket.size)
            for (i in bucket.indices) {
                if (used[i]) continue
                used[i] = true
                val anchor = bucket[i]
                val cluster = ArrayList<GtfsStopEntity>(2)
                cluster.add(anchor)

                for (j in (i + 1) until bucket.size) {
                    if (used[j]) continue
                    val cand = bucket[j]
                    val sameParent = !anchor.parentStation.isNullOrBlank() &&
                        anchor.parentStation == cand.parentStation
                    val aLat = anchor.stopLat
                    val aLon = anchor.stopLon
                    val cLat = cand.stopLat
                    val cLon = cand.stopLon
                    val closeEnough = aLat != null && aLon != null && cLat != null && cLon != null &&
                        StopGroupingHelper.distanceMeters(aLat, aLon, cLat, cLon) <= 350.0
                    if (sameParent || closeEnough) {
                        used[j] = true
                        cluster.add(cand)
                    }
                }

                val bestName = cluster
                    .map { it.stopName.trim() }
                    .filter { it.isNotEmpty() }
                    .maxByOrNull { it.length } ?: anchor.stopId
                val stopIds = cluster.map { it.stopId }.distinct()
                val stopCodes = cluster.map {
                    it.stopCode?.trim()?.takeIf { code -> code.isNotEmpty() } ?: it.stopId
                }.distinct()
                val validCoords = cluster.mapNotNull { s ->
                    if (s.stopLat != null && s.stopLon != null) s.stopLat to s.stopLon else null
                }
                val avgLat = if (validCoords.isNotEmpty()) validCoords.map { it.first }.average() else null
                val avgLon = if (validCoords.isNotEmpty()) validCoords.map { it.second }.average() else null
                val projected = if (avgLat != null && avgLon != null) {
                    TenerifeGeoProjection.project(avgLat, avgLon)
                } else {
                    null
                }

                val clusterTokens = TitsaTextMatcher.significantTokens(sibNorm)
                val matchedNode = nodeMetaById.values.firstOrNull { (node, nodeTokens) ->
                    clusterTokens.isNotEmpty() && clusterTokens == nodeTokens
                }?.first

                if (matchedNode != null) {
                    matchedNodeStopIds.getOrPut(matchedNode.id) { LinkedHashSet() }.addAll(stopIds + stopCodes)
                    if (avgLat != null && avgLon != null) {
                        matchedNodeCoords.putIfAbsent(matchedNode.id, avgLat to avgLon)
                    }
                    continue
                }

                val isHub = TitsaBusLineFilter.isTransferStopName(bestName)
                val subtitle = if (cluster.size > 1) {
                    "GTFS zastávka (${cluster.size} směry) · ${stopCodes.take(2).joinToString()}"
                } else {
                    "GTFS zastávka · TITSA ${stopCodes.firstOrNull() ?: anchor.stopId}"
                }
                val minorStop = if (projected != null) {
                    MinorMapStop(
                        id = "minor_${cluster.first().stopId}",
                        stopIds = stopIds,
                        stopCodes = stopCodes,
                        name = bestName,
                        shortLabel = TenerifeGeoProjection.shortStopLabel(bestName),
                        x = projected.first,
                        y = projected.second,
                        isTransferHub = isHub
                    )
                } else {
                    null
                }

                result.add(
                    IndexedSearchPlace(
                        place = PlannerPlace(
                            id = "gtfs_${cluster.first().stopId}",
                            name = bestName,
                            subtitle = subtitle,
                            stopIds = (stopIds + stopCodes).distinct(),
                            nodeId = null,
                            x = projected?.first,
                            y = projected?.second,
                            lat = avgLat,
                            lon = avgLon
                        ),
                        isMajorNode = false,
                        isTransferHub = isHub,
                        expandedName = TitsaTextMatcher.expandedString(bestName),
                        significantTokens = clusterTokens,
                        rawCodesUpper = (stopIds + stopCodes).map { it.uppercase() }.toSet(),
                        minorMapStop = minorStop
                    )
                )
            }
        }

        // Ensure all curated nodes exist in the index with any matched GTFS stop IDs attached
        for (node in TitsaIslandNetworkData.nodes) {
            val attachedIds = matchedNodeStopIds[node.id]?.toList().orEmpty()
            val coords = matchedNodeCoords[node.id]
            result.add(
                IndexedSearchPlace(
                    place = PlannerPlace(
                        id = "node_${node.id}",
                        name = node.name,
                        subtitle = if (node.isTransferHub) "Přestupní uzel (T) · ${node.region}" else node.region,
                        stopIds = attachedIds,
                        nodeId = node.id,
                        x = node.x,
                        y = node.y,
                        lat = coords?.first,
                        lon = coords?.second
                    ),
                    isMajorNode = true,
                    isTransferHub = node.isTransferHub,
                    expandedName = TitsaTextMatcher.expandedString(node.name),
                    significantTokens = TitsaTextMatcher.significantTokens(node.name),
                    rawCodesUpper = (attachedIds + node.id).map { it.uppercase() }.toSet(),
                    minorMapStop = null
                )
            )
        }

        return result
    }

    private companion object {
        const val SQL_CHUNK_SIZE = 450
    }
}
