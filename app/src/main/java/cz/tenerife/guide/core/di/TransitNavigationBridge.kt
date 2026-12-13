package cz.tenerife.guide.core.di

import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.feature.lines.PlannerPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Directional request for opening a specific line & boarding stop on the Departure Board.
 */
data class BoardLineLaunchRequest(
    val lineNumber: String,
    val boardStopName: String? = null,
    val boardStopIds: List<String> = emptyList(),
    val targetDestinationName: String? = null,
    val directionId: Int? = null
)

/**
 * Coordinates cross-tab line filter, directional departure requests, and `Od–Do` trip planner
 * requests across screens, plus fallback lookup for contextual directional departures.
 */
@Singleton
class TransitNavigationBridge @Inject constructor() {

    private val _pendingBoardLineFilter = MutableStateFlow<String?>(null)
    val pendingBoardLineFilter: StateFlow<String?> = _pendingBoardLineFilter.asStateFlow()

    private val _pendingBoardLineRequest = MutableStateFlow<BoardLineLaunchRequest?>(null)
    val pendingBoardLineRequest: StateFlow<BoardLineLaunchRequest?> = _pendingBoardLineRequest.asStateFlow()

    private val _pendingBoardStationId = MutableStateFlow<String?>(null)
    val pendingBoardStationId: StateFlow<String?> = _pendingBoardStationId.asStateFlow()

    private val _pendingPlannerOrigin = MutableStateFlow<PlannerPlace?>(null)
    val pendingPlannerOrigin: StateFlow<PlannerPlace?> = _pendingPlannerOrigin.asStateFlow()

    private val _pendingPlannerDestination = MutableStateFlow<PlannerPlace?>(null)
    val pendingPlannerDestination: StateFlow<PlannerPlace?> = _pendingPlannerDestination.asStateFlow()

    private val contextualDeparturesCache = ConcurrentHashMap<String, Departure>()

    fun requestBoardLineFilter(lineNumber: String) {
        val cleaned = lineNumber.trim()
        if (cleaned.isNotEmpty()) {
            _pendingBoardLineFilter.value = cleaned
        }
    }

    fun clearPendingBoardLineFilter() {
        _pendingBoardLineFilter.value = null
    }

    fun requestBoardLineDepartures(request: BoardLineLaunchRequest) {
        if (request.lineNumber.trim().isNotEmpty()) {
            _pendingBoardLineRequest.value = request
        }
    }

    fun clearPendingBoardLineRequest() {
        _pendingBoardLineRequest.value = null
    }

    fun requestBoardStation(stationId: String) {
        val cleaned = stationId.trim()
        if (cleaned.isNotEmpty()) {
            _pendingBoardStationId.value = cleaned
        }
    }

    fun clearPendingBoardStationId() {
        _pendingBoardStationId.value = null
    }

    fun requestPlannerOrigin(place: PlannerPlace) {
        _pendingPlannerOrigin.value = place
    }

    fun requestPlannerDestination(place: PlannerPlace) {
        _pendingPlannerDestination.value = place
    }

    fun clearPendingPlannerPlaces() {
        _pendingPlannerOrigin.value = null
        _pendingPlannerDestination.value = null
    }

    fun cacheContextualDepartures(departures: List<Departure>) {
        departures.forEach { dep ->
            contextualDeparturesCache["${dep.stationId}::${dep.id}"] = dep
        }
    }

    fun findContextualDeparture(stationId: String, departureId: String): Departure? {
        return contextualDeparturesCache["$stationId::$departureId"]
    }
}
