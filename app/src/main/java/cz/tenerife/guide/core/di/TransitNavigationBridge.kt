package cz.tenerife.guide.core.di

import cz.tenerife.guide.feature.lines.PlannerPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates cross-tab line filter and Od–Do trip planner requests (e.g., jumping from a
 * station/line context menu directly to the Departure Board or Od–Do planner).
 */
@Singleton
class TransitNavigationBridge @Inject constructor() {

    private val _pendingBoardLineFilter = MutableStateFlow<String?>(null)
    val pendingBoardLineFilter: StateFlow<String?> = _pendingBoardLineFilter.asStateFlow()

    private val _pendingBoardStationId = MutableStateFlow<String?>(null)
    val pendingBoardStationId: StateFlow<String?> = _pendingBoardStationId.asStateFlow()

    private val _pendingPlannerOrigin = MutableStateFlow<PlannerPlace?>(null)
    val pendingPlannerOrigin: StateFlow<PlannerPlace?> = _pendingPlannerOrigin.asStateFlow()

    private val _pendingPlannerDestination = MutableStateFlow<PlannerPlace?>(null)
    val pendingPlannerDestination: StateFlow<PlannerPlace?> = _pendingPlannerDestination.asStateFlow()

    fun requestBoardLineFilter(lineNumber: String) {
        val cleaned = lineNumber.trim()
        if (cleaned.isNotEmpty()) {
            _pendingBoardLineFilter.value = cleaned
        }
    }

    fun clearPendingBoardLineFilter() {
        _pendingBoardLineFilter.value = null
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
}
