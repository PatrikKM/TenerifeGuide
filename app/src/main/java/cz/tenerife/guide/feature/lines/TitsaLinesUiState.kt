package cz.tenerife.guide.feature.lines

import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.tr

enum class TitsaLinesTab(val label: String) {
    ISLAND_DIAGRAM("Diagram ostrova"),
    ROUTE_LIST("Seznam linek");

    fun localizedLabel(language: AppLanguage): String = when (this) {
        ISLAND_DIAGRAM -> tr(language, "Diagram ostrova", "Island Diagram")
        ROUTE_LIST -> tr(language, "Seznam linek", "Lines List")
    }
}

data class RouteDirectionOption(
    val tripId: String,
    val directionId: Int?,
    val label: String,
    val stops: List<RouteDiagramStop>,
    val isSyntheticReverse: Boolean = false
)

data class TitsaLinesUiState(
    val activeTab: TitsaLinesTab = TitsaLinesTab.ISLAND_DIAGRAM,
    val selectedCorridorId: String? = null,
    val selectedNodeId: String = "santa_cruz",
    val selectedMinorStop: MinorMapStop? = null,
    val selectedMinorStopLines: List<BusRouteSummary> = emptyList(),
    val isLoadingMinorStopLines: Boolean = false,
    val diagramSearchQuery: String = "",
    val diagramSearchMatches: List<PlannerPlace> = emptyList(),
    val diagramFocusTarget: Pair<Float, Float>? = null,
    val hasGtfsData: Boolean = false,
    val busRoutes: List<BusRouteSummary> = TitsaIslandNetworkData.fallbackBusRoutes,
    val routeSearchQuery: String = "",
    val stopMatchedRouteIds: Set<String> = emptySet(),
    val selectedRouteId: String? = null,
    val selectedRouteStops: List<RouteDiagramStop> = emptyList(),
    val selectedRouteDirections: List<RouteDirectionOption> = emptyList(),
    val selectedDirectionIndex: Int = 0,
    val isLoadingRouteStops: Boolean = false,
    val onlyTransferStopsOnRoute: Boolean = false,
    val selectedRouteDepartureStopName: String? = null,
    val selectedRouteDepartures: List<LegDepartureTime> = emptyList(),
    val isLoadingRouteDepartures: Boolean = false,
    val plannerOriginQuery: String = "",
    val plannerDestinationQuery: String = "",
    val plannerOrigin: PlannerPlace? = null,
    val plannerDestination: PlannerPlace? = null,
    val plannerOriginSuggestions: List<PlannerPlace> = emptyList(),
    val plannerDestinationSuggestions: List<PlannerPlace> = emptyList(),
    val plannerResults: List<PlannedJourney> = emptyList(),
    val isPlanningJourney: Boolean = false,
    val plannerHasSearched: Boolean = false,
    val activeJourneyForDiagram: PlannedJourney? = null,
    val nearestStops: List<NearestBusStop> = emptyList(),
    val nearestStopsOrigin: GeoPoint? = null,
    val nearestStopsUsingDemoLocation: Boolean = false,
    val isLoadingNearestStops: Boolean = false,
    val favoriteLines: Set<String> = emptySet(),
    val favoriteStationIds: Set<String> = emptySet(),
    val stationWeatherMap: Map<String, StationWeatherInfo> = emptyMap()
) {
    val corridors: List<BusCorridor>
        get() = TitsaIslandNetworkData.corridors

    val nodes: List<NetworkNode>
        get() = TitsaIslandNetworkData.nodes

    val edges: List<NetworkEdge>
        get() = TitsaIslandNetworkData.edges

    val selectedNode: NetworkNode
        get() = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()

    val selectedRoute: BusRouteSummary?
        get() = busRoutes.firstOrNull { it.routeId == selectedRouteId }

    val filteredBusRoutes: List<BusRouteSummary>
        get() {
            val trimmed = routeSearchQuery.trim()
            if (trimmed.isEmpty()) return busRoutes

            val fallbackMatchingLineKeys = if (!hasGtfsData) {
                val matchedNodeIds = TitsaIslandNetworkData.nodes
                    .filter { node ->
                        TitsaTextMatcher.matches(node.name, trimmed) ||
                            TitsaTextMatcher.matches(node.shortLabel, trimmed)
                    }
                    .map { it.id }
                    .toSet()
                if (matchedNodeIds.isEmpty()) {
                    emptySet()
                } else {
                    TitsaIslandNetworkData.fallbackRouteNodeIds
                        .filterValues { nodeIds -> nodeIds.any { it in matchedNodeIds } }
                        .keys
                }
            } else {
                emptySet()
            }

            return busRoutes.filter { route ->
                TitsaBusLineFilter.matchesRouteQuery(route.shortName, route.longName, trimmed) ||
                    route.routeId in stopMatchedRouteIds ||
                    TitsaBusLineFilter.normalizeLineKey(route.shortName) in fallbackMatchingLineKeys
            }
        }

    val visibleRouteStops: List<RouteDiagramStop>
        get() = if (onlyTransferStopsOnRoute) {
            selectedRouteStops.filter { it.isTransferHub }
        } else {
            selectedRouteStops
        }

    val transferStopsCountOnRoute: Int
        get() = selectedRouteStops.count { it.isTransferHub }

    val popularPlaces: List<PlannerPlace>
        get() {
            val nodeById = nodes.associateBy { it.id }
            return POPULAR_NODE_IDS.mapNotNull { id ->
                val node = nodeById[id] ?: return@mapNotNull null
                PlannerPlace(
                    id = "node_${node.id}",
                    name = node.name,
                    subtitle = node.region,
                    nodeId = node.id,
                    x = node.x,
                    y = node.y
                )
            }
        }

    companion object {
        private val POPULAR_NODE_IDS = listOf(
            "santa_cruz",
            "la_laguna",
            "punta_del_hidalgo",
            "puerto_cruz",
            "costa_adeje",
            "tfs",
            "teleferico_teide",
            "masca"
        )
    }
}
