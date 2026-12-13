package cz.tenerife.guide.feature.lines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DepartureBoard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.FullscreenSearchDialog
import cz.tenerife.guide.core.ui.components.LineContextMenuDialog
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.components.SearchTriggerField
import cz.tenerife.guide.core.ui.components.StationContextMenuDialog
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.components.IslandTransitDiagram
import cz.tenerife.guide.feature.lines.components.SelectedRouteMapCanvas

private data class LinesStationContext(
    val stationId: String,
    val name: String,
    val subtitle: String,
    val weather: StationWeatherInfo?,
    val plannerPlace: PlannerPlace
)

private data class LinesLineContext(
    val lineNumber: String,
    val longName: String?
)

@Composable
fun TitsaLinesRouteScreen(
    showBackButton: Boolean,
    initialLineNumber: String? = null,
    navigationBridge: TransitNavigationBridge? = null,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onOpenTripPlanner: () -> Unit = {},
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit,
    viewModel: TitsaLinesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var initialLineApplied by rememberSaveable(initialLineNumber) { mutableStateOf(false) }

    LaunchedEffect(initialLineNumber) {
        if (!initialLineNumber.isNullOrBlank() && !initialLineApplied) {
            initialLineApplied = true
            viewModel.onOpenLineFromDiagram(initialLineNumber)
        }
    }

    TitsaLinesScreen(
        uiState = uiState,
        showBackButton = showBackButton,
        favoriteCount = favoriteCount,
        language = language,
        onToggleLanguage = onToggleLanguage,
        onOpenFavorites = onOpenFavorites,
        onOpenHelp = onOpenHelp,
        onBackClick = onBackClick,
        onRequestExit = onRequestExit,
        onSelectTab = viewModel::onSelectTab,
        onSelectCorridor = viewModel::onSelectCorridor,
        onSelectNode = viewModel::onSelectNode,
        onDiagramSearchQueryChange = viewModel::onDiagramSearchQueryChange,
        onClearDiagramSearch = viewModel::onClearDiagramSearch,
        onDismissDiagramSearch = viewModel::onDismissDiagramSearch,
        onPickDiagramSearchPlace = viewModel::onPickDiagramSearchPlace,
        onOpenLineFromDiagram = viewModel::onOpenLineFromDiagram,
        onRouteSearchQueryChange = viewModel::onRouteSearchQueryChange,
        onClearRouteSearch = viewModel::onClearRouteSearch,
        onSelectRoute = viewModel::onSelectRoute,
        onSelectRouteDirection = viewModel::onSelectRouteDirection,
        onReverseRouteDirection = viewModel::onReverseSelectedRouteDirection,
        onSelectRouteStopForDepartures = viewModel::onSelectRouteStopForDepartures,
        onClearSelectedRoute = viewModel::onClearSelectedRoute,
        onToggleOnlyTransferStops = viewModel::onToggleOnlyTransferStopsOnRoute,
        onQuickSetOriginFromPlace = { place ->
            viewModel.onQuickSetOriginFromPlace(place)
            navigationBridge?.requestPlannerOrigin(place)
            onOpenTripPlanner()
        },
        onQuickSetDestinationFromPlace = { place ->
            viewModel.onQuickSetDestinationFromPlace(place)
            navigationBridge?.requestPlannerDestination(place)
            onOpenTripPlanner()
        },
        onToggleFavoriteLine = viewModel::onToggleFavoriteLine,
        onToggleFavoriteStation = viewModel::onToggleFavoriteStation,
        resolveTransferWeather = { stopName, lat, lon ->
            viewModel.resolveWeatherForTransferStop(stopName, lat, lon)
        },
        onOpenLineOnBoard = onOpenLineOnBoard
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TitsaLinesScreen(
    uiState: TitsaLinesUiState,
    showBackButton: Boolean = false,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onSelectTab: (TitsaLinesTab) -> Unit,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onDiagramSearchQueryChange: (String) -> Unit = {},
    onClearDiagramSearch: () -> Unit = {},
    onDismissDiagramSearch: (String) -> Unit = { onClearDiagramSearch() },
    onPickDiagramSearchPlace: (PlannerPlace) -> Unit = {},
    onOpenLineFromDiagram: (String) -> Unit,
    onRouteSearchQueryChange: (String) -> Unit,
    onClearRouteSearch: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onSelectRouteDirection: (Int) -> Unit = {},
    onReverseRouteDirection: () -> Unit = {},
    onSelectRouteStopForDepartures: (RouteDiagramStop) -> Unit = {},
    onClearSelectedRoute: () -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    onQuickSetOriginFromPlace: (PlannerPlace) -> Unit = {},
    onQuickSetDestinationFromPlace: (PlannerPlace) -> Unit = {},
    onToggleFavoriteLine: (String) -> Unit = {},
    onToggleFavoriteStation: (String) -> Unit = {},
    resolveTransferWeather: (String, Double?, Double?) -> StationWeatherInfo? = { _, _, _ -> null },
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    var isIslandDiagramFullscreen by rememberSaveable { mutableStateOf(false) }
    var isSelectedRouteFullscreen by rememberSaveable { mutableStateOf(false) }
    var isDiagramSearchFullscreen by rememberSaveable { mutableStateOf(false) }
    var diagramSearchSnapshot by rememberSaveable { mutableStateOf("") }
    var isRouteSearchFullscreen by rememberSaveable { mutableStateOf(false) }
    var routeSearchSnapshot by rememberSaveable { mutableStateOf("") }
    var stationContextTarget by remember { mutableStateOf<LinesStationContext?>(null) }
    var lineContextTarget by remember { mutableStateOf<LinesLineContext?>(null) }

    BackHandler(enabled = !showBackButton && uiState.selectedRouteId != null) {
        onClearSelectedRoute()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.boardBackground),
        containerColor = colors.boardBackground,
        contentWindowInsets = if (showBackButton) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("TITSA linky", "TITSA Lines"),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            BusOnlyPill(modifier = Modifier.align(Alignment.CenterVertically))
                        }
                    },
                    navigationIcon = {
                        AppTopBarBackButton(
                            onClick = {
                                if (!showBackButton && uiState.selectedRouteId != null) {
                                    onClearSelectedRoute()
                                } else {
                                    onBackClick()
                                }
                            },
                            tint = colors.textPrimary
                        )
                    },
                    actions = {
                        AppTopBarStandardActions(
                            language = language,
                            favoriteCount = favoriteCount,
                            onToggleLanguage = onToggleLanguage,
                            onOpenFavorites = onOpenFavorites,
                            onOpenHelp = onOpenHelp,
                            onRequestExit = onRequestExit
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.boardSurface,
                        titleContentColor = colors.textPrimary
                    )
                )
                HorizontalDivider(
                    color = colors.boardDivider,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.boardSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TitsaLinesTab.entries.forEach { tab ->
                    val selected = uiState.activeTab == tab
                    val localizedTabLabel = tab.localizedLabel(language)
                    val label = if (tab == TitsaLinesTab.ROUTE_LIST) {
                        "$localizedTabLabel (${uiState.busRoutes.size})"
                    } else {
                        localizedTabLabel
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.boardSurfaceElevated,
                            labelColor = colors.textSecondary,
                            selectedContainerColor = colors.accentAmberContainer,
                            selectedLabelColor = colors.accentAmber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colors.boardBorder,
                            selectedBorderColor = colors.accentAmber
                        )
                    )
                }
            }
            HorizontalDivider(color = colors.boardDivider)

            when (uiState.activeTab) {
                TitsaLinesTab.ISLAND_DIAGRAM -> {
                    IslandDiagramContent(
                        uiState = uiState,
                        onSelectCorridor = onSelectCorridor,
                        onSelectNode = onSelectNode,
                        onOpenDiagramSearch = {
                            diagramSearchSnapshot = uiState.diagramSearchQuery
                            isDiagramSearchFullscreen = true
                        },
                        onClearDiagramSearch = onClearDiagramSearch,
                        onOpenLineFromDiagram = onOpenLineFromDiagram,
                        onQuickSetOriginFromPlace = onQuickSetOriginFromPlace,
                        onQuickSetDestinationFromPlace = onQuickSetDestinationFromPlace,
                        onLongPressStation = { stationContextTarget = it },
                        onLongPressLine = { line, name -> lineContextTarget = LinesLineContext(line, name) },
                        onOpenFullscreen = { isIslandDiagramFullscreen = true }
                    )
                }

                TitsaLinesTab.ROUTE_LIST -> {
                    BusRoutesListContent(
                        uiState = uiState,
                        onOpenRouteSearch = {
                            routeSearchSnapshot = uiState.routeSearchQuery
                            isRouteSearchFullscreen = true
                        },
                        onClearSearch = onClearRouteSearch,
                        onSelectRoute = onSelectRoute,
                        onSelectRouteDirection = onSelectRouteDirection,
                        onReverseRouteDirection = onReverseRouteDirection,
                        onSelectRouteStopForDepartures = onSelectRouteStopForDepartures,
                        onClearSelectedRoute = onClearSelectedRoute,
                        onToggleOnlyTransferStops = onToggleOnlyTransferStops,
                        resolveTransferWeather = resolveTransferWeather,
                        onLongPressRoute = { route ->
                            lineContextTarget = LinesLineContext(route.shortName, route.longName)
                        },
                        onOpenFullscreen = { isSelectedRouteFullscreen = true },
                        onOpenLineOnBoard = onOpenLineOnBoard
                    )
                }
            }
        }
    }

    if (isIslandDiagramFullscreen) {
        IslandDiagramFullscreenDialog(
            uiState = uiState,
            onSelectCorridor = onSelectCorridor,
            onSelectNode = onSelectNode,
            onOpenLineFromDiagram = { line ->
                isIslandDiagramFullscreen = false
                onOpenLineFromDiagram(line)
            },
            onQuickSetOriginFromPlace = { place ->
                isIslandDiagramFullscreen = false
                onQuickSetOriginFromPlace(place)
            },
            onQuickSetDestinationFromPlace = { place ->
                isIslandDiagramFullscreen = false
                onQuickSetDestinationFromPlace(place)
            },
            onLongPressStation = { stationContextTarget = it },
            onLongPressLine = { line, name -> lineContextTarget = LinesLineContext(line, name) },
            onDismiss = { isIslandDiagramFullscreen = false }
        )
    }

    val activeRoute = uiState.selectedRoute
    if (isSelectedRouteFullscreen && activeRoute != null) {
        SelectedRouteFullscreenDialog(
            route = activeRoute,
            allStops = uiState.selectedRouteStops,
            visibleStops = uiState.visibleRouteStops,
            directions = uiState.selectedRouteDirections,
            selectedDirectionIndex = uiState.selectedDirectionIndex,
            isLoading = uiState.isLoadingRouteStops,
            onlyTransferStops = uiState.onlyTransferStopsOnRoute,
            hasGtfsData = uiState.hasGtfsData,
            departureStopName = uiState.selectedRouteDepartureStopName,
            departures = uiState.selectedRouteDepartures,
            isLoadingDepartures = uiState.isLoadingRouteDepartures,
            resolveTransferWeather = resolveTransferWeather,
            onSelectDirection = onSelectRouteDirection,
            onReverseDirection = onReverseRouteDirection,
            onSelectStopForDepartures = onSelectRouteStopForDepartures,
            onToggleOnlyTransferStops = onToggleOnlyTransferStops,
            onOpenLineOnBoard = {
                isSelectedRouteFullscreen = false
                val dir = uiState.selectedRouteDirections.getOrNull(uiState.selectedDirectionIndex)
                val activeStops = uiState.selectedRouteStops
                val activeStop = activeStops.firstOrNull { it.name == uiState.selectedRouteDepartureStopName }
                    ?: activeStops.firstOrNull()
                onOpenLineOnBoard(
                    BoardLineLaunchRequest(
                        lineNumber = activeRoute.shortName,
                        boardStopName = activeStop?.name,
                        boardStopIds = activeStop?.let { listOf(it.stopId, it.stopCode) }.orEmpty(),
                        targetDestinationName = activeStops.lastOrNull()?.name,
                        directionId = dir?.takeIf { !it.isSyntheticReverse }?.directionId
                    )
                )
            },
            onDismiss = { isSelectedRouteFullscreen = false }
        )
    }

    if (isDiagramSearchFullscreen) {
        FullscreenSearchDialog(
            query = uiState.diagramSearchQuery,
            onQueryChange = onDiagramSearchQueryChange,
            onClearQuery = onClearDiagramSearch,
            placeholder = tr(
                "Najít stanici nebo zastávku (např. Punta del Hidalgo)…",
                "Find station or stop (e.g. Punta del Hidalgo)…"
            ),
            subtitle = tr(
                "Výběr místa na diagramu sítě Tenerife",
                "Pick stop or station on Tenerife network diagram"
            ),
            autoFocus = true,
            onBackClick = {
                onDismissDiagramSearch(diagramSearchSnapshot)
                isDiagramSearchFullscreen = false
            }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.diagramSearchQuery.trim().length < 2) {
                    item(key = "diag_popular_header") {
                        Text(
                            text = tr("HLAVNÍ STANICE A CÍLE", "MAIN HUBS & DESTINATIONS"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                    items(uiState.popularPlaces, key = { "diag_pop_${it.id}" }) { place ->
                        val weather = place.nodeId?.let { uiState.stationWeatherMap[it] }
                        DiagramPlaceSearchRow(
                            place = place,
                            weather = weather,
                            onClick = {
                                onPickDiagramSearchPlace(place)
                                isDiagramSearchFullscreen = false
                            }
                        )
                    }
                    item(key = "diag_search_hint") {
                        Text(
                            text = tr(
                                "Zadejte alespoň 2 znaky pro hledání mezi všemi zastávkami TITSA.",
                                "Type at least 2 characters to search all TITSA stops."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                } else if (uiState.diagramSearchMatches.isEmpty()) {
                    item(key = "diag_search_empty") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.boardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.boardBorder)
                        ) {
                            Text(
                                text = tr(
                                    "Žádná zastávka na Tenerife neodpovídá dotazu „${uiState.diagramSearchQuery}“.",
                                    "No Tenerife stop matches \"${uiState.diagramSearchQuery}\"."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    item(key = "diag_matches_header") {
                        Text(
                            text = tr(
                                "NALEZENÉ ZASTÁVKY (${uiState.diagramSearchMatches.size})",
                                "MATCHING STOPS (${uiState.diagramSearchMatches.size})"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                    items(uiState.diagramSearchMatches, key = { "diag_sug_${it.id}" }) { place ->
                        val weather = place.nodeId?.let { uiState.stationWeatherMap[it] }
                        DiagramPlaceSearchRow(
                            place = place,
                            weather = weather,
                            onClick = {
                                onPickDiagramSearchPlace(place)
                                isDiagramSearchFullscreen = false
                            }
                        )
                    }
                }
            }
        }
    }

    if (isRouteSearchFullscreen) {
        FullscreenSearchDialog(
            query = uiState.routeSearchQuery,
            onQueryChange = onRouteSearchQueryChange,
            onClearQuery = onClearRouteSearch,
            placeholder = tr(
                "Hledat linku nebo obec (např. 050, Punta del Hidalgo)…",
                "Search line or town (e.g. 050, Punta del Hidalgo)…"
            ),
            subtitle = tr(
                "Nalezeno linek: ${uiState.filteredBusRoutes.size}",
                "Matching lines: ${uiState.filteredBusRoutes.size}"
            ),
            autoFocus = true,
            onBackClick = {
                if (routeSearchSnapshot.isBlank()) {
                    onClearRouteSearch()
                } else {
                    onRouteSearchQueryChange(routeSearchSnapshot)
                }
                isRouteSearchFullscreen = false
            }
        ) {
            if (uiState.filteredBusRoutes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.boardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.boardBorder)
                    ) {
                        Text(
                            text = tr(
                                "Žádná autobusová linka TITSA neodpovídá dotazu „${uiState.routeSearchQuery}“.",
                                "No TITSA bus line matches \"${uiState.routeSearchQuery}\"."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.filteredBusRoutes,
                        key = { "fs_route_${it.routeId}" }
                    ) { route ->
                        val isSelected = route.routeId == uiState.selectedRouteId
                        val normalizedKey = TitsaBusLineFilter.normalizeLineKey(route.shortName)
                        val isFavorite = normalizedKey in uiState.favoriteLines ||
                            route.shortName in uiState.favoriteLines
                        BusRouteSummaryCard(
                            route = route,
                            isSelected = isSelected,
                            isFavorite = isFavorite,
                            onClick = {
                                if (uiState.selectedRouteId != route.routeId) {
                                    onSelectRoute(route.routeId)
                                }
                                isRouteSearchFullscreen = false
                            },
                            onLongClick = {
                                lineContextTarget = LinesLineContext(route.shortName, route.longName)
                            }
                        )
                    }
                }
            }
        }
    }

    stationContextTarget?.let { target ->
        val isFav = target.stationId in uiState.favoriteStationIds
        StationContextMenuDialog(
            stationName = target.name,
            subtitle = target.subtitle,
            weather = target.weather,
            isFavorite = isFav,
            onDismiss = { stationContextTarget = null },
            onOpenDepartures = null,
            onInsertIntoSearch = {
                diagramSearchSnapshot = uiState.diagramSearchQuery
                onSelectTab(TitsaLinesTab.ISLAND_DIAGRAM)
                onDiagramSearchQueryChange(target.name)
                isDiagramSearchFullscreen = true
            },
            onToggleFavorite = { onToggleFavoriteStation(target.stationId) },
            onPlanFromHere = { onQuickSetOriginFromPlace(target.plannerPlace) },
            onPlanToHere = { onQuickSetDestinationFromPlace(target.plannerPlace) }
        )
    }

    lineContextTarget?.let { target ->
        val key = TitsaBusLineFilter.normalizeLineKey(target.lineNumber)
        val isFav = key in uiState.favoriteLines || target.lineNumber in uiState.favoriteLines
        LineContextMenuDialog(
            lineNumber = target.lineNumber,
            routeLongName = target.longName,
            isFavorite = isFav,
            onDismiss = { lineContextTarget = null },
            onOpenDepartures = {
                val activeDir = uiState.selectedRouteDirections.getOrNull(uiState.selectedDirectionIndex)
                val matchesActive = uiState.selectedRoute?.shortName.equals(target.lineNumber, ignoreCase = true)
                val activeStops = if (matchesActive) uiState.selectedRouteStops else emptyList()
                onOpenLineOnBoard(
                    BoardLineLaunchRequest(
                        lineNumber = target.lineNumber,
                        boardStopName = activeStops.firstOrNull()?.name,
                        boardStopIds = activeStops.firstOrNull()?.let { listOf(it.stopId, it.stopCode) }.orEmpty(),
                        targetDestinationName = activeStops.lastOrNull()?.name,
                        directionId = activeDir?.takeIf { matchesActive && !it.isSyntheticReverse }?.directionId
                    )
                )
            },
            onOpenLineDetail = { onOpenLineFromDiagram(target.lineNumber) },
            onInsertIntoSearch = {
                routeSearchSnapshot = uiState.routeSearchQuery
                onSelectTab(TitsaLinesTab.ROUTE_LIST)
                onRouteSearchQueryChange(target.lineNumber)
                isRouteSearchFullscreen = true
            },
            onToggleFavorite = { onToggleFavoriteLine(target.lineNumber) }
        )
    }
}

@Composable
private fun BusOnlyPill(modifier: Modifier = Modifier) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.statusOnTimeContainer)
            .border(1.dp, colors.statusOnTime.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.DirectionsBus,
            contentDescription = null,
            tint = colors.statusOnTime,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = tr("Pouze autobusy", "Buses only"),
            style = MaterialTheme.typography.labelSmall,
            color = colors.statusOnTime,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslandDiagramContent(
    uiState: TitsaLinesUiState,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onOpenDiagramSearch: () -> Unit,
    onClearDiagramSearch: () -> Unit,
    onOpenLineFromDiagram: (String) -> Unit,
    onQuickSetOriginFromPlace: (PlannerPlace) -> Unit,
    onQuickSetDestinationFromPlace: (PlannerPlace) -> Unit,
    onLongPressStation: (LinesStationContext) -> Unit,
    onLongPressLine: (String, String?) -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "diagram_search") {
            SearchTriggerField(
                value = uiState.diagramSearchQuery,
                placeholder = tr(
                    "Najít stanici nebo zastávku (např. Punta del Hidalgo)…",
                    "Find station or stop (e.g. Punta del Hidalgo)…"
                ),
                onClick = onOpenDiagramSearch,
                onClear = onClearDiagramSearch
            )
        }

        item(key = "diagram_controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(
                        "Přehled hlavních uzlů (T) a klíčových cílů",
                        "Overview of transfer hubs (T) & key destinations"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOpenFullscreen,
                    border = BorderStroke(1.dp, colors.accentAmber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentAmber)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Celá obrazovka", "Fullscreen"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        item(key = "corridors") {
            CorridorFilterChips(
                corridors = uiState.corridors,
                selectedCorridorId = uiState.selectedCorridorId,
                onSelectCorridor = onSelectCorridor
            )
        }

        item(key = "diagram") {
            IslandTransitDiagram(
                corridors = uiState.corridors,
                nodes = uiState.nodes,
                edges = uiState.edges,
                selectedCorridorId = uiState.selectedCorridorId,
                selectedNodeId = uiState.selectedNodeId,
                onSelectNode = onSelectNode,
                focusedMinorStop = uiState.selectedMinorStop,
                focusTarget = uiState.diagramFocusTarget,
                stationWeatherMap = uiState.stationWeatherMap,
                isFullscreen = false,
                onToggleFullscreen = onOpenFullscreen
            )
        }

        item(key = "selected_node") {
            SelectedStopOrNodeCard(
                selectedNode = uiState.selectedNode,
                selectedMinorStop = uiState.selectedMinorStop,
                selectedMinorStopLines = uiState.selectedMinorStopLines,
                isLoadingMinorStopLines = uiState.isLoadingMinorStopLines,
                stationWeather = if (uiState.selectedMinorStop == null && uiState.selectedNode.isTransferHub) {
                    uiState.stationWeatherMap[uiState.selectedNode.id]
                } else {
                    null
                },
                isStationFavorite = (uiState.selectedMinorStop?.id ?: uiState.selectedNode.id) in uiState.favoriteStationIds,
                favoriteLines = uiState.favoriteLines,
                onLineClick = onOpenLineFromDiagram,
                onLongPressLine = onLongPressLine,
                onLongPressStation = onLongPressStation,
                onQuickSetOrigin = onQuickSetOriginFromPlace,
                onQuickSetDestination = onQuickSetDestinationFromPlace
            )
        }

        item(key = "legend") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.boardSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.boardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TransferBadgeIcon(size = 22.dp)
                            Text(
                                text = tr(
                                    "Přestupní bod (T) · Intercambiador / Estación",
                                    "Transfer Hub (T) · Intercambiador / Estación"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                softWrap = true
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(colors.boardSurface)
                                    .border(2.dp, colors.textSecondary, CircleShape)
                            )
                            Text(
                                text = tr(
                                    "Důležitá cílová zastávka / letovisko",
                                    "Key destination / resort stop"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Text(
                        text = tr(
                            "Hlavní pohled zobrazuje pouze přestupní uzly (T) a důležité cíle. Všechny malé zastávky se zobrazují po zvolení konkrétní linky nebo trasy s přestupem.",
                            "Main view shows transfer hubs (T) and major destinations only. All minor stops appear when selecting a specific line or transfer journey."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CorridorFilterChips(
    corridors: List<BusCorridor>,
    selectedCorridorId: String?,
    onSelectCorridor: (String?) -> Unit,
    scrollableRow: Boolean = false
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val content: @Composable () -> Unit = {
        val allSelected = selectedCorridorId == null
        FilterChip(
            selected = allSelected,
            onClick = { onSelectCorridor(null) },
            label = {
                Text(
                    text = tr("Celý ostrov", "Whole island"),
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = colors.boardSurface,
                labelColor = colors.textSecondary,
                selectedContainerColor = colors.accentAmberContainer,
                selectedLabelColor = colors.accentAmber
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = allSelected,
                borderColor = colors.boardBorder,
                selectedBorderColor = colors.accentAmber
            )
        )

        corridors.forEach { corridor ->
            val selected = selectedCorridorId == corridor.id
            val corridorColor = Color(corridor.colorHex)
            FilterChip(
                selected = selected,
                onClick = { onSelectCorridor(corridor.id) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(corridorColor)
                    )
                },
                label = {
                    Text(
                        text = localizeTransportText(corridor.name, language),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.boardSurface,
                    labelColor = colors.textSecondary,
                    selectedContainerColor = corridorColor.copy(alpha = 0.18f),
                    selectedLabelColor = colors.textPrimary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = colors.boardBorder,
                    selectedBorderColor = corridorColor
                )
            )
        }
    }

    if (scrollableRow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun PlaceSuggestionDropdown(
    suggestions: List<PlannerPlace>,
    onSelect: (PlannerPlace) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.accentAmber.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.heightIn(max = 220.dp)) {
            suggestions.forEachIndexed { index, place ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(place) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = colors.accentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                        Text(
                            text = localizeTransportText(place.subtitle, LocalAppLanguage.current),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }
                if (index < suggestions.lastIndex) {
                    HorizontalDivider(color = colors.boardDivider)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SelectedStopOrNodeCard(
    selectedNode: NetworkNode,
    selectedMinorStop: MinorMapStop?,
    selectedMinorStopLines: List<BusRouteSummary>,
    isLoadingMinorStopLines: Boolean,
    stationWeather: StationWeatherInfo? = null,
    isStationFavorite: Boolean = false,
    favoriteLines: Set<String> = emptySet(),
    onLineClick: (String) -> Unit,
    onLongPressLine: (String, String?) -> Unit = { _, _ -> },
    onLongPressStation: (LinesStationContext) -> Unit = {},
    onQuickSetOrigin: (PlannerPlace) -> Unit,
    onQuickSetDestination: (PlannerPlace) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val isMinor = selectedMinorStop != null
    val title = selectedMinorStop?.name ?: selectedNode.name
    val isHub = selectedMinorStop?.isTransferHub ?: selectedNode.isTransferHub
    val stationId = selectedMinorStop?.id ?: selectedNode.id
    val regionLabel = localizeTransportText(selectedNode.region, language)
    val subtitle = if (selectedMinorStop != null) {
        val codes = selectedMinorStop.stopCodes.joinToString()
        if (isHub) {
            tr("Přestupní zastávka (T) · TITSA $codes", "Transfer hub (T) · TITSA $codes")
        } else {
            tr("Zastávka TITSA $codes", "TITSA stop $codes")
        }
    } else if (isHub) {
        tr("Přestupní uzel (T) · $regionLabel", "Transfer Hub (T) · $regionLabel")
    } else {
        tr("Průjezdní / cílová zastávka · $regionLabel", "Through / destination stop · $regionLabel")
    }
    val placeForPlanner = if (selectedMinorStop != null) {
        PlannerPlace(
            id = selectedMinorStop.id,
            name = selectedMinorStop.name,
            subtitle = subtitle,
            stopIds = selectedMinorStop.stopIds,
            x = selectedMinorStop.x,
            y = selectedMinorStop.y
        )
    } else {
        PlannerPlace(
            id = "node_${selectedNode.id}",
            name = selectedNode.name,
            subtitle = regionLabel,
            nodeId = selectedNode.id,
            x = selectedNode.x,
            y = selectedNode.y
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    onLongPressStation(
                        LinesStationContext(
                            stationId = stationId,
                            name = title,
                            subtitle = subtitle,
                            weather = stationWeather,
                            plannerPlace = placeForPlanner
                        )
                    )
                }
            ),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isHub || isMinor) colors.accentAmber.copy(alpha = 0.55f) else colors.boardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isHub) {
                    TransferBadgeIcon(size = 28.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(colors.boardSurfaceElevated)
                            .border(2.dp, colors.accentAmber, CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            softWrap = true,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isStationFavorite) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = tr("Oblíbená stanice", "Favorite station"),
                                tint = colors.accentAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHub) colors.accentAmber else colors.textSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    if (stationWeather != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StationWeatherBadge(
                            weather = stationWeather,
                            compact = false,
                            showConditionText = true
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onQuickSetOrigin(placeForPlanner) },
                    border = BorderStroke(1.dp, colors.boardBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tr("Plánovat odtud", "Plan from here"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                }
                OutlinedButton(
                    onClick = { onQuickSetDestination(placeForPlanner) },
                    border = BorderStroke(1.dp, colors.boardBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tr("Plánovat sem", "Plan to here"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentAmber
                    )
                }
            }

            if (isMinor && isLoadingMinorStopLines) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accentAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr("Načítám autobusové linky na zastávce…", "Loading bus lines at stop…"),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            } else if (isMinor) {
                Text(
                    text = if (selectedMinorStopLines.isNotEmpty()) {
                        tr(
                            "Obsluhující linky TITSA (${selectedMinorStopLines.size}):",
                            "Serving TITSA bus lines (${selectedMinorStopLines.size}):"
                        )
                    } else {
                        tr(
                            "Pro tuto zastávku nebyla v aktuálních jízdních řádech nalezena žádná linka.",
                            "No bus line found for this stop in current timetables."
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                if (selectedMinorStopLines.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedMinorStopLines.forEach { route ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = { onLineClick(route.shortName) },
                                        onLongClick = { onLongPressLine(route.shortName, route.longName) }
                                    )
                            ) {
                                LineNumberBadge(
                                    lineNumber = route.shortName,
                                    colorHex = route.colorHex
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = tr(
                        "Hlavní autobusové linky (klepnutí: trasa · dlouhý stisk: oblíbené):",
                        "Main bus lines (tap: route · long-press: favorite):"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedNode.lines.forEach { line ->
                        val isLineFav = TitsaBusLineFilter.normalizeLineKey(line) in favoriteLines ||
                            line in favoriteLines
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { onLineClick(line) },
                                    onLongClick = { onLongPressLine(line, null) }
                                )
                        ) {
                            LineNumberBadge(
                                lineNumber = if (isLineFav) "$line★" else line,
                                colorHex = if (selectedNode.isTransferHub) 0xFF1D4ED8 else 0xFF334155
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandDiagramFullscreenDialog(
    uiState: TitsaLinesUiState,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onOpenLineFromDiagram: (String) -> Unit,
    onQuickSetOriginFromPlace: (PlannerPlace) -> Unit,
    onQuickSetDestinationFromPlace: (PlannerPlace) -> Unit,
    onLongPressStation: (LinesStationContext) -> Unit,
    onLongPressLine: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.boardBackground)
                .systemBarsPadding(),
            color = colors.boardBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.boardSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr("Diagram sítě Tenerife", "Tenerife Network Diagram"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.FullscreenExit,
                            contentDescription = tr("Zavřít celou obrazovku", "Exit fullscreen"),
                            tint = colors.accentAmber
                        )
                    }
                }
                HorizontalDivider(color = colors.boardDivider)

                Box(modifier = Modifier.background(colors.boardSurface)) {
                    CorridorFilterChips(
                        corridors = uiState.corridors,
                        selectedCorridorId = uiState.selectedCorridorId,
                        onSelectCorridor = onSelectCorridor,
                        scrollableRow = true
                    )
                }
                HorizontalDivider(color = colors.boardDivider)

                IslandTransitDiagram(
                    corridors = uiState.corridors,
                    nodes = uiState.nodes,
                    edges = uiState.edges,
                    selectedCorridorId = uiState.selectedCorridorId,
                    selectedNodeId = uiState.selectedNodeId,
                    onSelectNode = onSelectNode,
                    focusedMinorStop = uiState.selectedMinorStop,
                    focusTarget = uiState.diagramFocusTarget,
                    stationWeatherMap = uiState.stationWeatherMap,
                    isFullscreen = true,
                    onToggleFullscreen = onDismiss,
                    modifier = Modifier.weight(1f)
                )

                HorizontalDivider(color = colors.boardDivider)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .padding(10.dp)
                ) {
                    SelectedStopOrNodeCard(
                        selectedNode = uiState.selectedNode,
                        selectedMinorStop = uiState.selectedMinorStop,
                        selectedMinorStopLines = uiState.selectedMinorStopLines,
                        isLoadingMinorStopLines = uiState.isLoadingMinorStopLines,
                        stationWeather = if (uiState.selectedMinorStop == null && uiState.selectedNode.isTransferHub) {
                            uiState.stationWeatherMap[uiState.selectedNode.id]
                        } else {
                            null
                        },
                        isStationFavorite = (uiState.selectedMinorStop?.id ?: uiState.selectedNode.id) in uiState.favoriteStationIds,
                        favoriteLines = uiState.favoriteLines,
                        onLineClick = onOpenLineFromDiagram,
                        onLongPressLine = onLongPressLine,
                        onLongPressStation = onLongPressStation,
                        onQuickSetOrigin = onQuickSetOriginFromPlace,
                        onQuickSetDestination = onQuickSetDestinationFromPlace
                    )
                }
            }
        }
    }
}

@Composable
private fun BusRoutesListContent(
    uiState: TitsaLinesUiState,
    onOpenRouteSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onSelectRouteDirection: (Int) -> Unit,
    onReverseRouteDirection: () -> Unit,
    onSelectRouteStopForDepartures: (RouteDiagramStop) -> Unit,
    onClearSelectedRoute: () -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    resolveTransferWeather: (String, Double?, Double?) -> StationWeatherInfo?,
    onLongPressRoute: (BusRouteSummary) -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "route_search") {
            SearchTriggerField(
                value = uiState.routeSearchQuery,
                placeholder = tr(
                    "Hledat linku nebo obec (např. 050, Punta del Hidalgo)…",
                    "Search line or town (e.g. 050, Punta del Hidalgo)…"
                ),
                onClick = onOpenRouteSearch,
                onClear = onClearSearch
            )
        }

        val activeRoute = uiState.selectedRoute
        if (activeRoute != null) {
            item(key = "selected_route_diagram") {
                RouteDiagramCard(
                    route = activeRoute,
                    allStops = uiState.selectedRouteStops,
                    stops = uiState.visibleRouteStops,
                    directions = uiState.selectedRouteDirections,
                    selectedDirectionIndex = uiState.selectedDirectionIndex,
                    isLoading = uiState.isLoadingRouteStops,
                    onlyTransferStops = uiState.onlyTransferStopsOnRoute,
                    hasGtfsData = uiState.hasGtfsData,
                    departureStopName = uiState.selectedRouteDepartureStopName,
                    departures = uiState.selectedRouteDepartures,
                    isLoadingDepartures = uiState.isLoadingRouteDepartures,
                    totalStopsCount = uiState.selectedRouteStops.size,
                    transferStopsCount = uiState.transferStopsCountOnRoute,
                    resolveTransferWeather = resolveTransferWeather,
                    onSelectDirection = onSelectRouteDirection,
                    onReverseDirection = onReverseRouteDirection,
                    onSelectStopForDepartures = onSelectRouteStopForDepartures,
                    onToggleOnlyTransferStops = onToggleOnlyTransferStops,
                    onOpenFullscreen = onOpenFullscreen,
                    onOpenLineOnBoard = {
                        val dir = uiState.selectedRouteDirections.getOrNull(uiState.selectedDirectionIndex)
                        val activeStops = uiState.selectedRouteStops
                        val activeStop = activeStops.firstOrNull { it.name == uiState.selectedRouteDepartureStopName }
                            ?: activeStops.firstOrNull()
                        onOpenLineOnBoard(
                            BoardLineLaunchRequest(
                                lineNumber = activeRoute.shortName,
                                boardStopName = activeStop?.name,
                                boardStopIds = activeStop?.let { listOf(it.stopId, it.stopCode) }.orEmpty(),
                                targetDestinationName = activeStops.lastOrNull()?.name,
                                directionId = dir?.takeIf { !it.isSyntheticReverse }?.directionId
                            )
                        )
                    },
                    onClose = onClearSelectedRoute
                )
            }
        }

        if (uiState.filteredBusRoutes.isEmpty()) {
            item(key = "empty_routes") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Text(
                        text = tr(
                            "Žádná autobusová linka TITSA neodpovídá dotazu „${uiState.routeSearchQuery}“.",
                            "No TITSA bus line matches \"${uiState.routeSearchQuery}\"."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.filteredBusRoutes,
                key = { it.routeId }
            ) { route ->
                val isSelected = route.routeId == uiState.selectedRouteId
                val normalizedKey = TitsaBusLineFilter.normalizeLineKey(route.shortName)
                val isFavorite = normalizedKey in uiState.favoriteLines || route.shortName in uiState.favoriteLines
                BusRouteSummaryCard(
                    route = route,
                    isSelected = isSelected,
                    isFavorite = isFavorite,
                    onClick = { onSelectRoute(route.routeId) },
                    onLongClick = { onLongPressRoute(route) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BusRouteSummaryCard(
    route: BusRouteSummary,
    isSelected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        color = if (isSelected) colors.accentAmberContainer else colors.boardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.accentAmber else colors.boardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LineNumberBadge(
                lineNumber = route.shortName,
                colorHex = route.colorHex
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.longName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) colors.accentAmber else colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = if (isSelected) {
                        tr("Zobrazen diagram trasy výše", "Route diagram shown above")
                    } else if (route.fromGtfs) {
                        tr(
                            "Klepnutím zobrazíte trasu · dlouhý stisk: oblíbené",
                            "Tap for route · long-press: favorite"
                        )
                    } else {
                        tr(
                            "Klepnutím zobrazíte schéma · dlouhý stisk: oblíbené",
                            "Tap for schematic · long-press: favorite"
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = tr("Oblíbená linka", "Favorite line"),
                    tint = colors.accentAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DiagramPlaceSearchRow(
    place: PlannerPlace,
    weather: StationWeatherInfo?,
    onClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = colors.boardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Place,
                contentDescription = null,
                tint = colors.accentAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = localizeTransportText(place.subtitle, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            if (weather != null) {
                StationWeatherBadge(weather = weather, compact = true)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RouteDiagramCard(
    route: BusRouteSummary,
    allStops: List<RouteDiagramStop>,
    stops: List<RouteDiagramStop>,
    directions: List<RouteDirectionOption>,
    selectedDirectionIndex: Int,
    totalStopsCount: Int,
    transferStopsCount: Int,
    isLoading: Boolean,
    onlyTransferStops: Boolean,
    hasGtfsData: Boolean,
    departureStopName: String?,
    departures: List<LegDepartureTime>,
    isLoadingDepartures: Boolean,
    resolveTransferWeather: (String, Double?, Double?) -> StationWeatherInfo?,
    onSelectDirection: (Int) -> Unit,
    onReverseDirection: () -> Unit,
    onSelectStopForDepartures: (RouteDiagramStop) -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenLineOnBoard: () -> Unit,
    onClose: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    val lineColor = Color(route.colorHex)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, colors.accentAmber.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LineNumberBadge(
                    lineNumber = route.shortName,
                    colorHex = route.colorHex,
                    large = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = route.longName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    if (totalStopsCount > 0) {
                        Text(
                            text = tr(
                                "$totalStopsCount zastávek · $transferStopsCount přestupních bodů (T)",
                                "$totalStopsCount stops · $transferStopsCount transfer hubs (T)"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber,
                            softWrap = true
                        )
                    }
                }
                IconButton(onClick = onOpenFullscreen) {
                    Icon(
                        imageVector = Icons.Outlined.Fullscreen,
                        contentDescription = tr("Diagram linky na celou obrazovku", "Fullscreen line diagram"),
                        tint = colors.accentAmber
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = tr("Zavřít detail linky", "Close line detail"),
                        tint = colors.textSecondary
                    )
                }
            }

            if (directions.size > 1) {
                RouteDirectionChips(
                    directions = directions,
                    selectedIndex = selectedDirectionIndex,
                    onSelectDirection = onSelectDirection,
                    onReverseDirection = onReverseDirection
                )
            }

            if (!isLoading && allStops.isNotEmpty() &&
                (isLoadingDepartures || departures.isNotEmpty())
            ) {
                RouteDeparturesStripCard(
                    stopName = departureStopName ?: allStops.first().name,
                    destinationName = allStops.lastOrNull()?.name,
                    departures = departures,
                    isLoading = isLoadingDepartures,
                    onReverseDirection = if (directions.size > 1) onReverseDirection else null
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenLineOnBoard,
                    border = BorderStroke(1.dp, colors.accentAmber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentAmber)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DepartureBoard,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Odjezdy linky ${route.shortName}", "Line ${route.shortName} departures"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (allStops.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onOpenFullscreen,
                        border = BorderStroke(1.dp, colors.boardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Diagram na celou obrazovku", "Fullscreen diagram"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (totalStopsCount > 0) {
                    FilterChip(
                        selected = onlyTransferStops,
                        onClick = onToggleOnlyTransferStops,
                        leadingIcon = { TransferBadgeIcon(size = 18.dp) },
                        label = {
                            Text(
                                text = tr(
                                    "Jen přestupní body (T) ($transferStopsCount)",
                                    "Transfer hubs (T) only ($transferStopsCount)"
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.boardSurfaceElevated,
                            labelColor = colors.textSecondary,
                            selectedContainerColor = colors.accentAmberContainer,
                            selectedLabelColor = colors.accentAmber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = onlyTransferStops,
                            borderColor = colors.boardBorder,
                            selectedBorderColor = colors.accentAmber
                        )
                    )
                }
            }

            HorizontalDivider(color = colors.boardDivider)

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentAmber,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = tr("Načítám trasu a přestupní body…", "Loading route & transfer hubs…"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                allStops.isEmpty() -> {
                    Text(
                        text = if (!hasGtfsData) {
                            tr(
                                "Pro detailní mapu všech zastávek této linky stáhněte offline GTFS databázi v Nastavení.",
                                "Download the offline GTFS database in Settings for a complete map of all stops on this line."
                            )
                        } else {
                            tr(
                                "Pro tuto linku nejsou v GTFS k dispozici žádné zastávky.",
                                "No stops available for this line in GTFS."
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                else -> {
                    val legForPreview = remember(route, allStops) {
                        listOf(
                            JourneyLeg(
                                routeId = route.routeId,
                                lineNumber = route.shortName,
                                routeLongName = route.longName,
                                colorHex = route.colorHex,
                                boardStopName = allStops.first().name,
                                alightStopName = allStops.last().name,
                                stops = allStops
                            )
                        )
                    }
                    SelectedRouteMapCanvas(
                        legs = legForPreview,
                        isFullscreen = false,
                        onToggleFullscreen = onOpenFullscreen
                    )

                    if (stops.isEmpty()) {
                        Text(
                            text = tr(
                                "Pro zvolený filtr (jen body (T)) nejsou na této trase žádné zastávky.",
                                "No stops match the selected filter (transfer hubs (T) only)."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            stops.forEachIndexed { index, stop ->
                                val stopWeather = if (stop.isTransferHub) {
                                    resolveTransferWeather(stop.name, stop.lat, stop.lon)
                                } else {
                                    null
                                }
                                SchematicRouteStopRow(
                                    stop = stop,
                                    weather = stopWeather,
                                    isFirst = index == 0,
                                    isLast = index == stops.lastIndex,
                                    isSelectedDepartureStop = stop.name == departureStopName,
                                    lineColor = lineColor,
                                    onClick = { onSelectStopForDepartures(stop) }
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = onClose,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(text = tr("Skrýt trasu", "Hide route"), color = colors.accentAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteDirectionChips(
    directions: List<RouteDirectionOption>,
    selectedIndex: Int,
    onSelectDirection: (Int) -> Unit,
    onReverseDirection: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = false,
            onClick = onReverseDirection,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = colors.accentAmber,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = tr("Obrátit", "Reverse"),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentAmber,
                    maxLines = 1
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = colors.accentAmberContainer,
                labelColor = colors.accentAmber
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = false,
                borderColor = colors.accentAmber
            )
        )
        directions.forEachIndexed { idx, dir ->
            val selected = idx == selectedIndex
            FilterChip(
                selected = selected,
                onClick = { onSelectDirection(idx) },
                label = {
                    Text(
                        text = dir.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.boardSurfaceElevated,
                    labelColor = colors.textSecondary,
                    selectedContainerColor = colors.accentAmberContainer,
                    selectedLabelColor = colors.accentAmber
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = colors.boardBorder,
                    selectedBorderColor = colors.accentAmber
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RouteDeparturesStripCard(
    stopName: String,
    destinationName: String?,
    departures: List<LegDepartureTime>,
    isLoading: Boolean,
    onReverseDirection: (() -> Unit)? = null
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.accentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (!destinationName.isNullOrBlank()) {
                            tr("Odjezdy z $stopName → $destinationName", "From $stopName → $destinationName")
                        } else {
                            tr("Odjezdy ze zastávky $stopName", "Departures from $stopName")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        softWrap = true
                    )
                }
                if (onReverseDirection != null) {
                    TextButton(
                        onClick = onReverseDirection,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            tint = colors.accentAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = tr("Obrátit", "Reverse"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                }
            }

            if (isLoading) {
                Text(
                    text = tr("Načítám časy odjezdů…", "Loading departure times…"),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            } else if (departures.isEmpty()) {
                Text(
                    text = tr("Žádné odjezdy nenalezeny.", "No departures found."),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    departures.forEachIndexed { idx, item ->
                        val label = if (!item.dayNote.isNullOrBlank()) {
                            "${localizeTransportText(item.dayNote, LocalAppLanguage.current)} ${item.departureTimeText}"
                        } else {
                            item.departureTimeText
                        }
                        Surface(
                            color = if (idx == 0) colors.accentAmberContainer else colors.boardSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (idx == 0) colors.accentAmber else colors.boardBorder)
                        ) {
                            Text(
                                text = label,
                                style = BoardMonoStyles.platformNumber,
                                color = if (idx == 0) colors.accentAmber else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = tr(
                        "Klepnutím na libovolnou zastávku v trase zobrazíte její odjezdy.",
                        "Tap any stop along the route to view departures from that stop."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun SelectedRouteFullscreenDialog(
    route: BusRouteSummary,
    allStops: List<RouteDiagramStop>,
    visibleStops: List<RouteDiagramStop>,
    directions: List<RouteDirectionOption>,
    selectedDirectionIndex: Int,
    isLoading: Boolean,
    onlyTransferStops: Boolean,
    hasGtfsData: Boolean,
    departureStopName: String?,
    departures: List<LegDepartureTime>,
    isLoadingDepartures: Boolean,
    resolveTransferWeather: (String, Double?, Double?) -> StationWeatherInfo?,
    onSelectDirection: (Int) -> Unit,
    onReverseDirection: () -> Unit,
    onSelectStopForDepartures: (RouteDiagramStop) -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    onOpenLineOnBoard: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    var showMapMode by rememberSaveable { mutableStateOf(true) }
    var selectedStop by remember(route.routeId, selectedDirectionIndex) {
        mutableStateOf<RouteDiagramStop?>(null)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.boardBackground)
                .systemBarsPadding(),
            color = colors.boardBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.boardSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LineNumberBadge(
                        lineNumber = route.shortName,
                        colorHex = route.colorHex,
                        large = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = route.longName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            softWrap = true,
                            maxLines = 2
                        )
                        if (allStops.isNotEmpty()) {
                            Text(
                                text = tr(
                                    "${allStops.size} zastávek · ${allStops.count { it.isTransferHub }} bodů (T)",
                                    "${allStops.size} stops · ${allStops.count { it.isTransferHub }} hubs (T)"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentAmber
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenLineOnBoard,
                        border = BorderStroke(1.dp, colors.accentAmber),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tr("Odjezdy", "Departures"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.FullscreenExit,
                            contentDescription = tr("Ukončit celou obrazovku", "Exit fullscreen"),
                            tint = colors.accentAmber
                        )
                    }
                }
                HorizontalDivider(color = colors.boardDivider)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.boardSurface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showMapMode,
                            onClick = { showMapMode = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(tr("Mapa linky", "Line map"), style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.boardSurfaceElevated,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = colors.accentAmberContainer,
                                selectedLabelColor = colors.accentAmber
                            )
                        )
                        FilterChip(
                            selected = !showMapMode,
                            onClick = { showMapMode = false },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(tr("Seznam zastávek", "Stops list"), style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.boardSurfaceElevated,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = colors.accentAmberContainer,
                                selectedLabelColor = colors.accentAmber
                            )
                        )
                        if (!showMapMode && allStops.isNotEmpty()) {
                            FilterChip(
                                selected = onlyTransferStops,
                                onClick = onToggleOnlyTransferStops,
                                leadingIcon = { TransferBadgeIcon(size = 16.dp) },
                                label = {
                                    Text(
                                        text = tr("Jen (T)", "(T) only"),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.boardSurfaceElevated,
                                    labelColor = colors.textSecondary,
                                    selectedContainerColor = colors.accentAmberContainer,
                                    selectedLabelColor = colors.accentAmber
                                )
                            )
                        }
                    }

                    if (directions.size > 1) {
                        RouteDirectionChips(
                            directions = directions,
                            selectedIndex = selectedDirectionIndex,
                            onSelectDirection = onSelectDirection,
                            onReverseDirection = onReverseDirection
                        )
                    }
                    if (!isLoading && allStops.isNotEmpty() &&
                        (isLoadingDepartures || departures.isNotEmpty())
                    ) {
                        RouteDeparturesStripCard(
                            stopName = departureStopName ?: allStops.first().name,
                            destinationName = allStops.lastOrNull()?.name,
                            departures = departures,
                            isLoading = isLoadingDepartures,
                            onReverseDirection = null
                        )
                    }
                }
                HorizontalDivider(color = colors.boardDivider)

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colors.accentAmber)
                        }
                    }

                    allStops.isEmpty() -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (!hasGtfsData) {
                                    tr(
                                        "Pro kompletní zastávky stáhněte GTFS databázi v Nastavení.",
                                        "Download the GTFS database in Settings for complete stops."
                                    )
                                } else {
                                    tr(
                                        "Pro tuto linku nejsou k dispozici žádné zastávky.",
                                        "No stops available for this line."
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    showMapMode -> {
                        val legs = remember(route, allStops) {
                            listOf(
                                JourneyLeg(
                                    routeId = route.routeId,
                                    lineNumber = route.shortName,
                                    routeLongName = route.longName,
                                    colorHex = route.colorHex,
                                    boardStopName = allStops.first().name,
                                    alightStopName = allStops.last().name,
                                    stops = allStops
                                )
                            )
                        }
                        SelectedRouteMapCanvas(
                            legs = legs,
                            selectedStopId = selectedStop?.stopId,
                            onSelectStop = {
                                selectedStop = it
                                onSelectStopForDepartures(it)
                            },
                            isFullscreen = true,
                            onToggleFullscreen = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        val inspected = selectedStop ?: allStops.firstOrNull()
                        if (inspected != null) {
                            HorizontalDivider(color = colors.boardDivider)
                            val inspectedWeather = if (inspected.isTransferHub) {
                                resolveTransferWeather(inspected.name, inspected.lat, inspected.lon)
                            } else {
                                null
                            }
                            InspectedStopFooterBar(
                                stop = inspected,
                                weather = inspectedWeather
                            )
                        }
                    }

                    else -> {
                        val lineColor = Color(route.colorHex)
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            items(
                                items = visibleStops,
                                key = { "${it.stopId}_${it.sequence}" }
                            ) { stop ->
                                val idx = visibleStops.indexOf(stop)
                                val stopWeather = if (stop.isTransferHub) {
                                    resolveTransferWeather(stop.name, stop.lat, stop.lon)
                                } else {
                                    null
                                }
                                SchematicRouteStopRow(
                                    stop = stop,
                                    weather = stopWeather,
                                    isFirst = idx == 0,
                                    isLast = idx == visibleStops.lastIndex,
                                    isSelectedDepartureStop = stop.name == departureStopName,
                                    lineColor = lineColor,
                                    onClick = { onSelectStopForDepartures(stop) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun InspectedStopFooterBar(
    stop: RouteDiagramStop,
    weather: StationWeatherInfo? = null
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.boardSurface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (stop.isTransferHub) {
            TransferBadgeIcon(size = 24.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colors.accentAmber)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stop.name,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            Text(
                text = tr(
                    "Pořadí ${stop.sequence} · TITSA ${stop.stopCode}",
                    "Stop #${stop.sequence} · TITSA ${stop.stopCode}"
                ) + (stop.platformCode?.let { tr(" · Dársena $it", " · Bay $it") } ?: ""),
                style = BoardMonoStyles.platformNumber,
                color = colors.textSecondary
            )
        }
        if (weather != null) {
            StationWeatherBadge(weather = weather, compact = true)
        }
    }
}

@Composable
private fun SchematicRouteStopRow(
    stop: RouteDiagramStop,
    weather: StationWeatherInfo? = null,
    isFirst: Boolean,
    isLast: Boolean,
    isSelectedDepartureStop: Boolean = false,
    lineColor: Color,
    onClick: () -> Unit = {}
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isSelectedDepartureStop) colors.accentAmberContainer.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(34.dp)) {
                val centerX = size.width / 2f
                val dotY = 14.dp.toPx()
                val railColor = lineColor.copy(alpha = 0.8f)

                if (!isFirst) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, dotY),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, dotY),
                        end = Offset(centerX, size.height),
                        strokeWidth = 3.dp.toPx()
                    )
                }

                if (stop.isTransferHub) {
                    drawCircle(
                        color = colors.accentAmber.copy(alpha = 0.25f),
                        radius = 12.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = colors.accentAmber,
                        radius = 8.5.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = colors.boardBackground,
                        radius = 8.5.dp.toPx(),
                        center = Offset(centerX, dotY),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = colors.boardSurface,
                        radius = 4.5.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(centerX, dotY),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp, bottom = if (isLast) 2.dp else 12.dp)
        ) {
            if (stop.isTransferHub) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransferBadgeIcon(size = 18.dp)
                    Text(
                        text = tr("PŘESTUPNÍ BOD", "TRANSFER HUB"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentAmber
                    )
                    if (weather != null) {
                        StationWeatherBadge(weather = weather, compact = true)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            Text(
                text = stop.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (stop.isTransferHub) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (stop.isTransferHub) colors.textPrimary else colors.textPrimary.copy(alpha = 0.88f),
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            val meta = tr("Zastávka ${stop.stopCode}", "Stop ${stop.stopCode}") +
                (stop.platformCode?.let { tr(" · Dársena $it", " · Bay $it") } ?: "")
            Text(
                text = meta,
                style = BoardMonoStyles.platformNumber,
                color = colors.textMuted
            )
        }
    }
}

@Composable
internal fun TransferBadgeIcon(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.accentAmber)
            .border(1.dp, colors.boardBackground, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "T",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.boardBackground,
            maxLines = 1,
            softWrap = false
        )
    }
}
