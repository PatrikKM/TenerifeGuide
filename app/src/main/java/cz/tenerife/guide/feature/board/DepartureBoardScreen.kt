package cz.tenerife.guide.feature.board

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.ui.components.BoardEmptyView
import cz.tenerife.guide.core.ui.components.BoardErrorView
import cz.tenerife.guide.core.ui.components.BoardLoadingView
import cz.tenerife.guide.core.ui.components.DemoModeBanner
import cz.tenerife.guide.core.ui.components.FullscreenSearchDialog
import cz.tenerife.guide.core.ui.components.LineContextMenuDialog
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.components.SearchTriggerField
import cz.tenerife.guide.core.ui.components.StationContextMenuDialog
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.components.resolveWeatherForStation
import cz.tenerife.guide.core.ui.components.stationConfigToPlannerPlace
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.board.components.AddStationDialog
import cz.tenerife.guide.feature.board.components.BoardTopBar
import cz.tenerife.guide.feature.board.components.DepartureRowCard
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun DepartureBoardRouteScreen(
    navigationBridge: TransitNavigationBridge,
    onDepartureClick: (stationId: String, departureId: String) -> Unit,
    onOpenLineDetail: (lineNumber: String) -> Unit = {},
    onOpenTripPlanner: () -> Unit = {},
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onReturnFromExternalSearch: () -> Unit = onBackClick,
    onClearExternalSearchReturn: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    viewModel: DepartureBoardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chromeState by viewModel.chromeState.collectAsStateWithLifecycle()
    val stopSearchResults by viewModel.stopSearchResults.collectAsStateWithLifecycle()
    val globalSearchState by viewModel.globalSearchState.collectAsStateWithLifecycle()
    val pendingLineFilter by navigationBridge.pendingBoardLineFilter.collectAsStateWithLifecycle()
    val pendingLineRequest by navigationBridge.pendingBoardLineRequest.collectAsStateWithLifecycle()
    val pendingStationId by navigationBridge.pendingBoardStationId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddStationDialog by remember { mutableStateOf(false) }
    var isSearchFullscreen by rememberSaveable { mutableStateOf(false) }
    var searchAutoFocus by remember { mutableStateOf(true) }
    var openedFromExternalSearch by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pendingLineFilter) {
        val line = pendingLineFilter
        if (!line.isNullOrBlank()) {
            viewModel.onApplyExternalLineFilter(line)
            navigationBridge.clearPendingBoardLineFilter()
            openedFromExternalSearch = true
            searchAutoFocus = false
            isSearchFullscreen = true
        }
    }

    LaunchedEffect(pendingLineRequest) {
        val req = pendingLineRequest
        if (req != null) {
            viewModel.onOpenLineDeparturesWithContext(req)
            navigationBridge.clearPendingBoardLineRequest()
            openedFromExternalSearch = true
            searchAutoFocus = false
            isSearchFullscreen = true
        }
    }

    LaunchedEffect(pendingStationId) {
        val stId = pendingStationId
        if (!stId.isNullOrBlank()) {
            viewModel.onSelectStation(stId)
            navigationBridge.clearPendingBoardStationId()
        }
    }

    LaunchedEffect(
        lifecycleOwner,
        chromeState.selectedStation.id,
        chromeState.liveRefreshInterval
    ) {
        val intervalSeconds = chromeState.liveRefreshInterval.seconds
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (intervalSeconds == null) {
                viewModel.onRefreshLive()
            } else {
                while (true) {
                    viewModel.onRefreshLive()
                    delay(intervalSeconds * 1_000L)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.syncErrorEvents.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = localizeTransportText(message, language),
                actionLabel = tr(language, "Opakovat", "Retry"),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onSyncGtfs()
            } else {
                viewModel.onDismissSyncError()
            }
        }
    }

    DepartureBoardScreen(
        uiState = uiState,
        chromeState = chromeState,
        globalSearchState = globalSearchState,
        snackbarHostState = snackbarHostState,
        onSelectStation = viewModel::onSelectStation,
        onAddStationClick = { showAddStationDialog = true },
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onInsertIntoSearch = viewModel::onInsertIntoSearch,
        onClearSearch = viewModel::onClearSearch,
        onToggleFavoritesFilter = viewModel::onToggleFavoritesOnlyFilter,
        onDisableFavoritesFilter = viewModel::onDisableFavoritesFilter,
        onToggleFavoriteLine = viewModel::onToggleFavoriteLine,
        onToggleFavoriteStation = viewModel::onToggleFavoriteStation,
        onRefreshLiveClick = viewModel::onRefreshLive,
        onDownloadGtfsClick = viewModel::onSyncGtfs,
        onToggleHighContrast = viewModel::onToggleHighContrast,
        onPreviewSimulationClick = viewModel::onEnableSimulationPreview,
        onDepartureClick = { departureId ->
            onDepartureClick(chromeState.selectedStation.id, departureId)
        },
        onSelectGlobalStationMatch = viewModel::onSelectGlobalStationMatch,
        onOpenGlobalLineDepartures = viewModel::onOpenGlobalLineDepartures,
        onSelectDirectionFilter = viewModel::onSelectDirectionFilter,
        onReverseActiveDirection = viewModel::onReverseActiveDirection,
        onOpenLineDetail = onOpenLineDetail,
        onPlanFromPlace = { place ->
            navigationBridge.requestPlannerOrigin(place)
            onOpenTripPlanner()
        },
        onPlanToPlace = { place ->
            navigationBridge.requestPlannerDestination(place)
            onOpenTripPlanner()
        },
        favoriteCount = favoriteCount,
        language = language,
        onToggleLanguage = onToggleLanguage,
        demoModeEnabled = demoModeEnabled,
        onToggleDemoMode = onToggleDemoMode,
        onOpenFavorites = onOpenFavorites,
        onOpenHelp = onOpenHelp,
        onBackClick = onBackClick,
        onReturnFromExternalSearch = onReturnFromExternalSearch,
        onClearExternalSearchReturn = onClearExternalSearchReturn,
        isSearchFullscreen = isSearchFullscreen,
        searchAutoFocus = searchAutoFocus,
        openedFromExternalSearch = openedFromExternalSearch,
        onOpenSearchFullscreen = { autoFocus, fromExternal ->
            searchAutoFocus = autoFocus
            openedFromExternalSearch = fromExternal
            isSearchFullscreen = true
        },
        onCloseSearchFullscreen = {
            isSearchFullscreen = false
            openedFromExternalSearch = false
        },
        onRequestExit = onRequestExit
    )

    if (showAddStationDialog) {
        AddStationDialog(
            hasGtfsData = chromeState.gtfsLastUpdatedFormatted != null,
            searchResults = stopSearchResults,
            onSearchQueryChange = viewModel::onSearchStopsForAdd,
            onSelectStopGroup = { group ->
                viewModel.onAddCustomStation(group)
                showAddStationDialog = false
            },
            onDismiss = {
                viewModel.onClearStopSearch()
                showAddStationDialog = false
            }
        )
    }
}

private data class StationContextTarget(
    val stationId: String,
    val name: String,
    val subtitle: String?,
    val weather: StationWeatherInfo?,
    val isSelectableStation: Boolean,
    val plannerPlace: PlannerPlace
)

private data class LineContextTarget(
    val lineNumber: String,
    val longName: String?
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DepartureBoardScreen(
    uiState: DepartureBoardUiState,
    chromeState: BoardChromeState,
    globalSearchState: GlobalBoardSearchState = GlobalBoardSearchState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectStation: (String) -> Unit,
    onAddStationClick: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onInsertIntoSearch: (String) -> Unit = onSearchQueryChange,
    onClearSearch: () -> Unit,
    onToggleFavoritesFilter: () -> Unit = {},
    onDisableFavoritesFilter: () -> Unit = {},
    onToggleFavoriteLine: (String) -> Unit = {},
    onToggleFavoriteStation: (String) -> Unit = {},
    onRefreshLiveClick: () -> Unit,
    onDownloadGtfsClick: () -> Unit,
    onToggleHighContrast: () -> Unit = {},
    onPreviewSimulationClick: () -> Unit,
    onDepartureClick: (String) -> Unit,
    onSelectGlobalStationMatch: (GlobalStationMatch) -> Unit = {},
    onOpenGlobalLineDepartures: (String) -> Unit = {},
    onSelectDirectionFilter: (String?) -> Unit = {},
    onReverseActiveDirection: () -> Unit = {},
    onOpenLineDetail: (String) -> Unit = {},
    onPlanFromPlace: (PlannerPlace) -> Unit = {},
    onPlanToPlace: (PlannerPlace) -> Unit = {},
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onReturnFromExternalSearch: () -> Unit = onBackClick,
    onClearExternalSearchReturn: () -> Unit = {},
    isSearchFullscreen: Boolean = false,
    searchAutoFocus: Boolean = true,
    openedFromExternalSearch: Boolean = false,
    onOpenSearchFullscreen: (autoFocus: Boolean, fromExternal: Boolean) -> Unit = { _, _ -> },
    onCloseSearchFullscreen: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var showDirectoryList by rememberSaveable { mutableStateOf(false) }
    var lineContextTarget by remember { mutableStateOf<LineContextTarget?>(null) }
    var stationContextTarget by remember { mutableStateOf<StationContextTarget?>(null) }

    fun dismissSearchFullscreen() {
        val shouldReturnExternal = openedFromExternalSearch
        onCloseSearchFullscreen()
        onClearSearch()
        if (shouldReturnExternal) {
            onReturnFromExternalSearch()
        }
    }

    BackHandler(enabled = !isSearchFullscreen && (showDirectoryList || chromeState.searchQuery.isNotEmpty())) {
        if (showDirectoryList) {
            showDirectoryList = false
        } else {
            onClearSearch()
        }
    }

    val hasActiveGlobalQuery = chromeState.searchQuery.trim().length >= 2
    val otherStationMatches = remember(globalSearchState.matchingStations, chromeState.selectedStation.id) {
        globalSearchState.matchingStations.filter { it.existingStationId != chromeState.selectedStation.id }
    }
    val hasIndependentMatches = hasActiveGlobalQuery &&
        (globalSearchState.matchingRoutes.isNotEmpty() || globalSearchState.matchingStations.isNotEmpty())

    fun showPlainListTapHint() {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = tr(
                    language,
                    "Pro přechod vložte položku do vyhledávání nebo na ní dlouze podržte prst.",
                    "To jump there, enter the item in Search above or long-press the row."
                ),
                duration = SnackbarDuration.Short
            )
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.boardBackground),
        containerColor = colors.boardBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.boardSurfaceElevated,
                    contentColor = colors.textPrimary,
                    actionColor = colors.accentAmber
                )
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .background(colors.boardSurface)
                    .statusBarsPadding()
            ) {
                BoardTopBar(
                    chromeState = chromeState,
                    onSelectStation = onSelectStation,
                    onAddStationClick = onAddStationClick,
                    onRefreshLiveClick = onRefreshLiveClick,
                    onSyncGtfsClick = onDownloadGtfsClick,
                    onToggleHighContrast = onToggleHighContrast,
                    favoriteCount = favoriteCount,
                    language = language,
                    onToggleLanguage = onToggleLanguage,
                    onOpenFavorites = onOpenFavorites,
                    onOpenHelp = onOpenHelp,
                    onBackClick = {
                        when {
                            showDirectoryList -> showDirectoryList = false
                            chromeState.searchQuery.isNotEmpty() -> onClearSearch()
                            else -> onBackClick()
                        }
                    },
                    onRequestExit = onRequestExit,
                    onToggleFavoriteStation = onToggleFavoriteStation,
                    onInsertStationIntoSearch = { station ->
                        onInsertIntoSearch(station.stationName)
                        onOpenSearchFullscreen(false, false)
                    },
                    onPlanFromStation = { station -> onPlanFromPlace(stationConfigToPlannerPlace(station)) },
                    onPlanToStation = { station -> onPlanToPlace(stationConfigToPlannerPlace(station)) }
                )
                HorizontalDivider(color = colors.boardDivider)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (demoModeEnabled || chromeState.dataSourceMode == DataSourceMode.SIMULATION ||
                chromeState.gtfsLastUpdatedFormatted == null
            ) {
                DemoModeBanner(
                    demoModeEnabled = demoModeEnabled,
                    onToggleDemoMode = onToggleDemoMode,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            SearchTriggerField(
                value = chromeState.searchQuery,
                placeholder = tr(
                    "Hledat jakoukoli linku (např. 110) nebo zastávku na Tenerife…",
                    "Search any bus line (e.g. 110) or Tenerife stop…"
                ),
                onClick = { onOpenSearchFullscreen(true, false) },
                onClear = onClearSearch,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val favCount = chromeState.favoriteLines.size + chromeState.favoriteStationIds.size
                FilterChip(
                    selected = chromeState.onlyFavoritesFilter,
                    onClick = onToggleFavoritesFilter,
                    label = {
                        Text(
                            text = if (favCount > 0) {
                                tr("Jen oblíbené ($favCount)", "Favorites only ($favCount)")
                            } else {
                                tr("Jen oblíbené", "Favorites only")
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (chromeState.onlyFavoritesFilter) {
                                Icons.Filled.Star
                            } else {
                                Icons.Outlined.StarOutline
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.boardSurface,
                        labelColor = colors.textSecondary,
                        iconColor = colors.textSecondary,
                        selectedContainerColor = colors.accentAmberContainer,
                        selectedLabelColor = colors.accentAmber,
                        selectedLeadingIconColor = colors.accentAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = chromeState.onlyFavoritesFilter,
                        borderColor = colors.boardBorder,
                        selectedBorderColor = colors.accentAmber
                    )
                )

                FilterChip(
                    selected = showDirectoryList,
                    onClick = { showDirectoryList = !showDirectoryList },
                    label = {
                        Text(
                            text = tr("Stanice a oblíbené", "Stations & Favorites"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.boardSurface,
                        labelColor = colors.textSecondary,
                        iconColor = colors.textSecondary,
                        selectedContainerColor = colors.accentAmberContainer,
                        selectedLabelColor = colors.accentAmber,
                        selectedLeadingIconColor = colors.accentAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = showDirectoryList,
                        borderColor = colors.boardBorder,
                        selectedBorderColor = colors.accentAmber
                    )
                )
            }

            if (showDirectoryList) {
                PlainFavoritesAndStationsList(
                    chromeState = chromeState,
                    onShortTapHint = ::showPlainListTapHint,
                    onLongPressStation = { target -> stationContextTarget = target },
                    onLongPressLine = { line ->
                        lineContextTarget = LineContextTarget(
                            lineNumber = line,
                            longName = TitsaIslandNetworkData.fallbackBusRoutes
                                .firstOrNull {
                                    TitsaBusLineFilter.normalizeLineKey(it.shortName) ==
                                        TitsaBusLineFilter.normalizeLineKey(line)
                                }?.longName
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                BoardColumnsHeader(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (uiState) {
                        is DepartureBoardUiState.Loading -> {
                            BoardLoadingView()
                        }

                        is DepartureBoardUiState.Empty -> {
                            when {
                                hasIndependentMatches -> {
                                    IndependentGlobalSearchList(
                                        activeStationName = chromeState.selectedStation.stationName,
                                        matchingRoutes = globalSearchState.matchingRoutes,
                                        matchingStations = globalSearchState.matchingStations,
                                        favoriteLines = chromeState.favoriteLines,
                                        favoriteStationIds = chromeState.favoriteStationIds,
                                        onOpenLineDepartures = onOpenGlobalLineDepartures,
                                        onOpenLineDetail = onOpenLineDetail,
                                        onSelectStationMatch = onSelectGlobalStationMatch,
                                        onLongPressLine = { route ->
                                            lineContextTarget = LineContextTarget(
                                                lineNumber = route.lineNumber,
                                                longName = route.routeLongName
                                            )
                                        },
                                        onLongPressStation = { station ->
                                            val stationId = station.existingStationId ?: station.id
                                            val existing = station.existingStationId?.let { id ->
                                                chromeState.stations.firstOrNull { it.id == id }
                                            }
                                            stationContextTarget = StationContextTarget(
                                                stationId = stationId,
                                                name = station.name,
                                                subtitle = station.subtitle,
                                                weather = existing?.let {
                                                    resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                                },
                                                isSelectableStation = existing != null,
                                                plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                                    ?: PlannerPlace(
                                                        id = stationId,
                                                        name = station.name,
                                                        subtitle = station.subtitle,
                                                        stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                                    )
                                            )
                                        }
                                    )
                                }
                                hasActiveGlobalQuery -> {
                                    BoardEmptyView(
                                        title = tr(
                                            "Žádný odpovídající spoj ani zastávka",
                                            "No matching trip or stop"
                                        ),
                                        message = tr(
                                            "Pro dotaz „${chromeState.searchQuery}“ nebyla na Tenerife nalezena žádná linka ani zastávka.",
                                            "No bus line or stop matching \"${chromeState.searchQuery}\" was found on Tenerife."
                                        ),
                                        actionLabel = tr("Zrušit hledání", "Clear search"),
                                        onActionClick = onClearSearch
                                    )
                                }
                                uiState.isMissingGtfsData -> {
                                    MissingGtfsPromptView(
                                        stationName = uiState.stationName,
                                        description = localizeTransportText(uiState.reason, language),
                                        isDownloading = chromeState.isRefreshing,
                                        onDownloadGtfsClick = onDownloadGtfsClick,
                                        onPreviewSimulationClick = onPreviewSimulationClick
                                    )
                                }
                                else -> {
                                    BoardEmptyView(
                                        title = tr("Žádné naplánované odjezdy", "No scheduled departures"),
                                        message = localizeTransportText(uiState.reason, language),
                                        actionLabel = tr("Obnovit data", "Refresh data"),
                                        onActionClick = onRefreshLiveClick
                                    )
                                }
                            }
                        }

                        is DepartureBoardUiState.Error -> {
                            BoardErrorView(
                                message = uiState.message,
                                onRetry = onRefreshLiveClick
                            )
                        }

                        is DepartureBoardUiState.Success -> {
                            when {
                                uiState.isFavoritesFilterEmpty -> {
                                    BoardEmptyView(
                                        title = tr(
                                            "Žádná oblíbená linka na této stanici",
                                            "No favorite lines at this station"
                                        ),
                                        message = tr(
                                            "Dlouhým podržením přidejte linku nebo stanici do oblíbených.",
                                            "Long-press any line or station to add it to favorites."
                                        ),
                                        actionLabel = tr(
                                            "Vypnout filtr oblíbených",
                                            "Disable favorites filter"
                                        ),
                                        onActionClick = onDisableFavoritesFilter
                                    )
                                }
                                uiState.isFilteredEmpty && hasIndependentMatches -> {
                                    IndependentGlobalSearchList(
                                        activeStationName = chromeState.selectedStation.stationName,
                                        matchingRoutes = globalSearchState.matchingRoutes,
                                        matchingStations = globalSearchState.matchingStations,
                                        favoriteLines = chromeState.favoriteLines,
                                        favoriteStationIds = chromeState.favoriteStationIds,
                                        onOpenLineDepartures = onOpenGlobalLineDepartures,
                                        onOpenLineDetail = onOpenLineDetail,
                                        onSelectStationMatch = onSelectGlobalStationMatch,
                                        onLongPressLine = { route ->
                                            lineContextTarget = LineContextTarget(
                                                lineNumber = route.lineNumber,
                                                longName = route.routeLongName
                                            )
                                        },
                                        onLongPressStation = { station ->
                                            val stationId = station.existingStationId ?: station.id
                                            val existing = station.existingStationId?.let { id ->
                                                chromeState.stations.firstOrNull { it.id == id }
                                            }
                                            stationContextTarget = StationContextTarget(
                                                stationId = stationId,
                                                name = station.name,
                                                subtitle = station.subtitle,
                                                weather = existing?.let {
                                                    resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                                },
                                                isSelectableStation = existing != null,
                                                plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                                    ?: PlannerPlace(
                                                        id = stationId,
                                                        name = station.name,
                                                        subtitle = station.subtitle,
                                                        stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                                    )
                                            )
                                        }
                                    )
                                }
                                uiState.isFilteredEmpty -> {
                                    BoardEmptyView(
                                        title = tr("Žádný odpovídající spoj", "No matching connection"),
                                        message = tr(
                                            "Pro dotaz „${chromeState.searchQuery}“ nebyla na této stanici ani v databázi nalezena žádná linka či zastávka.",
                                            "No line or stop matching \"${chromeState.searchQuery}\" was found at this station or in the database."
                                        ),
                                        actionLabel = tr("Zrušit filtr", "Clear filter"),
                                        onActionClick = onClearSearch
                                    )
                                }
                                else -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (uiState.availableDirections.size > 1 || !chromeState.selectedDirectionFilter.isNullOrBlank()) {
                                            DirectionFilterAndReverseBar(
                                                availableDirections = uiState.availableDirections,
                                                selectedDirection = chromeState.selectedDirectionFilter,
                                                canReverse = true,
                                                onSelectDirection = onSelectDirectionFilter,
                                                onReverseDirection = onReverseActiveDirection
                                            )
                                        }
                                        LazyColumn(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = 8.dp,
                                                bottom = 24.dp
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(
                                                items = uiState.filteredDepartures,
                                                key = { it.id }
                                            ) { departure ->
                                                DepartureRowCard(
                                                    departure = departure,
                                                    currentCanaryTime = chromeState.currentCanaryTime,
                                                    onClick = { onDepartureClick(departure.id) },
                                                    onToggleFavorite = { onToggleFavoriteLine(departure.lineNumber) },
                                                    onLongClickLine = {
                                                        lineContextTarget = LineContextTarget(
                                                            lineNumber = departure.lineNumber,
                                                            longName = departure.destination
                                                        )
                                                    }
                                                )
                                            }

                                            if (hasActiveGlobalQuery &&
                                                (otherStationMatches.isNotEmpty() || globalSearchState.matchingRoutes.isNotEmpty())
                                            ) {
                                                item(key = "global_section_divider") {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    HorizontalDivider(color = colors.boardDivider)
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = tr(
                                                            "DALŠÍ SHODY NA CELÉM TENERIFE",
                                                            "MORE MATCHES ACROSS TENERIFE"
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.accentAmber
                                                    )
                                                }
                                                globalSearchItems(
                                                    matchingRoutes = globalSearchState.matchingRoutes,
                                                    matchingStations = otherStationMatches,
                                                    favoriteLines = chromeState.favoriteLines,
                                                    favoriteStationIds = chromeState.favoriteStationIds,
                                                    onOpenLineDepartures = onOpenGlobalLineDepartures,
                                                    onOpenLineDetail = onOpenLineDetail,
                                                    onSelectStationMatch = onSelectGlobalStationMatch,
                                                    onLongPressLine = { route ->
                                                        lineContextTarget = LineContextTarget(
                                                            lineNumber = route.lineNumber,
                                                            longName = route.routeLongName
                                                        )
                                                    },
                                                    onLongPressStation = { station ->
                                                        val stationId = station.existingStationId ?: station.id
                                                        val existing = station.existingStationId?.let { id ->
                                                            chromeState.stations.firstOrNull { it.id == id }
                                                        }
                                                        stationContextTarget = StationContextTarget(
                                                            stationId = stationId,
                                                            name = station.name,
                                                            subtitle = station.subtitle,
                                                            weather = existing?.let {
                                                                resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                                            },
                                                            isSelectableStation = existing != null,
                                                            plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                                                ?: PlannerPlace(
                                                                    id = stationId,
                                                                    name = station.name,
                                                                    subtitle = station.subtitle,
                                                                    stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                                                )
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isSearchFullscreen) {
        FullscreenSearchDialog(
            query = chromeState.searchQuery,
            onQueryChange = onSearchQueryChange,
            onClearQuery = onClearSearch,
            placeholder = tr(
                "Hledat linku (např. 110) nebo zastávku…",
                "Search bus line (e.g. 110) or stop…"
            ),
            subtitle = if (chromeState.searchQuery.isNotBlank()) {
                tr(
                    "Aktivní stanice: ${chromeState.selectedStation.stationName}",
                    "Active station: ${chromeState.selectedStation.stationName}"
                )
            } else {
                null
            },
            autoFocus = searchAutoFocus,
            onBackClick = ::dismissSearchFullscreen
        ) {
            if (chromeState.searchQuery.isBlank()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "search_prompt") {
                        Text(
                            text = tr(
                                "Zadejte číslo linky (např. 110, 050) nebo název zastávky (např. Punta del Hidalgo, Adeje). Výsledky se zobrazí přes celou obrazovku.",
                                "Enter a bus line (e.g. 110, 050) or stop name (e.g. Punta del Hidalgo, Adeje). Results open in distraction-free fullscreen."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    if (chromeState.favoriteLines.isNotEmpty()) {
                        item(key = "quick_fav_lines") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = tr("OBLÍBENÉ LINKY", "FAVORITE LINES"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentAmber
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    chromeState.favoriteLines
                                        .sortedWith(
                                            compareBy(
                                                { TitsaBusLineFilter.naturalRouteSortKey(it).first },
                                                { TitsaBusLineFilter.naturalRouteSortKey(it).second }
                                            )
                                        )
                                        .forEach { line ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        focusManager.clearFocus()
                                                        onOpenGlobalLineDepartures(line)
                                                    }
                                            ) {
                                                LineNumberBadge(
                                                    lineNumber = line,
                                                    colorHex = 0xFFF59E0B
                                                )
                                            }
                                        }
                                }
                            }
                        }
                    }
                    if (chromeState.stations.isNotEmpty()) {
                        item(key = "quick_stations_header") {
                            Text(
                                text = tr("HLAVNÍ STANICE", "MAIN STATIONS"),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentAmber
                            )
                        }
                        items(chromeState.stations.take(8), key = { "quick_st_${it.id}" }) { station ->
                            val target = StationContextTarget(
                                stationId = station.id,
                                name = station.stationName,
                                subtitle = localizeTransportText(station.subtitle ?: station.city, language),
                                weather = resolveWeatherForStation(station, chromeState.stationWeatherMap),
                                isSelectableStation = true,
                                plannerPlace = stationConfigToPlannerPlace(station)
                            )
                            PlainStationRow(
                                target = target,
                                isFavorite = station.id in chromeState.favoriteStationIds,
                                isActive = station.id == chromeState.selectedStation.id,
                                onClick = {
                                    onClearExternalSearchReturn()
                                    onCloseSearchFullscreen()
                                    onSelectStation(station.id)
                                },
                                onLongClick = { stationContextTarget = target }
                            )
                        }
                    }
                }
            } else {
                when (uiState) {
                    is DepartureBoardUiState.Loading -> BoardLoadingView()

                    is DepartureBoardUiState.Error -> BoardErrorView(
                        message = uiState.message,
                        onRetry = onRefreshLiveClick
                    )

                    is DepartureBoardUiState.Empty -> {
                        if (hasIndependentMatches) {
                            IndependentGlobalSearchList(
                                activeStationName = chromeState.selectedStation.stationName,
                                matchingRoutes = globalSearchState.matchingRoutes,
                                matchingStations = globalSearchState.matchingStations,
                                favoriteLines = chromeState.favoriteLines,
                                favoriteStationIds = chromeState.favoriteStationIds,
                                onOpenLineDepartures = { line ->
                                    focusManager.clearFocus()
                                    onOpenGlobalLineDepartures(line)
                                },
                                onOpenLineDetail = onOpenLineDetail,
                                onSelectStationMatch = { station ->
                                    onClearExternalSearchReturn()
                                    onCloseSearchFullscreen()
                                    onSelectGlobalStationMatch(station)
                                },
                                onLongPressLine = { route ->
                                    lineContextTarget = LineContextTarget(
                                        lineNumber = route.lineNumber,
                                        longName = route.routeLongName
                                    )
                                },
                                onLongPressStation = { station ->
                                    val stationId = station.existingStationId ?: station.id
                                    val existing = station.existingStationId?.let { id ->
                                        chromeState.stations.firstOrNull { it.id == id }
                                    }
                                    stationContextTarget = StationContextTarget(
                                        stationId = stationId,
                                        name = station.name,
                                        subtitle = station.subtitle,
                                        weather = existing?.let {
                                            resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                        },
                                        isSelectableStation = existing != null,
                                        plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                            ?: PlannerPlace(
                                                id = stationId,
                                                name = station.name,
                                                subtitle = station.subtitle,
                                                stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                            )
                                    )
                                }
                            )
                        } else {
                            BoardEmptyView(
                                title = tr(
                                    "Žádný odpovídající spoj ani zastávka",
                                    "No matching trip or stop"
                                ),
                                message = tr(
                                    "Pro dotaz „${chromeState.searchQuery}“ nebyla na Tenerife nalezena žádná linka ani zastávka.",
                                    "No bus line or stop matching \"${chromeState.searchQuery}\" was found on Tenerife."
                                ),
                                actionLabel = tr("Zrušit hledání", "Clear search"),
                                onActionClick = onClearSearch
                            )
                        }
                    }

                    is DepartureBoardUiState.Success -> {
                        when {
                            uiState.isFilteredEmpty && hasIndependentMatches -> {
                                IndependentGlobalSearchList(
                                    activeStationName = chromeState.selectedStation.stationName,
                                    matchingRoutes = globalSearchState.matchingRoutes,
                                    matchingStations = globalSearchState.matchingStations,
                                    favoriteLines = chromeState.favoriteLines,
                                    favoriteStationIds = chromeState.favoriteStationIds,
                                    onOpenLineDepartures = { line ->
                                        focusManager.clearFocus()
                                        onOpenGlobalLineDepartures(line)
                                    },
                                    onOpenLineDetail = onOpenLineDetail,
                                    onSelectStationMatch = { station ->
                                        onClearExternalSearchReturn()
                                        onCloseSearchFullscreen()
                                        onSelectGlobalStationMatch(station)
                                    },
                                    onLongPressLine = { route ->
                                        lineContextTarget = LineContextTarget(
                                            lineNumber = route.lineNumber,
                                            longName = route.routeLongName
                                        )
                                    },
                                    onLongPressStation = { station ->
                                        val stationId = station.existingStationId ?: station.id
                                        val existing = station.existingStationId?.let { id ->
                                            chromeState.stations.firstOrNull { it.id == id }
                                        }
                                        stationContextTarget = StationContextTarget(
                                            stationId = stationId,
                                            name = station.name,
                                            subtitle = station.subtitle,
                                            weather = existing?.let {
                                                resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                            },
                                            isSelectableStation = existing != null,
                                            plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                                ?: PlannerPlace(
                                                    id = stationId,
                                                    name = station.name,
                                                    subtitle = station.subtitle,
                                                    stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                                )
                                        )
                                    }
                                )
                            }

                            uiState.isFilteredEmpty -> {
                                BoardEmptyView(
                                    title = tr("Žádný odpovídající spoj", "No matching connection"),
                                    message = tr(
                                        "Pro dotaz „${chromeState.searchQuery}“ nebyla na této stanici ani v databázi nalezena žádná linka či zastávka.",
                                        "No line or stop matching \"${chromeState.searchQuery}\" was found at this station or in the database."
                                    ),
                                    actionLabel = tr("Zrušit filtr", "Clear filter"),
                                    onActionClick = onClearSearch
                                )
                            }

                            else -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    DirectionFilterAndReverseBar(
                                        availableDirections = uiState.availableDirections,
                                        selectedDirection = chromeState.selectedDirectionFilter,
                                        canReverse = uiState.filteredDepartures.isNotEmpty() ||
                                            chromeState.searchQuery.isNotBlank(),
                                        onSelectDirection = onSelectDirectionFilter,
                                        onReverseDirection = onReverseActiveDirection
                                    )
                                    BoardColumnsHeader(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                    )
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 4.dp,
                                            bottom = 24.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(
                                            items = uiState.filteredDepartures,
                                            key = { "fs_${it.id}" }
                                        ) { departure ->
                                            DepartureRowCard(
                                                departure = departure,
                                                currentCanaryTime = chromeState.currentCanaryTime,
                                                onClick = { onDepartureClick(departure.id) },
                                                onToggleFavorite = { onToggleFavoriteLine(departure.lineNumber) },
                                                onLongClickLine = {
                                                    lineContextTarget = LineContextTarget(
                                                        lineNumber = departure.lineNumber,
                                                        longName = departure.destination
                                                    )
                                                }
                                            )
                                        }

                                        if (hasActiveGlobalQuery &&
                                            (otherStationMatches.isNotEmpty() || globalSearchState.matchingRoutes.isNotEmpty())
                                        ) {
                                            item(key = "fs_global_section_divider") {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                HorizontalDivider(color = colors.boardDivider)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = tr(
                                                        "DALŠÍ SHODY NA CELÉM TENERIFE",
                                                        "MORE MATCHES ACROSS TENERIFE"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.accentAmber
                                                )
                                            }
                                            globalSearchItems(
                                                matchingRoutes = globalSearchState.matchingRoutes,
                                                matchingStations = otherStationMatches,
                                                favoriteLines = chromeState.favoriteLines,
                                                favoriteStationIds = chromeState.favoriteStationIds,
                                                onOpenLineDepartures = { line ->
                                                    focusManager.clearFocus()
                                                    onOpenGlobalLineDepartures(line)
                                                },
                                                onOpenLineDetail = onOpenLineDetail,
                                                onSelectStationMatch = { station ->
                                                    onClearExternalSearchReturn()
                                                    onCloseSearchFullscreen()
                                                    onSelectGlobalStationMatch(station)
                                                },
                                                onLongPressLine = { route ->
                                                    lineContextTarget = LineContextTarget(
                                                        lineNumber = route.lineNumber,
                                                        longName = route.routeLongName
                                                    )
                                                },
                                                onLongPressStation = { station ->
                                                    val stationId = station.existingStationId ?: station.id
                                                    val existing = station.existingStationId?.let { id ->
                                                        chromeState.stations.firstOrNull { it.id == id }
                                                    }
                                                    stationContextTarget = StationContextTarget(
                                                        stationId = stationId,
                                                        name = station.name,
                                                        subtitle = station.subtitle,
                                                        weather = existing?.let {
                                                            resolveWeatherForStation(it, chromeState.stationWeatherMap)
                                                        },
                                                        isSelectableStation = existing != null,
                                                        plannerPlace = existing?.let(::stationConfigToPlannerPlace)
                                                            ?: PlannerPlace(
                                                                id = stationId,
                                                                name = station.name,
                                                                subtitle = station.subtitle,
                                                                stopIds = station.gtfsStopGroup?.allStopIds.orEmpty()
                                                            )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    lineContextTarget?.let { target ->
        val normalized = TitsaBusLineFilter.normalizeLineKey(target.lineNumber)
        val isFav = normalized in chromeState.favoriteLines || target.lineNumber in chromeState.favoriteLines
        LineContextMenuDialog(
            lineNumber = target.lineNumber,
            routeLongName = target.longName,
            isFavorite = isFav,
            onDismiss = { lineContextTarget = null },
            onOpenDepartures = {
                onOpenGlobalLineDepartures(target.lineNumber)
                onOpenSearchFullscreen(false, openedFromExternalSearch)
            },
            onOpenLineDetail = { onOpenLineDetail(target.lineNumber) },
            onInsertIntoSearch = {
                onInsertIntoSearch(target.lineNumber)
                onOpenSearchFullscreen(false, openedFromExternalSearch)
            },
            onToggleFavorite = { onToggleFavoriteLine(target.lineNumber) }
        )
    }

    stationContextTarget?.let { target ->
        val isFav = target.stationId in chromeState.favoriteStationIds
        StationContextMenuDialog(
            stationName = target.name,
            subtitle = target.subtitle?.let { localizeTransportText(it, language) },
            weather = target.weather,
            isFavorite = isFav,
            onDismiss = { stationContextTarget = null },
            onOpenDepartures = if (target.isSelectableStation) {
                {
                    showDirectoryList = false
                    onClearExternalSearchReturn()
                    onCloseSearchFullscreen()
                    onSelectStation(target.stationId)
                }
            } else {
                {
                    onInsertIntoSearch(target.name)
                    onOpenSearchFullscreen(false, openedFromExternalSearch)
                }
            },
            onInsertIntoSearch = {
                onInsertIntoSearch(target.name)
                onOpenSearchFullscreen(false, openedFromExternalSearch)
            },
            onToggleFavorite = { onToggleFavoriteStation(target.stationId) },
            onPlanFromHere = { onPlanFromPlace(target.plannerPlace) },
            onPlanToHere = { onPlanToPlace(target.plannerPlace) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlainFavoritesAndStationsList(
    chromeState: BoardChromeState,
    onShortTapHint: () -> Unit,
    onLongPressStation: (StationContextTarget) -> Unit,
    onLongPressLine: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val favoriteStations = remember(chromeState.favoriteStationIds, chromeState.stations, chromeState.stationWeatherMap, language) {
        val stationById = chromeState.stations.associateBy { it.id }
        val nodeById = TitsaIslandNetworkData.nodes.associateBy { it.id }
        chromeState.favoriteStationIds.map { favId ->
            val st = stationById[favId]
            val node = nodeById[favId]
            when {
                st != null -> StationContextTarget(
                    stationId = st.id,
                    name = st.stationName,
                    subtitle = localizeTransportText(st.subtitle ?: st.city, language),
                    weather = resolveWeatherForStation(st, chromeState.stationWeatherMap),
                    isSelectableStation = true,
                    plannerPlace = stationConfigToPlannerPlace(st)
                )
                node != null -> StationContextTarget(
                    stationId = node.id,
                    name = node.name,
                    subtitle = localizeTransportText(node.region, language),
                    weather = if (node.isTransferHub) chromeState.stationWeatherMap[node.id] else null,
                    isSelectableStation = false,
                    plannerPlace = PlannerPlace(
                        id = "node_${node.id}",
                        name = node.name,
                        subtitle = localizeTransportText(node.region, language),
                        nodeId = node.id,
                        x = node.x,
                        y = node.y
                    )
                )
                else -> StationContextTarget(
                    stationId = favId,
                    name = favId,
                    subtitle = tr(language, "Oblíbená stanice", "Favorite station"),
                    weather = chromeState.stationWeatherMap[favId],
                    isSelectableStation = false,
                    plannerPlace = PlannerPlace(
                        id = favId,
                        name = favId,
                        subtitle = tr(language, "Oblíbená stanice", "Favorite station")
                    )
                )
            }
        }.sortedBy { it.name }
    }
    val favoriteLines = remember(chromeState.favoriteLines) {
        chromeState.favoriteLines.sortedWith(
            compareBy(
                { TitsaBusLineFilter.naturalRouteSortKey(it).first },
                { TitsaBusLineFilter.naturalRouteSortKey(it).second }
            )
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "directory_hint") {
            Surface(
                color = colors.boardSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.boardBorder)
            ) {
                Text(
                    text = tr(
                        "Prostý seznam: pro přechod na konkrétní stanici nebo linku ji vložte do vyhledávacího pole nebo na ní dlouze podržte prst.",
                        "Plain list: to open a station or line, type it in the search field or long-press the row."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        item(key = "header_fav_stations") {
            Text(
                text = tr(
                    "OBLÍBENÉ STANICE (${favoriteStations.size})",
                    "FAVORITE STATIONS (${favoriteStations.size})"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentAmber
            )
        }
        if (favoriteStations.isEmpty()) {
            item(key = "empty_fav_stations") {
                Text(
                    text = tr(
                        "Zatím žádné oblíbené stanice. Dlouze podržte prst na libovolné stanici.",
                        "No favorite stations yet. Long-press any station to add it."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        } else {
            items(favoriteStations, key = { "fav_station_${it.stationId}" }) { item ->
                PlainStationRow(
                    target = item,
                    isFavorite = true,
                    isActive = item.stationId == chromeState.selectedStation.id,
                    onClick = onShortTapHint,
                    onLongClick = { onLongPressStation(item) }
                )
            }
        }

        item(key = "header_fav_lines") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tr(
                    "OBLÍBENÉ LINKY (${favoriteLines.size})",
                    "FAVORITE LINES (${favoriteLines.size})"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentAmber
            )
        }
        if (favoriteLines.isEmpty()) {
            item(key = "empty_fav_lines") {
                Text(
                    text = tr(
                        "Zatím žádné oblíbené linky. Dlouze podržte prst na čísle linky.",
                        "No favorite lines yet. Long-press any bus line number."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        } else {
            items(favoriteLines, key = { "fav_line_$it" }) { line ->
                val route = TitsaIslandNetworkData.fallbackBusRoutes.firstOrNull {
                    TitsaBusLineFilter.normalizeLineKey(it.shortName) ==
                        TitsaBusLineFilter.normalizeLineKey(line)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = onShortTapHint,
                            onLongClick = { onLongPressLine(line) }
                        ),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LineNumberBadge(
                            lineNumber = line,
                            colorHex = route?.colorHex ?: 0xFFF59E0B
                        )
                        Text(
                            text = route?.longName ?: tr("Autobusová linka TITSA $line", "TITSA Bus Line $line"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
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

        item(key = "header_main_stations") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tr(
                    "HLAVNÍ STANICE (T) (${chromeState.stations.size})",
                    "MAIN STATIONS (T) (${chromeState.stations.size})"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentAmber
            )
        }
        items(chromeState.stations, key = { "main_station_${it.id}" }) { station ->
            val target = StationContextTarget(
                stationId = station.id,
                name = station.stationName,
                subtitle = localizeTransportText(station.subtitle ?: station.city, language),
                weather = resolveWeatherForStation(station, chromeState.stationWeatherMap),
                isSelectableStation = true,
                plannerPlace = stationConfigToPlannerPlace(station)
            )
            PlainStationRow(
                target = target,
                isFavorite = station.id in chromeState.favoriteStationIds,
                isActive = station.id == chromeState.selectedStation.id,
                onClick = onShortTapHint,
                onLongClick = { onLongPressStation(target) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlainStationRow(
    target: StationContextTarget,
    isFavorite: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        color = colors.boardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (isActive) colors.accentAmber.copy(alpha = 0.65f) else colors.boardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = if (isActive) colors.accentAmber else colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isActive) colors.accentAmber else colors.textPrimary,
                    softWrap = true
                )
                if (!target.subtitle.isNullOrBlank()) {
                    Text(
                        text = target.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        softWrap = true
                    )
                }
            }
            target.weather?.let { weather ->
                StationWeatherBadge(weather = weather, compact = true)
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = tr("Oblíbená stanice", "Favorite station"),
                    tint = colors.accentAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun IndependentGlobalSearchList(
    activeStationName: String,
    matchingRoutes: List<GlobalLineMatch>,
    matchingStations: List<GlobalStationMatch>,
    favoriteLines: Set<String>,
    favoriteStationIds: Set<String>,
    onOpenLineDepartures: (String) -> Unit,
    onOpenLineDetail: (String) -> Unit,
    onSelectStationMatch: (GlobalStationMatch) -> Unit,
    onLongPressLine: (GlobalLineMatch) -> Unit,
    onLongPressStation: (GlobalStationMatch) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "global_banner") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.accentAmberContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.accentAmber.copy(alpha = 0.5f))
            ) {
                Text(
                    text = tr(
                        "Na stanici $activeStationName tento spoj neodjíždí — výsledky nezávislého vyhledávání na Tenerife:",
                        "Not departing from $activeStationName — independent Tenerife-wide search results:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        globalSearchItems(
            matchingRoutes = matchingRoutes,
            matchingStations = matchingStations,
            favoriteLines = favoriteLines,
            favoriteStationIds = favoriteStationIds,
            onOpenLineDepartures = onOpenLineDepartures,
            onOpenLineDetail = onOpenLineDetail,
            onSelectStationMatch = onSelectStationMatch,
            onLongPressLine = onLongPressLine,
            onLongPressStation = onLongPressStation
        )
    }
}

private fun LazyListScope.globalSearchItems(
    matchingRoutes: List<GlobalLineMatch>,
    matchingStations: List<GlobalStationMatch>,
    favoriteLines: Set<String>,
    favoriteStationIds: Set<String>,
    onOpenLineDepartures: (String) -> Unit,
    onOpenLineDetail: (String) -> Unit,
    onSelectStationMatch: (GlobalStationMatch) -> Unit,
    onLongPressLine: (GlobalLineMatch) -> Unit,
    onLongPressStation: (GlobalStationMatch) -> Unit
) {
    if (matchingRoutes.isNotEmpty()) {
        item(key = "global_routes_header") {
            Text(
                text = tr("LINKY TITSA (${matchingRoutes.size})", "TITSA LINES (${matchingRoutes.size})"),
                style = MaterialTheme.typography.labelSmall,
                color = TenerifeGuideTheme.colors.textSecondary
            )
        }
        items(
            items = matchingRoutes,
            key = { "global_route_${it.routeId}_${it.lineNumber}" }
        ) { route ->
            val key = TitsaBusLineFilter.normalizeLineKey(route.lineNumber)
            GlobalRouteMatchCard(
                route = route,
                isFavorite = key in favoriteLines || route.lineNumber in favoriteLines,
                onOpenDepartures = { onOpenLineDepartures(route.lineNumber) },
                onOpenLineDetail = { onOpenLineDetail(route.lineNumber) },
                onLongClick = { onLongPressLine(route) }
            )
        }
    }

    if (matchingStations.isNotEmpty()) {
        item(key = "global_stations_header") {
            Text(
                text = tr(
                    "STANICE A ZASTÁVKY (${matchingStations.size})",
                    "STATIONS & STOPS (${matchingStations.size})"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = TenerifeGuideTheme.colors.textSecondary
            )
        }
        items(
            items = matchingStations,
            key = { "global_station_${it.id}" }
        ) { station ->
            val stationId = station.existingStationId ?: station.id
            GlobalStationMatchCard(
                match = station,
                isFavorite = stationId in favoriteStationIds,
                onClick = { onSelectStationMatch(station) },
                onLongClick = { onLongPressStation(station) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlobalRouteMatchCard(
    route: GlobalLineMatch,
    isFavorite: Boolean,
    onOpenDepartures: () -> Unit,
    onOpenLineDetail: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onOpenDepartures,
                onLongClick = onLongClick
            ),
        color = colors.boardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LineNumberBadge(
                lineNumber = route.lineNumber,
                colorHex = route.colorHex
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.routeLongName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = tr(
                        "Klepnutím zobrazíte odjezdy · dlouhý stisk: menu",
                        "Tap for departures · long-press: menu"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = tr("Oblíbená linka", "Favorite line"),
                    tint = colors.accentAmber,
                    modifier = Modifier.size(16.dp)
                )
            }
            TextButton(onClick = onOpenLineDetail) {
                Text(
                    text = tr("Trasa", "Route"),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentAmber
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlobalStationMatchCard(
    match: GlobalStationMatch,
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
        color = colors.boardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = colors.accentAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = match.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = localizeTransportText(match.subtitle, LocalAppLanguage.current),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = tr("Oblíbená stanice", "Favorite station"),
                    tint = colors.accentAmber,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = tr("Odjezdy", "Departures"),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentAmber
            )
        }
    }
}

@Composable
private fun MissingGtfsPromptView(
    stationName: String,
    description: String,
    isDownloading: Boolean,
    onDownloadGtfsClick: () -> Unit,
    onPreviewSimulationClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = colors.boardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.boardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = colors.accentAmber,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = tr(
                        "Reálná data TITSA zatím nejsou stažena",
                        "Live/offline TITSA timetables not downloaded yet"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$stationName · $description",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onDownloadGtfsClick,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentAmber,
                        contentColor = colors.boardBackground
                    )
                ) {
                    Text(
                        text = if (isDownloading) {
                            tr("Probíhá stahování GTFS…", "Downloading GTFS…")
                        } else {
                            tr("Stáhnout jízdní řády TITSA", "Download TITSA timetables")
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPreviewSimulationClick,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, colors.boardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary)
                ) {
                    Text(
                        text = tr(
                            "Zobrazit testovací data (Simulace)",
                            "Show sample departures (Demo)"
                        ),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulationNoticeStrip(
    isBusy: Boolean,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.boardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tr("Zobrazena testovací data", "Showing demo departures"),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onDownloadClick,
                enabled = !isBusy
            ) {
                Text(
                    text = tr("Stáhnout GTFS", "Download GTFS"),
                    color = colors.accentAmber,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun BoardColumnsHeader(modifier: Modifier = Modifier) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = tr("LINKA · CÍL · DÁRSENA", "LINE · DESTINATION · BAY"),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted
        )
        Text(
            text = tr("ODJEZD · ODPOČET", "DEPARTS · COUNTDOWN"),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun DirectionFilterAndReverseBar(
    availableDirections: List<String>,
    selectedDirection: String?,
    canReverse: Boolean,
    onSelectDirection: (String?) -> Unit,
    onReverseDirection: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    if (availableDirections.size <= 1 && !canReverse) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.boardSurface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canReverse) {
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
                        text = tr("Obrácený směr", "Reverse direction"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentAmber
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
        }

        if (availableDirections.size > 1) {
            val allSelected = selectedDirection.isNullOrBlank()
            FilterChip(
                selected = allSelected,
                onClick = { onSelectDirection(null) },
                label = {
                    Text(
                        text = tr("Všechny směry", "All directions"),
                        style = MaterialTheme.typography.labelSmall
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
                    selected = allSelected,
                    borderColor = colors.boardBorder,
                    selectedBorderColor = colors.accentAmber
                )
            )

            availableDirections.forEach { dir ->
                val isSelected = selectedDirection != null &&
                    dir.equals(selectedDirection, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectDirection(if (isSelected) null else dir) },
                    label = {
                        Text(
                            text = "→ $dir",
                            style = MaterialTheme.typography.labelSmall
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
                        selected = isSelected,
                        borderColor = colors.boardBorder,
                        selectedBorderColor = colors.accentAmber
                    )
                )
            }
        }
    }
    HorizontalDivider(color = colors.boardDivider)
}
