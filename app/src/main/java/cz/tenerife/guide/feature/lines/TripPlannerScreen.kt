package cz.tenerife.guide.feature.lines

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
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.SwapVert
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.DemoModeBanner
import cz.tenerife.guide.core.ui.components.LineContextMenuDialog
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.components.SelectedRouteMapCanvas

/**
 * Standalone top-level `Od–Do` trip planner screen with direct and multi-transfer TITSA routing.
 */
@Composable
fun TripPlannerRouteScreen(
    navigationBridge: TransitNavigationBridge,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (String) -> Unit,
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
        onSwapPlaces = viewModel::onSwapPlannerPlaces,
        onPlanJourney = viewModel::onPlanJourney,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripPlannerScreen(
    uiState: TitsaLinesUiState,
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSelectOrigin: (PlannerPlace) -> Unit,
    onSelectDestination: (PlannerPlace) -> Unit,
    onSwapPlaces: () -> Unit,
    onPlanJourney: () -> Unit,
    onShowJourneyOnDiagram: (PlannedJourney) -> Unit,
    onDismissJourneyDiagram: () -> Unit,
    onToggleFavoriteLine: (String) -> Unit,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (String) -> Unit,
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
    var contextLineTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }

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
                    onOriginQueryChange = onOriginQueryChange,
                    onDestinationQueryChange = onDestinationQueryChange,
                    onSelectOrigin = onSelectOrigin,
                    onSelectDestination = onSelectDestination,
                    onSwapPlaces = onSwapPlaces,
                    onPlanJourney = onPlanJourney,
                    onShowJourneyOnDiagram = onShowJourneyOnDiagram,
                    resolveTransferWeather = resolveTransferWeather,
                    onOpenLineDetail = onOpenLineDetail,
                    onOpenLineOnBoard = onOpenLineOnBoard,
                    onLongPressLine = { line, longName ->
                        contextLineTarget = line to longName
                    }
                )
            }
        }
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
            onOpenDepartures = { onOpenLineOnBoard(lineNumber) },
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
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSelectOrigin: (PlannerPlace) -> Unit,
    onSelectDestination: (PlannerPlace) -> Unit,
    onSwapPlaces: () -> Unit,
    onPlanJourney: () -> Unit,
    onShowJourneyOnDiagram: (PlannedJourney) -> Unit,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (String) -> Unit,
    onLongPressLine: (String, String?) -> Unit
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
                            "Vyhledá přímé autobusy i trasy s přestupem bez API. Dlouhým stiskem linky ji přidáte do oblíbených.",
                            "Finds direct buses and transfer journeys offline without APIs. Long-press any line to favorite it."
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.plannerOriginQuery,
                                onValueChange = onOriginQueryChange,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                label = { Text(tr("Odkud (zastávka / obec)", "From (stop / town)")) },
                                placeholder = { Text(tr("např. Santa Cruz nebo Punta del Hidalgo", "e.g. Santa Cruz or Punta del Hidalgo")) },
                                trailingIcon = {
                                    if (uiState.plannerOriginQuery.isNotEmpty()) {
                                        IconButton(onClick = { onOriginQueryChange("") }) {
                                            Icon(Icons.Outlined.Clear, contentDescription = tr("Vymazat", "Clear"))
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.boardSurfaceElevated,
                                    unfocusedContainerColor = colors.boardSurfaceElevated,
                                    focusedBorderColor = colors.accentAmber,
                                    unfocusedBorderColor = colors.boardBorder,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                )
                            )
                            if (uiState.plannerOriginSuggestions.isNotEmpty()) {
                                PlaceSuggestionDropdown(
                                    suggestions = uiState.plannerOriginSuggestions,
                                    onSelect = onSelectOrigin
                                )
                            }

                            OutlinedTextField(
                                value = uiState.plannerDestinationQuery,
                                onValueChange = onDestinationQueryChange,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                label = { Text(tr("Kam (zastávka / obec)", "To (stop / town)")) },
                                placeholder = { Text(tr("např. Punta del Hidalgo nebo Masca", "e.g. Punta del Hidalgo or Masca")) },
                                trailingIcon = {
                                    if (uiState.plannerDestinationQuery.isNotEmpty()) {
                                        IconButton(onClick = { onDestinationQueryChange("") }) {
                                            Icon(Icons.Outlined.Clear, contentDescription = tr("Vymazat", "Clear"))
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.boardSurfaceElevated,
                                    unfocusedContainerColor = colors.boardSurfaceElevated,
                                    focusedBorderColor = colors.accentAmber,
                                    unfocusedBorderColor = colors.boardBorder,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                )
                            )
                            if (uiState.plannerDestinationSuggestions.isNotEmpty()) {
                                PlaceSuggestionDropdown(
                                    suggestions = uiState.plannerDestinationSuggestions,
                                    onSelect = onSelectDestination
                                )
                            }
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
                }
            }
        }

        if (uiState.plannerHasSearched && !uiState.isPlanningJourney && uiState.plannerResults.isEmpty()) {
            item(key = "planner_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Text(
                        text = tr(
                            "Pro zvolenou dvojici zastávek nebyla nalezena žádná přímá ani přestupní trasa.",
                            "No direct or transfer route was found between the selected stops."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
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
                    onLongPressLine = onLongPressLine
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlannedJourneyCard(
    journey: PlannedJourney,
    resolveTransferWeather: (String) -> StationWeatherInfo?,
    onShowOnDiagram: () -> Unit,
    onOpenLineDetail: (String) -> Unit,
    onOpenLineOnBoard: (String) -> Unit,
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
                        onClick = { onOpenLineOnBoard(leg.lineNumber) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tr("Odjezdy", "Departures"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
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
