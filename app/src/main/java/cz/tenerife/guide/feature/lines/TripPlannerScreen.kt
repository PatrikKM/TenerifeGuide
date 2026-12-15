package cz.tenerife.guide.feature.lines

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.DemoModeBanner
import cz.tenerife.guide.core.ui.components.FullscreenResultsHeaderDialog
import cz.tenerife.guide.core.ui.components.FullscreenSearchDialog
import cz.tenerife.guide.core.ui.components.LineContextMenuDialog
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.components.SearchTriggerField
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.components.SelectedRouteMapCanvas
import kotlin.math.roundToInt

/**
 * Standalone top-level `Od–Do` trip planner screen with direct and multi-transfer TITSA routing.
 */
@Composable
fun TripPlannerRouteScreen(
    navigationBridge: TransitNavigationBridge,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit,
    onRequestExit: () -> Unit,
    viewModel: TitsaLinesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingOrigin by navigationBridge.pendingPlannerOrigin.collectAsStateWithLifecycle()
    val pendingDestination by navigationBridge.pendingPlannerDestination.collectAsStateWithLifecycle()

    LaunchedEffect(pendingOrigin, pendingDestination) {
        if (pendingOrigin != null || pendingDestination != null) {
            viewModel.onApplyExternalPlannerPlaces(
                origin = pendingOrigin,
                destination = pendingDestination
            )
            navigationBridge.clearPendingPlannerPlaces()
        }
    }

    TripPlannerScreen(
        uiState = uiState,
        onOriginQueryChange = viewModel::onPlannerOriginQueryChange,
        onDestinationQueryChange = viewModel::onPlannerDestinationQueryChange,
        onSelectOrigin = viewModel::onSelectPlannerOrigin,
        onSelectDestination = viewModel::onSelectPlannerDestination,
        onRestoreOrigin = viewModel::onRestorePlannerOrigin,
        onRestoreDestination = viewModel::onRestorePlannerDestination,
        onSwapPlaces = viewModel::onSwapPlannerPlaces,
        onSwapAndReplan = viewModel::onSwapAndReplanJourney,
        onPlanJourney = viewModel::onPlanJourney,
        onFindNearestStops = viewModel::onFindNearestStops,
        onShowJourneyOnDiagram = viewModel::onShowJourneyOnDiagram,
        onDismissJourneyDiagram = viewModel::onDismissJourneyDiagram,
        onToggleFavoriteLine = viewModel::onToggleFavoriteLine,
        resolveTransferWeather = { stopName -> viewModel.resolveWeatherForTransferStop(stopName) },
        onOpenLineDetail = onOpenLineDetail,
        onOpenLineOnBoard = onOpenLineOnBoard,
        favoriteCount = favoriteCount,
        language = language,
        onToggleLanguage = onToggleLanguage,
        demoModeEnabled = demoModeEnabled,
        onToggleDemoMode = onToggleDemoMode,
        onOpenFavorites = onOpenFavorites,
        onOpenHelp = onOpenHelp,
        onBackClick = onBackClick,
        onRequestExit = onRequestExit
    )
}

private enum class PlannerPickerField {
    ORIGIN,
    DESTINATION
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripPlannerScreen(
    uiState: TitsaLinesUiState,
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSelectOrigin: (PlannerPlace) -> Unit,
    onSelectDestination: (PlannerPlace) -> Unit,
    onRestoreOrigin: (PlannerPlace?, String) -> Unit = { _, _ -> },
    onRestoreDestination: (PlannerPlace?, String) -> Unit = { _, _ -> },
    onSwapPlaces: () -> Unit,
    onSwapAndReplan: () -> Unit = onSwapPlaces,
    onPlanJourney: () -> Unit,
    onFindNearestStops: (GeoPoint, Boolean) -> Unit = { _, _ -> },
    onShowJourneyOnDiagram: (PlannedJourney) -> Unit,
    onDismissJourneyDiagram: () -> Unit,
    onToggleFavoriteLine: (String) -> Unit,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    var contextLineTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var showResultsFullscreen by rememberSaveable { mutableStateOf(false) }
    var showNearestStopsFullscreen by rememberSaveable { mutableStateOf(false) }
    var activePickerField by remember { mutableStateOf<PlannerPickerField?>(null) }
    var pickerSnapshotQuery by remember { mutableStateOf("") }
    var pickerSnapshotPlace by remember { mutableStateOf<PlannerPlace?>(null) }
    var nearestOutsideTenerifePrompt by remember { mutableStateOf<Pair<GeoPoint, Int>?>(null) }
    var nearestGpsUnavailablePrompt by remember { mutableStateOf(false) }
    var pendingMapyUrlForInstallPrompt by remember { mutableStateOf<String?>(null) }

    fun launchExternalMapUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                tr(
                    language,
                    "V zařízení nebyla nalezena aplikace pro otevření mapového odkazu.",
                    "No app found on device to open the map link."
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openMapyOrPrompt(url: String) {
        if (TenerifeLocationHelper.isMapyComInstalled(context)) {
            launchExternalMapUrl(url)
        } else {
            pendingMapyUrlForInstallPrompt = url
        }
    }

    fun triggerNearestStopsLookupNow() {
        if (demoModeEnabled) {
            onFindNearestStops(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ, true)
            showNearestStopsFullscreen = true
            return
        }
        val loc = TenerifeLocationHelper.getBestLastKnownLocation(context)
        if (loc == null) {
            nearestGpsUnavailablePrompt = true
            return
        }
        if (TenerifeLocationHelper.isOnTenerife(loc)) {
            onFindNearestStops(loc, false)
            showNearestStopsFullscreen = true
        } else {
            val distKm = TenerifeLocationHelper
                .distanceKm(loc, TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ)
                .roundToInt()
            nearestOutsideTenerifePrompt = loc to distKm
        }
    }

    val nearestLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            triggerNearestStopsLookupNow()
        } else {
            nearestGpsUnavailablePrompt = true
        }
    }

    BackHandler(enabled = uiState.activeJourneyForDiagram != null) {
        onDismissJourneyDiagram()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.boardBackground),
        containerColor = colors.boardBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = tr("Od–Do · Trasa s přestupem", "From–To · Transfer Planner"),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (uiState.hasGtfsData) {
                                    tr(
                                        "Offline plánovač · všechny zastávky TITSA",
                                        "Offline planner · all TITSA bus stops"
                                    )
                                } else {
                                    tr(
                                        "Offline plánovač · základní síť Tenerife",
                                        "Offline planner · core Tenerife bus network"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    },
                    navigationIcon = {
                        AppTopBarBackButton(
                            onClick = {
                                if (uiState.activeJourneyForDiagram != null) {
                                    onDismissJourneyDiagram()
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (demoModeEnabled || !uiState.hasGtfsData) {
                    DemoModeBanner(
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
                    )
                }
                TripPlannerContent(
                    uiState = uiState,
                    onOpenOriginPicker = {
                        pickerSnapshotQuery = uiState.plannerOriginQuery
                        pickerSnapshotPlace = uiState.plannerOrigin
                        activePickerField = PlannerPickerField.ORIGIN
                    },
                    onOpenDestinationPicker = {
                        pickerSnapshotQuery = uiState.plannerDestinationQuery
                        pickerSnapshotPlace = uiState.plannerDestination
                        activePickerField = PlannerPickerField.DESTINATION
                    },
                    onOriginQueryChange = onOriginQueryChange,
                    onDestinationQueryChange = onDestinationQueryChange,
                    onSelectOrigin = onSelectOrigin,
                    onSelectDestination = onSelectDestination,
                    onSwapPlaces = onSwapPlaces,
                    onPlanJourney = {
                        onPlanJourney()
                        showResultsFullscreen = true
                    },
                    onShowExistingResults = { showResultsFullscreen = true },
                    onFindNearestStopsClick = {
                        if (demoModeEnabled || TenerifeLocationHelper.getBestLastKnownLocation(context) != null) {
                            triggerNearestStopsLookupNow()
                        } else {
                            nearestLocationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onShowExistingNearestStops = { showNearestStopsFullscreen = true }
                )
            }
        }
    }

    activePickerField?.let { field ->
        val isOrigin = field == PlannerPickerField.ORIGIN
        val currentQuery = if (isOrigin) uiState.plannerOriginQuery else uiState.plannerDestinationQuery
        val currentSuggestions = if (isOrigin) uiState.plannerOriginSuggestions else uiState.plannerDestinationSuggestions

        FullscreenSearchDialog(
            query = currentQuery,
            onQueryChange = { next ->
                if (isOrigin) onOriginQueryChange(next) else onDestinationQueryChange(next)
            },
            onClearQuery = {
                if (isOrigin) onOriginQueryChange("") else onDestinationQueryChange("")
            },
            placeholder = if (isOrigin) {
                tr("Odkud (zastávka / obec)…", "From (stop / town)…")
            } else {
                tr("Kam (zastávka / obec)…", "To (stop / town)…")
            },
            subtitle = if (isOrigin) {
                tr("Výběr výchozí zastávky pro trasu", "Choose starting stop for journey")
            } else {
                tr("Výběr cílové zastávky pro trasu", "Choose destination stop for journey")
            },
            autoFocus = true,
            onBackClick = {
                if (isOrigin) {
                    onRestoreOrigin(pickerSnapshotPlace, pickerSnapshotQuery)
                } else {
                    onRestoreDestination(pickerSnapshotPlace, pickerSnapshotQuery)
                }
                activePickerField = null
            }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (currentQuery.trim().length < 2) {
                    item(key = "picker_popular_header") {
                        Text(
                            text = tr("HLAVNÍ STANICE A OBLÍBENÉ CÍLE", "MAIN HUBS & POPULAR STOPS"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                    items(uiState.popularPlaces, key = { "pop_${it.id}" }) { place ->
                        val weather = place.nodeId?.let { uiState.stationWeatherMap[it] }
                        PlannerPlacePickerRow(
                            place = place,
                            weather = weather,
                            onClick = {
                                if (isOrigin) onSelectOrigin(place) else onSelectDestination(place)
                                activePickerField = null
                            }
                        )
                    }
                    item(key = "picker_type_hint") {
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
                } else if (currentSuggestions.isEmpty()) {
                    item(key = "picker_empty") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.boardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.boardBorder)
                        ) {
                            Text(
                                text = tr(
                                    "Žádná zastávka na Tenerife neodpovídá dotazu „$currentQuery“.",
                                    "No Tenerife stop matches \"$currentQuery\"."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    item(key = "picker_matches_header") {
                        Text(
                            text = tr(
                                "NALEZENÉ ZASTÁVKY (${currentSuggestions.size})",
                                "MATCHING STOPS (${currentSuggestions.size})"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                    items(currentSuggestions, key = { "sug_${it.id}" }) { place ->
                        val weather = place.nodeId?.let { uiState.stationWeatherMap[it] }
                        PlannerPlacePickerRow(
                            place = place,
                            weather = weather,
                            onClick = {
                                if (isOrigin) onSelectOrigin(place) else onSelectDestination(place)
                                activePickerField = null
                            }
                        )
                    }
                }
            }
        }
    }

    if (showResultsFullscreen) {
        val originLabel = uiState.plannerOrigin?.name ?: uiState.plannerOriginQuery.ifBlank { "—" }
        val destinationLabel = uiState.plannerDestination?.name ?: uiState.plannerDestinationQuery.ifBlank { "—" }
        val subtitleText = when {
            uiState.isPlanningJourney -> tr("Hledám spojení a přestupy…", "Searching routes & transfers…")
            uiState.plannerResults.isEmpty() -> tr("Žádné nalezené trasy", "No routes found")
            else -> tr("Nalezeno tras: ${uiState.plannerResults.size}", "Routes found: ${uiState.plannerResults.size}")
        }

        FullscreenResultsHeaderDialog(
            title = "$originLabel → $destinationLabel",
            subtitle = subtitleText,
            onBackClick = { showResultsFullscreen = false },
            actions = {
                OutlinedButton(
                    onClick = onSwapAndReplan,
                    enabled = !uiState.isPlanningJourney,
                    border = BorderStroke(1.dp, colors.accentAmber),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = colors.accentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = tr("Obrátit", "Reverse"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentAmber
                    )
                }
            }
        ) {
            when {
                uiState.isPlanningJourney -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = colors.accentAmber)
                            Text(
                                text = tr("Počítám přímé i přestupní trasy…", "Calculating direct & transfer routes…"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                uiState.plannerResults.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.boardSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.boardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tr(
                                        "Pro zvolenou dvojici zastávek nebyla nalezena žádná přímá ani přestupní trasa.",
                                        "No direct or transfer route was found between the selected stops."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                OutlinedButton(
                                    onClick = onSwapAndReplan,
                                    border = BorderStroke(1.dp, colors.accentAmber)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwapHoriz,
                                        contentDescription = null,
                                        tint = colors.accentAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tr("Obrátit směr (Odkud ↔ Kam)", "Reverse direction (From ↔ To)"),
                                        color = colors.accentAmber
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showResultsFullscreen = false },
                                    border = BorderStroke(1.dp, colors.boardBorder)
                                ) {
                                    Text(
                                        text = tr("Upravit zadání", "Edit search"),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.plannerResults,
                            key = { it.id }
                        ) { journey ->
                            PlannedJourneyCard(
                                journey = journey,
                                resolveTransferWeather = resolveTransferWeather,
                                onShowOnDiagram = { onShowJourneyOnDiagram(journey) },
                                onOpenLineDetail = onOpenLineDetail,
                                onOpenLineOnBoard = onOpenLineOnBoard,
                                onLongPressLine = { line, longName ->
                                    contextLineTarget = line to longName
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNearestStopsFullscreen) {
        val activeOrigin = uiState.nearestStopsOrigin
        FullscreenResultsHeaderDialog(
            title = tr("3 nejbližší zastávky", "3 nearest stops"),
            subtitle = buildString {
                append(
                    if (uiState.nearestStopsUsingDemoLocation) {
                        tr("Výchozí poloha: Demo (Santa Cruz)", "Origin: Demo (Santa Cruz)")
                    } else {
                        tr("Výchozí poloha: GPS zařízení", "Origin: Device GPS")
                    }
                )
                append(" · ")
                append(
                    if (uiState.hasGtfsData) {
                        tr("všechny zastávky GTFS", "all GTFS stops")
                    } else {
                        tr("základní síť ostrova", "core island network")
                    }
                )
            },
            onBackClick = { showNearestStopsFullscreen = false }
        ) {
            when {
                uiState.isLoadingNearestStops -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = colors.accentAmber)
                            Text(
                                text = tr("Hledám 3 nejbližší zastávky…", "Finding 3 nearest stops…"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                uiState.nearestStops.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr(
                                "Nepodařilo se najít nejbližší zastávky pro zvolenou polohu.",
                                "Could not find nearby stops for the selected location."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.nearestStops.withIndex().toList(),
                            key = { (_, stop) -> stop.id }
                        ) { (index, stop) ->
                            NearestBusStopCard(
                                rank = index + 1,
                                stop = stop,
                                origin = activeOrigin,
                                onOpenMapyCom = {
                                    val originPoint = activeOrigin ?: stop.coordinates
                                    openMapyOrPrompt(
                                        TenerifeLocationHelper.buildMapyComWalkingRouteUrl(
                                            origin = originPoint,
                                            destination = stop.coordinates,
                                            navigate = true
                                        )
                                    )
                                },
                                onOpenGoogleMaps = {
                                    val originPoint = activeOrigin ?: stop.coordinates
                                    launchExternalMapUrl(
                                        TenerifeLocationHelper.buildGoogleMapsWalkingRouteUrl(
                                            origin = originPoint,
                                            destination = stop.coordinates
                                        )
                                    )
                                },
                                onUseAsOrigin = {
                                    onSelectOrigin(stop.toPlannerPlace())
                                    showNearestStopsFullscreen = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingMapyUrlForInstallPrompt?.let { pendingUrl ->
        AlertDialog(
            onDismissRequest = { pendingMapyUrlForInstallPrompt = null },
            title = {
                Text(
                    text = tr("Aplikace Mapy.com není nainstalována", "Mapy.com app not installed"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Pro pěší navigaci v Mapy.com doporučujeme stáhnout bezplatnou aplikaci z Google Play. Chcete ji stáhnout, nebo otevřít trasu v prohlížeči?",
                        "For walking navigation in Mapy.com, download the free app from Google Play. Download Mapy.com or open in browser?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingMapyUrlForInstallPrompt = null
                        launchExternalMapUrl(TenerifeLocationHelper.MAPY_COM_PLAY_STORE_URL)
                    }
                ) {
                    Text(tr("Stáhnout Mapy.com", "Download Mapy.com"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingMapyUrlForInstallPrompt = null
                        launchExternalMapUrl(pendingUrl)
                    }
                ) {
                    Text(tr("Otevřít v prohlížeči", "Open in browser"))
                }
            }
        )
    }

    nearestOutsideTenerifePrompt?.let { (loc, distKm) ->
        AlertDialog(
            onDismissRequest = { nearestOutsideTenerifePrompt = null },
            title = {
                Text(
                    text = tr("Nacházíte se mimo Tenerife", "You are outside Tenerife"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Vaše aktuální GPS poloha je přibližně $distKm km od Tenerife. Chcete zapnout ukázkový Demo režim (Santa Cruz de Tenerife), nebo hledat z vaší polohy?",
                        "Your current GPS location is about $distKm km away from Tenerife. Enable Showcase Demo Mode (Santa Cruz de Tenerife) or search from your location anyway?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        nearestOutsideTenerifePrompt = null
                        onToggleDemoMode(true)
                        onFindNearestStops(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ, true)
                        showNearestStopsFullscreen = true
                    }
                ) {
                    Text(tr("Zapnout Demo (Santa Cruz)", "Enable Demo (Santa Cruz)"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        nearestOutsideTenerifePrompt = null
                        onFindNearestStops(loc, false)
                        showNearestStopsFullscreen = true
                    }
                ) {
                    Text(tr("Hledat i tak", "Search anyway"))
                }
            }
        )
    }

    if (nearestGpsUnavailablePrompt) {
        AlertDialog(
            onDismissRequest = { nearestGpsUnavailablePrompt = false },
            title = {
                Text(
                    text = tr("GPS poloha nedostupná", "GPS location unavailable"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Nepodařilo se získat aktuální GPS polohu zařízení nebo nebylo uděleno oprávnění. Můžete zapnout ukázkový Demo režim (Santa Cruz de Tenerife).",
                        "Could not acquire current GPS location or permission was denied. You can enable Showcase Demo Mode (Santa Cruz de Tenerife)."
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        nearestGpsUnavailablePrompt = false
                        onToggleDemoMode(true)
                        onFindNearestStops(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ, true)
                        showNearestStopsFullscreen = true
                    }
                ) {
                    Text(tr("Zapnout Demo (Santa Cruz)", "Enable Demo (Santa Cruz)"))
                }
            },
            dismissButton = {
                TextButton(onClick = { nearestGpsUnavailablePrompt = false }) {
                    Text(tr("Zavřít", "Close"))
                }
            }
        )
    }

    val activeJourney = uiState.activeJourneyForDiagram
    if (activeJourney != null) {
        JourneyMapFullscreenDialog(
            journey = activeJourney,
            resolveTransferWeather = resolveTransferWeather,
            onOpenLineDetail = { line ->
                onDismissJourneyDiagram()
                onOpenLineDetail(line)
            },
            onDismiss = onDismissJourneyDiagram
        )
    }

    contextLineTarget?.let { (lineNumber, longName) ->
        val normalized = TitsaBusLineFilter.normalizeLineKey(lineNumber)
        val isFavorite = normalized in uiState.favoriteLines || lineNumber in uiState.favoriteLines
        LineContextMenuDialog(
            lineNumber = lineNumber,
            routeLongName = longName,
            isFavorite = isFavorite,
            onDismiss = { contextLineTarget = null },
            onOpenDepartures = {
                onOpenLineOnBoard(
                    BoardLineLaunchRequest(
                        lineNumber = lineNumber,
                        boardStopName = uiState.plannerOrigin?.name
                            ?: uiState.plannerOriginQuery.trim().takeIf { it.isNotEmpty() },
                        boardStopIds = uiState.plannerOrigin?.stopIds.orEmpty(),
                        targetDestinationName = uiState.plannerDestination?.name
                            ?: uiState.plannerDestinationQuery.trim().takeIf { it.isNotEmpty() }
                    )
                )
            },
            onOpenLineDetail = { onOpenLineDetail(lineNumber) },
            onInsertIntoSearch = null,
            onToggleFavorite = { onToggleFavoriteLine(lineNumber) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripPlannerContent(
    uiState: TitsaLinesUiState,
    onOpenOriginPicker: () -> Unit,
    onOpenDestinationPicker: () -> Unit,
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSelectOrigin: (PlannerPlace) -> Unit,
    onSelectDestination: (PlannerPlace) -> Unit,
    onSwapPlaces: () -> Unit,
    onPlanJourney: () -> Unit,
    onShowExistingResults: () -> Unit,
    onFindNearestStopsClick: () -> Unit,
    onShowExistingNearestStops: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "planner_form") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.boardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.boardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr("Vyhledat trasu Odkud → Kam", "Plan route From → To"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = tr(
                            "Vyhledá přímé autobusy i trasy s přestupem bez API. Výsledky se otevřou přes celou obrazovku.",
                            "Finds direct buses and transfer journeys offline without APIs. Results open fullscreen."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SearchTriggerField(
                                label = tr("Odkud (zastávka / obec)", "From (stop / town)"),
                                value = uiState.plannerOriginQuery,
                                placeholder = tr(
                                    "např. Santa Cruz nebo Punta del Hidalgo",
                                    "e.g. Santa Cruz or Punta del Hidalgo"
                                ),
                                onClick = onOpenOriginPicker,
                                onClear = { onOriginQueryChange("") },
                                containerColorElevated = true
                            )

                            SearchTriggerField(
                                label = tr("Kam (zastávka / obec)", "To (stop / town)"),
                                value = uiState.plannerDestinationQuery,
                                placeholder = tr(
                                    "např. Punta del Hidalgo nebo Masca",
                                    "e.g. Punta del Hidalgo or Masca"
                                ),
                                onClick = onOpenDestinationPicker,
                                onClear = { onDestinationQueryChange("") },
                                containerColorElevated = true
                            )
                        }

                        IconButton(onClick = onSwapPlaces) {
                            Icon(
                                imageVector = Icons.Outlined.SwapVert,
                                contentDescription = tr("Prohodit start a cíl", "Swap origin & destination"),
                                tint = colors.accentAmber
                            )
                        }
                    }

                    Text(
                        text = tr("Rychlá volba hlavních míst:", "Quick hub shortcuts:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.popularPlaces.forEach { place ->
                            val weather = place.nodeId?.let { uiState.stationWeatherMap[it] }
                            FilterChip(
                                selected = uiState.plannerOrigin?.nodeId == place.nodeId ||
                                    uiState.plannerDestination?.nodeId == place.nodeId,
                                onClick = {
                                    if (uiState.plannerOriginQuery.isBlank()) {
                                        onSelectOrigin(place)
                                    } else {
                                        onSelectDestination(place)
                                    }
                                },
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        if (weather != null) {
                                            Text(
                                                text = "${weather.condition.compactGlyph}${weather.temperatureCelsius}°",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.accentAmber
                                            )
                                        }
                                    }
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

                    Button(
                        onClick = onPlanJourney,
                        enabled = !uiState.isPlanningJourney &&
                            uiState.plannerOriginQuery.isNotBlank() &&
                            uiState.plannerDestinationQuery.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentAmber,
                            contentColor = colors.boardBackground
                        )
                    ) {
                        if (uiState.isPlanningJourney) {
                            CircularProgressIndicator(
                                color = colors.boardBackground,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr("Hledám spojení…", "Searching routes…"), style = MaterialTheme.typography.labelMedium)
                        } else {
                            Text(tr("Najít spojení s přestupy", "Find routes & transfers"), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (uiState.plannerHasSearched && !uiState.isPlanningJourney && uiState.plannerResults.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onShowExistingResults,
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, colors.accentAmber.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Zobrazit nalezené trasy (${uiState.plannerResults.size})",
                                    "Show found routes (${uiState.plannerResults.size})"
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item(key = "nearest_stops_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.boardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.boardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = colors.accentAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tr("3 nejbližší zastávky od mé polohy", "3 nearest stops from my location"),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = tr(
                            "Samostatná volba bez API: najde 3 nejbližší autobusové zastávky a otevře pěší trasu v Mapy.com nebo Google Maps.",
                            "Standalone zero-API option: finds the 3 closest bus stops and opens walking routes in Mapy.com or Google Maps."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Button(
                        onClick = onFindNearestStopsClick,
                        enabled = !uiState.isLoadingNearestStops,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentAmber,
                            contentColor = colors.boardBackground
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("Najít 3 nejbližší zastávky", "Find 3 nearest stops"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (uiState.nearestStops.isNotEmpty() && !uiState.isLoadingNearestStops) {
                        OutlinedButton(
                            onClick = onShowExistingNearestStops,
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, colors.accentAmber.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Zobrazit 3 nejbližší zastávky",
                                    "Show 3 nearest stops"
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearestBusStopCard(
    rank: Int,
    stop: NearestBusStop,
    origin: GeoPoint?,
    onOpenMapyCom: () -> Unit,
    onOpenGoogleMaps: () -> Unit,
    onUseAsOrigin: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val distanceText = if (stop.distanceKm < 1.0) {
        "${(stop.distanceKm * 1000.0).roundToInt().coerceAtLeast(10)} m"
    } else {
        String.format(java.util.Locale.US, "%.1f km", stop.distanceKm)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = colors.accentAmberContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "#$rank",
                            style = BoardMonoStyles.lineBadge,
                            color = colors.accentAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                        val meta = buildList {
                            if (stop.isTransferHub) add(tr(language, "Přestupní uzel (T)", "Transfer hub (T)"))
                            stop.stopCode?.let { add("#$it") }
                        }.joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    contentDescription = null,
                    tint = colors.accentAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = tr(
                        language,
                        "Vzdálenost: $distanceText · ~${stop.walkingMinutes} min chůze",
                        "Distance: $distanceText · ~${stop.walkingMinutes} min walk"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary
                )
            }

            if (stop.linesPreview.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stop.linesPreview.forEach { line ->
                        LineNumberBadge(lineNumber = line, colorHex = 0xFF38BDF8)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenMapyCom,
                    enabled = origin != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentAmber,
                        contentColor = colors.boardBackground
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mapy.com", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onOpenGoogleMaps,
                    enabled = origin != null,
                    border = BorderStroke(1.dp, colors.accentAmber)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = colors.accentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Google Maps",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentAmber
                    )
                }

                OutlinedButton(
                    onClick = onUseAsOrigin,
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Text(
                        text = tr(language, "Použít jako Odkud", "Set as From"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerPlacePickerRow(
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PlannedJourneyCard(
    journey: PlannedJourney,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onShowOnDiagram: () -> Unit,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (BoardLineLaunchRequest) -> Unit,
    onLongPressLine: (String, String?) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    val transferBadgeText = when (journey.transferCount) {
        0 -> tr("Přímý spoj", "Direct")
        1 -> tr("1 přestup", "1 transfer")
        else -> tr("${journey.transferCount} přestupy", "${journey.transferCount} transfers")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (journey.transferCount == 0) 1.5.dp else 1.dp,
            color = if (journey.transferCount == 0) colors.statusOnTime else colors.boardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = transferBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (journey.transferCount == 0) colors.statusOnTime else colors.accentAmber
                    )
                    Text(
                        text = tr("· ${journey.totalStops} zastávek celkem", "· ${journey.totalStops} stops total"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                if (!journey.fromGtfs) {
                    Text(
                        text = tr("Orientační síť", "Core network"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            journey.legs.forEachIndexed { index, leg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { onOpenLineDetail(leg.lineNumber) },
                                onLongClick = { onLongPressLine(leg.lineNumber, leg.routeLongName) }
                            )
                    ) {
                        LineNumberBadge(
                            lineNumber = leg.lineNumber,
                            colorHex = leg.colorHex
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${leg.boardStopName} → ${leg.alightStopName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                        Text(
                            text = tr(
                                "${leg.routeLongName} · ${leg.stops.size} zastávek",
                                "${leg.routeLongName} · ${leg.stops.size} stops"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                    TextButton(
                        onClick = {
                            onOpenLineOnBoard(
                                BoardLineLaunchRequest(
                                    lineNumber = leg.lineNumber,
                                    boardStopName = leg.boardStopName,
                                    boardStopIds = leg.stops.firstOrNull()
                                        ?.let { listOf(it.stopId, it.stopCode) }
                                        .orEmpty(),
                                    targetDestinationName = leg.alightStopName,
                                    directionId = leg.directionId
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tr("Odjezdy", "Departures"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                }

                if (leg.upcomingDepartures.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.boardSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.boardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val firstTime = leg.upcomingDepartures.first()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = colors.accentAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = tr(
                                            "Odjezdy z ${leg.boardStopName}:",
                                            "Departures from ${leg.boardStopName}:"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                if (firstTime.isEstimated) {
                                    Text(
                                        text = tr("Orientační", "Estimated"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                leg.upcomingDepartures.forEachIndexed { timeIdx, depTime ->
                                    val timeLabel = if (!depTime.dayNote.isNullOrBlank()) {
                                        "${localizeTransportText(depTime.dayNote, LocalAppLanguage.current)} ${depTime.departureTimeText}"
                                    } else {
                                        depTime.departureTimeText
                                    }
                                    Surface(
                                        color = if (timeIdx == 0) colors.accentAmberContainer else colors.boardSurface,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (timeIdx == 0) colors.accentAmber else colors.boardBorder
                                        )
                                    ) {
                                        Text(
                                            text = timeLabel,
                                            style = BoardMonoStyles.platformNumber,
                                            color = if (timeIdx == 0) colors.accentAmber else colors.textPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (firstTime.arrivalTimeText != null && firstTime.durationMinutes != null) {
                                Text(
                                    text = tr(
                                        "Nejbližší příjezd do ${leg.alightStopName}: ${firstTime.arrivalTimeText} (${firstTime.durationMinutes} min)",
                                        "Next arrival at ${leg.alightStopName}: ${firstTime.arrivalTimeText} (${firstTime.durationMinutes} min)"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (index < journey.legs.lastIndex) {
                    val transferName = journey.transferStopNames.getOrNull(index) ?: leg.alightStopName
                    val transferWeather = resolveTransferWeather(transferName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentAmberContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransferBadgeIcon(size = 20.dp)
                        Text(
                            text = tr("Přestup: $transferName", "Transfer: $transferName"),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentAmber,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE,
                            modifier = Modifier.weight(1f)
                        )
                        if (transferWeather != null) {
                            StationWeatherBadge(weather = transferWeather, compact = true)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onShowOnDiagram,
                modifier = Modifier.fillMaxWidth(),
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
                    text = tr("Zobrazit trasu na diagramu (Fullscreen)", "Show route diagram (Fullscreen)"),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun JourneyMapFullscreenDialog(
    journey: PlannedJourney,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onOpenLineDetail: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    var selectedStop by remember(journey.id) { mutableStateOf<RouteDiagramStop?>(null) }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${journey.legs.first().boardStopName} → ${journey.legs.last().alightStopName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            softWrap = true,
                            maxLines = 2
                        )
                        Text(
                            text = if (journey.transferStopNames.isEmpty()) {
                                tr(
                                    "Přímý spoj · ${journey.totalStops} zastávek",
                                    "Direct trip · ${journey.totalStops} stops"
                                )
                            } else {
                                tr(
                                    "Přestup: ${journey.transferStopNames.joinToString()} · ${journey.totalStops} zastávek",
                                    "Transfer: ${journey.transferStopNames.joinToString()} · ${journey.totalStops} stops"
                                )
                            },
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.boardSurface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    journey.legs.forEachIndexed { idx, leg ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable { onOpenLineDetail(leg.lineNumber) }
                        ) {
                            LineNumberBadge(lineNumber = leg.lineNumber, colorHex = leg.colorHex)
                            Text(
                                text = "${leg.boardStopName} → ${leg.alightStopName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        if (idx < journey.legs.lastIndex) {
                            Text("+", color = colors.accentAmber, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                HorizontalDivider(color = colors.boardDivider)

                SelectedRouteMapCanvas(
                    legs = journey.legs,
                    transferStopNames = journey.transferStopNames,
                    selectedStopId = selectedStop?.stopId,
                    onSelectStop = { selectedStop = it },
                    isFullscreen = true,
                    onToggleFullscreen = onDismiss,
                    modifier = Modifier.weight(1f)
                )

                val inspected = selectedStop ?: journey.legs.first().stops.firstOrNull()
                if (inspected != null) {
                    HorizontalDivider(color = colors.boardDivider)
                    val weather = if (inspected.isTransferHub) {
                        resolveTransferWeather(inspected.name)
                    } else {
                        null
                    }
                    InspectedStopFooterBar(
                        stop = inspected,
                        weather = weather
                    )
                }
            }
        }
    }
}
