package cz.tenerife.guide.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.BuyMeACoffeeButton
import cz.tenerife.guide.core.ui.components.DemoModeBanner
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalSelectLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.localizedLabel
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SettingsRouteScreen(
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.errorEvents.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = localizeTransportText(message, language),
                actionLabel = tr(language, "Opakovat", "Retry"),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onSyncGtfsNow()
            } else {
                viewModel.onDismissSyncError()
            }
        }
    }

    SettingsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectThemeMode = viewModel::onSelectThemeMode,
        onToggleHighContrast = viewModel::onToggleHighContrast,
        onToggleAutoNavigateDefault = viewModel::onToggleAutoNavigateDefault,
        onSyncGtfsNow = viewModel::onSyncGtfsNow,
        onToggleAutoWifiSync = viewModel::onToggleAutoGtfsWifiSync,
        onSelectLiveInterval = viewModel::onSelectLiveRefreshInterval,
        onRemoveCustomStation = viewModel::onRemoveCustomStation,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onToggleHighContrast: (Boolean) -> Unit = {},
    onToggleAutoNavigateDefault: (Boolean) -> Unit = {},
    onSyncGtfsNow: () -> Unit,
    onToggleAutoWifiSync: (Boolean) -> Unit,
    onSelectLiveInterval: (LiveRefreshInterval) -> Unit,
    onRemoveCustomStation: (String) -> Unit,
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
    val colors = TenerifeGuideTheme.colors
    val isSyncing = uiState.gtfsSyncState is GtfsSyncState.Downloading ||
        uiState.gtfsSyncState is GtfsSyncState.Importing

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
                    containerColor = colors.statusMajorDelayContainer,
                    contentColor = colors.textPrimary,
                    actionColor = colors.accentAmber
                )
            }
        },
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Text(
                            text = tr("Nastavení", "Settings"),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "language_and_demo_card") {
                SettingsSectionCard(
                    title = tr("Jazyk a Demo režim", "Language & Demo Mode")
                ) {
                    Text(
                        text = tr("Jazyk aplikace", "App language"),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val selectLanguage = LocalSelectLanguage.current
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { entry ->
                            val selected = language == entry
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selectLanguage != null) {
                                        selectLanguage(entry)
                                    } else if (!selected) {
                                        onToggleLanguage()
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${entry.flag} ${entry.label}",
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

                    Spacer(modifier = Modifier.height(14.dp))
                    DemoModeBanner(
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode
                    )
                }
            }

            item(key = "appearance_card") {
                SettingsSectionCard(title = tr("Vzhled a čitelnost", "Appearance & Readability")) {
                    Text(
                        text = tr("Barevný motiv aplikace", "App color theme"),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = uiState.themeMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectThemeMode(mode) },
                                label = {
                                    Text(
                                        text = mode.localizedLabel(language),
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

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = colors.boardDivider)
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = tr("Vysoký kontrast na slunce", "High sunlight contrast"),
                        subtitle = tr(
                            "Zvýrazní písmo, okraje i odjezdové štítky v celé aplikaci pro přímé horské slunce.",
                            "Boosts typography contrast, borders, and departure badges for bright mountain sun."
                        ),
                        checked = uiState.highContrastEnabled,
                        onCheckedChange = onToggleHighContrast
                    )
                }
            }

            item(key = "treks_mapy_card") {
                SettingsSectionCard(title = tr("Treky a navigace v Mapy.com", "Treks & Mapy.com Navigation")) {
                    SettingsSwitchRow(
                        title = tr("Rovnou spustit navigaci v Mapy.com", "Auto-start Mapy.com navigation"),
                        subtitle = tr(
                            "Výchozí přepínač v detailu trasy (přidá parametr navigate=true do odkazu).",
                            "Default toggle in trail detail (appends navigate=true to the Mapy.com URL)."
                        ),
                        checked = uiState.autoNavigateDefault,
                        onCheckedChange = onToggleAutoNavigateDefault
                    )
                }
            }

            item(key = "gtfs_card") {
                SettingsSectionCard(title = tr("Databáze jízdních řádů (GTFS)", "Timetable Database (GTFS)")) {
                    if (uiState.hasGtfsData) {
                        Text(
                            text = tr(
                                "Naposledy aktualizováno: ${uiState.gtfsLastUpdatedFormatted ?: "—"}",
                                "Last updated: ${uiState.gtfsLastUpdatedFormatted ?: "—"}"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatBox(
                                label = tr("ZASTÁVKY", "STOPS"),
                                value = uiState.stopsCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StatBox(
                                label = tr("LINKY", "ROUTES"),
                                value = uiState.routesCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StatBox(
                                label = tr("SPOJE", "TRIPS"),
                                value = uiState.tripsCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = tr(
                                "Lokální GTFS databáze zatím neobsahuje žádná data TITSA.",
                                "The local GTFS database does not contain any TITSA data yet."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    if (isSyncing) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val progressText = when (val s = uiState.gtfsSyncState) {
                            is GtfsSyncState.Downloading -> s.progressPercent?.let {
                                tr("Stahování jízdních řádů TITSA… $it %", "Downloading TITSA timetables… $it %")
                            } ?: tr("Stahování jízdních řádů TITSA…", "Downloading TITSA timetables…")
                            is GtfsSyncState.Importing -> "${localizeTransportText(s.stageLabel, language)} (${s.processedRows} ${tr("řádků", "rows")})"
                            GtfsSyncState.Idle, is GtfsSyncState.Success, is GtfsSyncState.Error -> ""
                        }
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentAmber
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accentAmber,
                            trackColor = colors.boardBorder
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onSyncGtfsNow,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentAmber,
                            contentColor = colors.boardBackground
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDownload,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = if (isSyncing) {
                                tr("Probíhá aktualizace…", "Updating…")
                            } else {
                                tr("Aktualizovat jízdní řády nyní", "Update timetables now")
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            item(key = "background_sync_card") {
                SettingsSectionCard(title = tr("Automatická aktualizace GTFS", "Automatic GTFS Updates")) {
                    SettingsSwitchRow(
                        title = tr("Aktualizovat na pozadí přes Wi-Fi", "Update in background over Wi-Fi"),
                        subtitle = tr(
                            "Jednou za 7 dní při připojení k neomezené Wi-Fi a dostatečné baterii.",
                            "Every 7 days when connected to unmetered Wi-Fi with sufficient battery."
                        ),
                        checked = uiState.autoGtfsWifiSyncEnabled,
                        onCheckedChange = onToggleAutoWifiSync
                    )
                }
            }

            item(key = "live_interval_card") {
                SettingsSectionCard(title = tr("Interval obnovování živých odjezdů", "Live Departures Refresh Interval")) {
                    Text(
                        text = tr(
                            "Určuje, jak často se při zobrazené tabuli stahují aktuální odpočty z webu TITSA.",
                            "Sets how often live countdowns are fetched from TITSA while viewing the board."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveRefreshInterval.entries.forEach { interval ->
                            val selected = uiState.liveRefreshInterval == interval
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLiveInterval(interval) },
                                label = {
                                    Text(
                                        text = interval.localizedLabel(language),
                                        style = BoardMonoStyles.platformNumber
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
            }

            item(key = "custom_stations_card") {
                SettingsSectionCard(title = tr("Vlastní přidané stanice", "Custom Saved Stops")) {
                    if (uiState.customStations.isEmpty()) {
                        Text(
                            text = tr(
                                "Zatím jste nepřidali žádnou vlastní zastávku. Přidat ji můžete v přepínači stanic na odjezdové tabuli.",
                                "No custom stops added yet. You can add one from the station selector on the Departure Board."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.customStations.forEach { station ->
                                CustomStationRow(
                                    station = station,
                                    onRemoveClick = { onRemoveCustomStation(station.id) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "support_author_card") {
                SettingsSectionCard(
                    title = tr("Podpora a nápověda", "Support & Documentation")
                ) {
                    Text(
                        text = tr(
                            "Aplikace Tenerife Průvodce je zcela zdarma, bez reklam a bez placených API.",
                            "Tenerife Guide is completely free, ad-free, and uses zero paid APIs."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BuyMeACoffeeButton()
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenHelp,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.boardSurfaceElevated,
                            contentColor = colors.textPrimary
                        )
                    ) {
                        Text(
                            text = tr("Otevřít README / Nápovědu (?)", "Open README / Help (?)"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            item(key = "exit_app_card") {
                SettingsSectionCard(title = tr("Ukončení aplikace", "Exit application")) {
                    Text(
                        text = tr(
                            "Bezpečně ukončí aplikaci Tenerife Průvodce a uzavře všechny otevřené panely.",
                            "Cleanly closes Tenerife Guide and all open panels."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestExit,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(
                            text = tr("Korektně ukončit aplikaci", "Cleanly exit app"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.boardBackground,
                checkedTrackColor = colors.accentAmber,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.boardSurfaceElevated
            )
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.accentAmber
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.boardSurfaceElevated)
            .border(1.dp, colors.boardBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.departureTime,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun CustomStationRow(
    station: StationConfig,
    onRemoveClick: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.boardSurfaceElevated)
            .border(1.dp, colors.boardBorder, RoundedCornerShape(10.dp))
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.stationName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            Text(
                text = "TITSA ${station.titsaStopIds.joinToString()}",
                style = BoardMonoStyles.platformNumber,
                color = colors.textSecondary
            )
        }
        IconButton(onClick = onRemoveClick) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = tr("Odebrat stanici ${station.stationName}", "Remove stop ${station.stationName}"),
                tint = colors.statusMajorDelay
            )
        }
    }
}
