package cz.tenerife.guide.feature.treks

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.TrekFilter
import cz.tenerife.guide.core.model.treks.TrekSortOption
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.EmptyStateView
import cz.tenerife.guide.core.ui.components.ErrorStateView
import cz.tenerife.guide.core.ui.components.LoadingStateView
import cz.tenerife.guide.core.ui.components.formatDistanceKm
import cz.tenerife.guide.core.ui.components.localizedLabel
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import kotlin.math.roundToInt

@Composable
fun TreksRouteScreen(
    onNavigateToDetail: (String) -> Unit,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    viewModel: TreksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddGpxDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TreksUiEffect.NavigateToDetail -> onNavigateToDetail(effect.trekId)
                is TreksUiEffect.CustomTrekAdded -> {
                    showAddGpxDialog = false
                    snackbarHostState.showSnackbar(
                        tr(
                            language,
                            "Trasa \"${effect.trekName}\" byla uložena.",
                            "Trail \"${effect.trekName}\" saved."
                        )
                    )
                }
                is TreksUiEffect.CustomTrekError -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    TreksScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        onAddCustomGpxClick = { showAddGpxDialog = true },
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

    if (showAddGpxDialog) {
        AddCustomTrekDialog(
            language = language,
            onDismiss = { showAddGpxDialog = false },
            onSave = { input ->
                viewModel.onEvent(TreksUiEvent.AddCustomTrek(input))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TreksScreen(
    uiState: TreksUiState,
    onEvent: (TreksUiEvent) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAddCustomGpxClick: () -> Unit = {},
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sortMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var sortByMyLocation by rememberSaveable { mutableStateOf(false) }
    var userGpsPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var locationNotice by remember { mutableStateOf<String?>(null) }

    val activeOrigin: GeoPoint? = when {
        demoModeEnabled -> TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ
        userGpsPoint != null -> userGpsPoint
        else -> null
    }

    fun resolveDeviceLocation() {
        val loc = TenerifeLocationHelper.getBestLastKnownLocation(context)
        if (loc != null) {
            userGpsPoint = loc
            sortByMyLocation = true
            locationNotice = if (TenerifeLocationHelper.isOnTenerife(loc)) {
                null
            } else {
                val distKm = TenerifeLocationHelper.distanceKm(loc, TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ).roundToInt()
                tr(
                    language,
                    "Nacházíte se mimo Tenerife (~$distKm km). Zapněte Demo režim pro výchozí polohu v Santa Cruz.",
                    "You are outside Tenerife (~$distKm km). Enable Demo Mode for a Santa Cruz starting point."
                )
            }
        } else {
            locationNotice = tr(
                language,
                "Poloha GPS není dostupná — můžete zapnout ukázkový Demo režim (Santa Cruz).",
                "GPS location unavailable — you can enable Demo Mode (Santa Cruz)."
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            resolveDeviceLocation()
        } else {
            locationNotice = tr(
                language,
                "Oprávnění polohy zamítnuto — zapněte Demo režim pro simulaci polohy na Tenerife.",
                "Location permission denied — enable Demo Mode to simulate Tenerife location."
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = tr("Treky Tenerife", "Tenerife Treks"),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = tr("Celé Tenerife · Offline", "All Tenerife · Offline"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    AppTopBarBackButton(onClick = onBackClick)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    if (uiState is TreksUiState.Success) {
                        IconButton(onClick = { onEvent(TreksUiEvent.ToggleHighContrast) }) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = tr("Vysoký kontrast na slunce", "High sunlight contrast"),
                                tint = if (uiState.highContrastEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = tr("Seřadit trasy", "Sort trails"),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                TrekSortOption.entries.forEach { option ->
                                    val selected = option == uiState.filter.sortOption
                                    DropdownMenuItem(
                                        text = { Text(text = option.localizedLabel(language)) },
                                        trailingIcon = {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null
                                                )
                                            }
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            onEvent(TreksUiEvent.SelectSort(option))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AppTopBarStandardActions(
                        language = language,
                        favoriteCount = favoriteCount,
                        onToggleLanguage = onToggleLanguage,
                        onOpenFavorites = onOpenFavorites,
                        onOpenHelp = onOpenHelp,
                        onRequestExit = onRequestExit
                    )
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            TreksUiState.Loading -> {
                LoadingStateView(modifier = Modifier.padding(innerPadding))
            }

            is TreksUiState.Error -> {
                ErrorStateView(
                    message = uiState.message,
                    onAction = { onEvent(TreksUiEvent.Retry) },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is TreksUiState.Success -> {
                val displayedTreks = remember(uiState.treks, sortByMyLocation, activeOrigin) {
                    if (sortByMyLocation && activeOrigin != null) {
                        uiState.treks.sortedBy {
                            TenerifeLocationHelper.distanceKm(activeOrigin, it.coordinates.start)
                        }
                    } else {
                        uiState.treks
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    FilterControlsBar(
                        filter = uiState.filter,
                        visibleCount = uiState.treks.size,
                        totalCount = uiState.totalAvailableCount,
                        language = language,
                        onEvent = onEvent
                    )

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (demoModeEnabled) {
                                    sortByMyLocation = !sortByMyLocation
                                } else {
                                    val existing = TenerifeLocationHelper.getBestLastKnownLocation(context)
                                    if (existing != null) {
                                        resolveDeviceLocation()
                                    } else {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Trasa z místa mé polohy",
                                    "Route from my location"
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        OutlinedButton(
                            onClick = onAddCustomGpxClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Přidat GPX trasu",
                                    "Add GPX trail"
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (demoModeEnabled) {
                            Text(
                                text = "Demo: Santa Cruz",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }

                    locationNotice?.let { notice ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        onToggleDemoMode(true)
                                        sortByMyLocation = true
                                        locationNotice = null
                                    }
                                ) {
                                    Text(tr("Zapnout Demo", "Enable Demo"))
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    )

                    if (displayedTreks.isEmpty()) {
                        EmptyStateView(
                            title = tr("Žádné trasy neodpovídají filtrům", "No trails match current filters"),
                            description = tr(
                                "Zkuste upravit oblast, typ trasy nebo zobrazit všechny trasy.",
                                "Try changing the region, route type, or reset filters."
                            ),
                            actionLabel = tr("Resetovat filtry", "Reset filters"),
                            onAction = { onEvent(TreksUiEvent.ResetFilters) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = displayedTreks,
                                key = { it.id }
                            ) { trek ->
                                val distKm = activeOrigin?.let {
                                    TenerifeLocationHelper.distanceKm(it, trek.coordinates.start)
                                }
                                TrekCard(
                                    trek = trek,
                                    isFavorite = trek.id in uiState.favoriteIds,
                                    distanceFromOriginKm = distKm,
                                    onClick = { onEvent(TreksUiEvent.OpenTrek(trek.id)) },
                                    onToggleFavorite = { onEvent(TreksUiEvent.ToggleFavorite(trek.id)) }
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
private fun FilterControlsBar(
    filter: TrekFilter,
    visibleCount: Int,
    totalCount: Int,
    language: AppLanguage,
    onEvent: (TreksUiEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RegionFilter.entries.forEach { region ->
                FilterChip(
                    selected = filter.region == region,
                    onClick = { onEvent(TreksUiEvent.SelectRegion(region)) },
                    label = { Text(text = region.localizedLabel(language)) }
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            RouteType.entries.forEach { routeType ->
                FilterChip(
                    selected = filter.routeType == routeType,
                    onClick = { onEvent(TreksUiEvent.ToggleRouteType(routeType)) },
                    label = { Text(text = routeType.localizedLabel(language)) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = filter.onlyTitsaAccessible,
                onClick = { onEvent(TreksUiEvent.ToggleTitsaOnly) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(text = "Bus TITSA") }
            )

            FilterChip(
                selected = filter.onlyFavorites,
                onClick = { onEvent(TreksUiEvent.ToggleFavoritesOnly) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(text = tr("Oblíbené", "Favorites")) }
            )

            Text(
                text = "• $visibleCount / $totalCount (${filter.sortOption.localizedLabel(language)})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
