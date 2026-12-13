package cz.tenerife.guide.feature.favorites

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.LineContextMenuDialog
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.components.StationContextMenuDialog
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.components.resolveWeatherForStation
import cz.tenerife.guide.core.ui.components.stationConfigToPlannerPlace
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import kotlinx.coroutines.launch

private data class FavoritesStationTarget(
    val stationId: String,
    val name: String,
    val subtitle: String?,
    val weather: StationWeatherInfo?,
    val isSelectableStation: Boolean,
    val plannerPlace: PlannerPlace
)

private data class FavoritesLineTarget(
    val lineNumber: String,
    val longName: String?
)

@Composable
fun FavoritesRouteScreen(
    navigationBridge: TransitNavigationBridge,
    onOpenBoardForStation: (stationId: String) -> Unit,
    onOpenBoardWithQuery: (query: String) -> Unit,
    onOpenLineDetail: (lineNumber: String) -> Unit,
    onOpenTripPlanner: () -> Unit,
    onOpenTrekDetail: (trekId: String) -> Unit,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit,
    onRequestExit: () -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FavoritesScreen(
        uiState = uiState,
        onToggleFavoriteStation = viewModel::onToggleFavoriteStation,
        onToggleFavoriteLine = viewModel::onToggleFavoriteLine,
        onToggleFavoriteTrek = viewModel::onToggleFavoriteTrek,
        onOpenBoardForStation = { stationId ->
            navigationBridge.requestBoardStation(stationId)
            onOpenBoardForStation(stationId)
        },
        onOpenBoardWithQuery = onOpenBoardWithQuery,
        onOpenLineDetail = onOpenLineDetail,
        onPlanFromPlace = { place ->
            navigationBridge.requestPlannerOrigin(place)
            onOpenTripPlanner()
        },
        onPlanToPlace = { place ->
            navigationBridge.requestPlannerDestination(place)
            onOpenTripPlanner()
        },
        onOpenTrekDetail = onOpenTrekDetail,
        language = language,
        onToggleLanguage = onToggleLanguage,
        onOpenHelp = onOpenHelp,
        onBackClick = onBackClick,
        onRequestExit = onRequestExit
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(
    uiState: FavoritesUiState,
    onToggleFavoriteStation: (String) -> Unit,
    onToggleFavoriteLine: (String) -> Unit,
    onToggleFavoriteTrek: (String) -> Unit,
    onOpenBoardForStation: (String) -> Unit,
    onOpenBoardWithQuery: (String) -> Unit,
    onOpenLineDetail: (String) -> Unit,
    onPlanFromPlace: (PlannerPlace) -> Unit,
    onPlanToPlace: (PlannerPlace) -> Unit,
    onOpenTrekDetail: (String) -> Unit,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var searchInput by rememberSaveable { mutableStateOf("") }
    var stationContextTarget by remember { mutableStateOf<FavoritesStationTarget?>(null) }
    var lineContextTarget by remember { mutableStateOf<FavoritesLineTarget?>(null) }
    var trekContextTarget by remember { mutableStateOf<Trek?>(null) }

    val favoriteStationTargets = remember(uiState.favoriteStationIds, uiState.stations, uiState.stationWeatherMap) {
        val stationById = uiState.stations.associateBy { it.id }
        val nodeById = TitsaIslandNetworkData.nodes.associateBy { it.id }
        uiState.favoriteStationIds.map { favId ->
            val st = stationById[favId]
            val node = nodeById[favId]
            when {
                st != null -> FavoritesStationTarget(
                    stationId = st.id,
                    name = st.stationName,
                    subtitle = localizeTransportText(st.subtitle ?: st.city, language),
                    weather = resolveWeatherForStation(st, uiState.stationWeatherMap),
                    isSelectableStation = true,
                    plannerPlace = stationConfigToPlannerPlace(st)
                )
                node != null -> FavoritesStationTarget(
                    stationId = node.id,
                    name = node.name,
                    subtitle = localizeTransportText(node.region, language),
                    weather = if (node.isTransferHub) uiState.stationWeatherMap[node.id] else null,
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
                else -> FavoritesStationTarget(
                    stationId = favId,
                    name = favId,
                    subtitle = tr(language, "Oblíbená stanice", "Favorite station"),
                    weather = uiState.stationWeatherMap[favId],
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

    val sortedFavoriteLines = remember(uiState.favoriteLines) {
        uiState.favoriteLines.sortedWith(
            compareBy(
                { TitsaBusLineFilter.naturalRouteSortKey(it).first },
                { TitsaBusLineFilter.naturalRouteSortKey(it).second }
            )
        )
    }

    fun showPlainTapHint() {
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
            Box {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = tr("Oblíbené a stanice", "Favorites & Stations"),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = tr("Stanice, linky TITSA a treky", "Stations, TITSA lines & treks"),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    },
                    navigationIcon = {
                        AppTopBarBackButton(
                            onClick = onBackClick,
                            tint = colors.textPrimary
                        )
                    },
                    actions = {
                        AppTopBarStandardActions(
                            language = language,
                            favoriteCount = uiState.totalCount,
                            onToggleLanguage = onToggleLanguage,
                            onOpenFavorites = { },
                            onOpenHelp = onOpenHelp,
                            onRequestExit = onRequestExit,
                            favoritesActive = true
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "search_jump_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchInput,
                            onValueChange = { searchInput = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            placeholder = { Text(tr("Zadejte stanici nebo linku…", "Enter stop or line…")) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchInput.isNotEmpty()) {
                                    IconButton(onClick = { searchInput = "" }) {
                                        Icon(
                                            Icons.Outlined.Clear,
                                            contentDescription = tr("Vymazat", "Clear")
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val q = searchInput.trim()
                                    if (q.isNotEmpty()) {
                                        focusManager.clearFocus()
                                        onOpenBoardWithQuery(q)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.boardSurface,
                                unfocusedContainerColor = colors.boardSurface,
                                focusedBorderColor = colors.accentAmber,
                                unfocusedBorderColor = colors.boardBorder,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            )
                        )
                        Button(
                            onClick = {
                                val q = searchInput.trim()
                                if (q.isNotEmpty()) {
                                    onOpenBoardWithQuery(q)
                                }
                            },
                            enabled = searchInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentAmber,
                                contentColor = colors.boardBackground
                            )
                        ) {
                            Text(tr("Přejít", "Go"))
                        }
                    }

                    Surface(
                        color = colors.boardSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.boardBorder)
                    ) {
                        Text(
                            text = tr(
                                "Prostý seznam: krátké klepnutí nepřepíná. Pro přechod vložte položku výše do vyhledávání nebo dlouze podržte prst.",
                                "Plain list: short tap does not navigate. Type an item in Search above or long-press a row."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            item(key = "header_fav_stations") {
                Text(
                    text = tr(
                        "OBLÍBENÉ STANICE (${favoriteStationTargets.size})",
                        "FAVORITE STATIONS (${favoriteStationTargets.size})"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentAmber
                )
            }
            if (favoriteStationTargets.isEmpty()) {
                item(key = "empty_fav_stations") {
                    Text(
                        text = tr(
                            "Zatím žádné oblíbené stanice. Dlouze podržte prst na libovolné stanici.",
                            "No favorite stations yet. Long-press any station to add it."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            } else {
                items(favoriteStationTargets, key = { "fav_st_${it.stationId}" }) { item ->
                    FavoritesStationRow(
                        target = item,
                        isFavorite = true,
                        onClick = ::showPlainTapHint,
                        onLongClick = { stationContextTarget = item }
                    )
                }
            }

            item(key = "header_fav_lines") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr(
                        "OBLÍBENÉ LINKY (${sortedFavoriteLines.size})",
                        "FAVORITE LINES (${sortedFavoriteLines.size})"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentAmber
                )
            }
            if (sortedFavoriteLines.isEmpty()) {
                item(key = "empty_fav_lines") {
                    Text(
                        text = tr(
                            "Zatím žádné oblíbené linky. Dlouze podržte prst na čísle linky.",
                            "No favorite lines yet. Long-press any bus line number."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            } else {
                items(sortedFavoriteLines, key = { "fav_line_$it" }) { line ->
                    val route = TitsaIslandNetworkData.fallbackBusRoutes.firstOrNull {
                        TitsaBusLineFilter.normalizeLineKey(it.shortName) ==
                            TitsaBusLineFilter.normalizeLineKey(line)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = ::showPlainTapHint,
                                onLongClick = {
                                    lineContextTarget = FavoritesLineTarget(
                                        lineNumber = line,
                                        longName = route?.longName
                                    )
                                }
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
                                text = route?.longName ?: tr("Linka TITSA $line", "TITSA Line $line"),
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

            item(key = "header_fav_treks") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr(
                        "OBLÍBENÉ TREKY (${uiState.favoriteTreks.size})",
                        "FAVORITE TREKS (${uiState.favoriteTreks.size})"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentAmber
                )
            }
            if (uiState.favoriteTreks.isEmpty()) {
                item(key = "empty_fav_treks") {
                    Text(
                        text = tr("Zatím žádné oblíbené treky.", "No favorite treks yet."),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            } else {
                items(uiState.favoriteTreks, key = { "fav_trek_${it.id}" }) { trek ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = ::showPlainTapHint,
                                onLongClick = { trekContextTarget = trek }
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
                            Icon(
                                imageVector = Icons.Rounded.Terrain,
                                contentDescription = null,
                                tint = colors.accentAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trek.localizedName(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = trek.trailCode.ifBlank { tr("Trek Tenerife", "Tenerife Trek") },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = tr("Oblíbený trek", "Favorite trek"),
                                tint = MaterialTheme.colorScheme.error,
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
                        "HLAVNÍ STANICE (T) (${uiState.stations.size})",
                        "MAIN STATIONS (T) (${uiState.stations.size})"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentAmber
                )
            }
            items(uiState.stations, key = { "main_st_${it.id}" }) { station ->
                val target = FavoritesStationTarget(
                    stationId = station.id,
                    name = station.stationName,
                    subtitle = localizeTransportText(station.subtitle ?: station.city, language),
                    weather = resolveWeatherForStation(station, uiState.stationWeatherMap),
                    isSelectableStation = true,
                    plannerPlace = stationConfigToPlannerPlace(station)
                )
                FavoritesStationRow(
                    target = target,
                    isFavorite = station.id in uiState.favoriteStationIds,
                    onClick = ::showPlainTapHint,
                    onLongClick = { stationContextTarget = target }
                )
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
            onOpenDepartures = if (target.isSelectableStation) {
                { onOpenBoardForStation(target.stationId) }
            } else {
                { onOpenBoardWithQuery(target.name) }
            },
            onInsertIntoSearch = { searchInput = target.name },
            onToggleFavorite = { onToggleFavoriteStation(target.stationId) },
            onPlanFromHere = { onPlanFromPlace(target.plannerPlace) },
            onPlanToHere = { onPlanToPlace(target.plannerPlace) }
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
            onOpenDepartures = { onOpenBoardWithQuery(target.lineNumber) },
            onOpenLineDetail = { onOpenLineDetail(target.lineNumber) },
            onInsertIntoSearch = { searchInput = target.lineNumber },
            onToggleFavorite = { onToggleFavoriteLine(target.lineNumber) }
        )
    }

    trekContextTarget?.let { trek ->
        AlertDialog(
            onDismissRequest = { trekContextTarget = null },
            title = { Text(trek.localizedName(language), style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            val id = trek.id
                            trekContextTarget = null
                            onOpenTrekDetail(id)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Terrain, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(tr("Otevřít detail treku", "Open trail details"), modifier = Modifier.weight(1f))
                        }
                    }
                    TextButton(
                        onClick = {
                            val id = trek.id
                            trekContextTarget = null
                            onToggleFavoriteTrek(id)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(tr("Odebrat z oblíbených", "Remove from favorites"), modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trekContextTarget = null }) {
                    Text(tr("Zavřít", "Close"))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoritesStationRow(
    target: FavoritesStationTarget,
    isFavorite: Boolean,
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
        border = BorderStroke(1.dp, colors.boardBorder)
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
                tint = colors.accentAmber,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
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
