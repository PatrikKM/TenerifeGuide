package cz.tenerife.guide.feature.board

import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.data.transport.gtfs.StopSearchGroup
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig
import java.time.ZonedDateTime

sealed interface DepartureBoardUiState {
    data object Loading : DepartureBoardUiState

    data class Success(
        val allDepartures: List<Departure>,
        val filteredDepartures: List<Departure>,
        val isFilteredEmpty: Boolean,
        val isFavoritesFilterEmpty: Boolean = false,
        val availableDirections: List<String> = emptyList()
    ) : DepartureBoardUiState

    data class Empty(
        val stationName: String,
        val reason: String,
        val isMissingGtfsData: Boolean = false
    ) : DepartureBoardUiState

    data class Error(
        val message: String
    ) : DepartureBoardUiState
}

data class BoardChromeState(
    val stations: List<StationConfig>,
    val selectedStation: StationConfig,
    val currentCanaryTime: ZonedDateTime,
    val currentCanaryTimeFormatted: String,
    val currentCanaryDateFormatted: String,
    val dataSourceMode: DataSourceMode,
    val gtfsLastUpdatedFormatted: String?,
    val lastLiveUpdatedFormatted: String? = null,
    val gtfsSyncState: GtfsSyncState,
    val searchQuery: String,
    val isRefreshing: Boolean,
    val favoriteLines: Set<String> = emptySet(),
    val favoriteStationIds: Set<String> = emptySet(),
    val stationWeatherMap: Map<String, StationWeatherInfo> = emptyMap(),
    val onlyFavoritesFilter: Boolean = false,
    val selectedDirectionFilter: String? = null,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45,
    val highContrastEnabled: Boolean = false
)

data class GlobalLineMatch(
    val routeId: String,
    val lineNumber: String,
    val routeLongName: String,
    val colorHex: Long,
    val fromGtfs: Boolean
)

data class GlobalStationMatch(
    val id: String,
    val name: String,
    val subtitle: String,
    val existingStationId: String?,
    val gtfsStopGroup: StopSearchGroup?
)

data class GlobalBoardSearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val matchingRoutes: List<GlobalLineMatch> = emptyList(),
    val matchingStations: List<GlobalStationMatch> = emptyList()
) {
    val hasAnyMatches: Boolean
        get() = matchingRoutes.isNotEmpty() || matchingStations.isNotEmpty()
}
