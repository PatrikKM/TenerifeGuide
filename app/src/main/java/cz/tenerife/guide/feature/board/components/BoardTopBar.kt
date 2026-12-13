package cz.tenerife.guide.feature.board.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarBrandIcon
import cz.tenerife.guide.core.ui.components.AppTopBarExitButton
import cz.tenerife.guide.core.ui.components.AppTopBarFavoritesButton
import cz.tenerife.guide.core.ui.components.AppTopBarHelpButton
import cz.tenerife.guide.core.ui.components.AppTopBarLanguageButton
import cz.tenerife.guide.core.ui.components.DataSourceBadge
import cz.tenerife.guide.core.ui.components.StationContextMenuDialog
import cz.tenerife.guide.core.ui.components.StationWeatherBadge
import cz.tenerife.guide.core.ui.components.resolveWeatherForStation
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.board.BoardChromeState

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BoardTopBar(
    chromeState: BoardChromeState,
    onSelectStation: (String) -> Unit,
    onAddStationClick: () -> Unit,
    onRefreshLiveClick: () -> Unit,
    onSyncGtfsClick: () -> Unit,
    onToggleHighContrast: () -> Unit,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onToggleFavoriteStation: (String) -> Unit = {},
    onInsertStationIntoSearch: (StationConfig) -> Unit = {},
    onPlanFromStation: ((StationConfig) -> Unit)? = null,
    onPlanToStation: ((StationConfig) -> Unit)? = null,
    modifier: Modifier = Modifier,
    extraActions: @Composable RowScope.() -> Unit = {}
) {
    val colors = TenerifeGuideTheme.colors
    var stationMenuExpanded by remember { mutableStateOf(false) }
    var actionsMenuExpanded by remember { mutableStateOf(false) }
    var contextStation by remember { mutableStateOf<StationConfig?>(null) }
    var showLongPressHint by remember { mutableStateOf(false) }
    val selectedWeather = remember(chromeState.selectedStation, chromeState.stationWeatherMap) {
        resolveWeatherForStation(chromeState.selectedStation, chromeState.stationWeatherMap)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.boardSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AppTopBarBackButton(
                    onClick = onBackClick,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(34.dp)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenHelp)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppTopBarBrandIcon(onClick = onOpenHelp)
                    Text(
                        text = tr("Tenerife Průvodce", "Tenerife Guide"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AppTopBarLanguageButton(
                    language = language,
                    onClick = onToggleLanguage
                )

                AppTopBarFavoritesButton(
                    favoriteCount = favoriteCount,
                    onClick = onOpenFavorites,
                    modifier = Modifier.size(34.dp)
                )

                AppTopBarHelpButton(
                    onClick = onOpenHelp,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(34.dp)
                )

                AppTopBarExitButton(
                    onClick = onRequestExit,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                StationSelectorButton(
                    selectedStation = chromeState.selectedStation,
                    weather = selectedWeather,
                    onClick = {
                        showLongPressHint = false
                        stationMenuExpanded = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                val dropdownWidth = (LocalConfiguration.current.screenWidthDp - 32).coerceAtLeast(280).dp
                DropdownMenu(
                    expanded = stationMenuExpanded,
                    onDismissRequest = { stationMenuExpanded = false },
                    modifier = Modifier
                        .background(colors.boardSurfaceElevated)
                        .width(dropdownWidth)
                ) {
                    Text(
                        text = if (showLongPressHint) {
                            tr(
                                "Podržte prst na stanici pro menu akcí nebo napište název do vyhledávání",
                                "Long-press a station for action menu or enter its name in search"
                            )
                        } else {
                            tr(
                                "Hlavní stanice (T) · dlouhý stisk otevře kontextové menu",
                                "Main stations (T) · long-press opens context menu"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showLongPressHint) colors.accentAmber else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    HorizontalDivider(color = colors.boardDivider)

                    chromeState.stations.forEach { station ->
                        val isSelected = station.id == chromeState.selectedStation.id
                        val isFavorite = station.id in chromeState.favoriteStationIds
                        val stationWeather = resolveWeatherForStation(station, chromeState.stationWeatherMap)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { showLongPressHint = true },
                                    onLongClick = {
                                        stationMenuExpanded = false
                                        contextStation = station
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = station.stationName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) colors.accentAmber else colors.textPrimary,
                                        softWrap = true,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isFavorite) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = tr("Oblíbená stanice", "Favorite station"),
                                            tint = colors.accentAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                val meta = if (station.titsaStopIds.isNotEmpty()) {
                                    "${station.city} · TITSA ${station.titsaStopIds.joinToString()}"
                                } else {
                                    station.city
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    softWrap = true
                                )
                            }
                            if (stationWeather != null) {
                                StationWeatherBadge(weather = stationWeather, compact = true)
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = colors.accentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.boardDivider)

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = tr("Přidat další stanici…", "Add another station…"),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentAmber
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AddLocationAlt,
                                contentDescription = null,
                                tint = colors.accentAmber
                            )
                        },
                        onClick = {
                            stationMenuExpanded = false
                            onAddStationClick()
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.boardSurfaceElevated)
                    .border(1.dp, colors.boardBorder, RoundedCornerShape(8.dp))
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = colors.accentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = chromeState.currentCanaryTimeFormatted,
                                style = BoardMonoStyles.clockLarge,
                                color = colors.accentAmber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        DataSourceBadge(
                            mode = chromeState.dataSourceMode,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        extraActions()

                        IconButton(
                            onClick = onToggleHighContrast,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = if (chromeState.highContrastEnabled) {
                                    tr("Vypnout vysoký kontrast na slunce", "Disable high sunlight contrast")
                                } else {
                                    tr("Zapnout vysoký kontrast na slunce", "Enable high sunlight contrast")
                                },
                                tint = if (chromeState.highContrastEnabled) {
                                    colors.accentAmber
                                } else {
                                    colors.textPrimary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onRefreshLiveClick,
                            enabled = !chromeState.isRefreshing,
                            modifier = Modifier.size(36.dp)
                        ) {
                            if (chromeState.isRefreshing) {
                                CircularProgressIndicator(
                                    color = colors.accentAmber,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = tr("Obnovit živá data", "Refresh live data"),
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { actionsMenuExpanded = true },
                                enabled = !chromeState.isRefreshing,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = tr("Další možnosti", "More options"),
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = actionsMenuExpanded,
                                onDismissRequest = { actionsMenuExpanded = false },
                                modifier = Modifier.background(colors.boardSurfaceElevated)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = tr(
                                                    "Aktualizovat jízdní řády GTFS",
                                                    "Update GTFS timetables"
                                                ),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.textPrimary
                                            )
                                            val subtitle = chromeState.gtfsLastUpdatedFormatted
                                                ?.let { tr("Naposledy: $it", "Last updated: $it") }
                                                ?: tr(
                                                    "Stáhnout offline databázi TITSA",
                                                    "Download offline TITSA database"
                                                )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudDownload,
                                            contentDescription = null,
                                            tint = colors.accentAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onSyncGtfsClick()
                                    }
                                )
                                HorizontalDivider(color = colors.boardDivider)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = tr("Přidat stanici z GTFS", "Add stop from GTFS"),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.AddLocationAlt,
                                            contentDescription = null,
                                            tint = colors.accentAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onAddStationClick()
                                    }
                                )
                            }
                        }
                    }
                }

                val statusDetails = buildList {
                    add("Atlantic/Canary · ${chromeState.currentCanaryDateFormatted}")
                    if (chromeState.dataSourceMode == DataSourceMode.LIVE_TITSA &&
                        chromeState.lastLiveUpdatedFormatted != null
                    ) {
                        add(tr("Živě: ${chromeState.lastLiveUpdatedFormatted}", "Live: ${chromeState.lastLiveUpdatedFormatted}"))
                    }
                    chromeState.gtfsLastUpdatedFormatted?.let { updatedText ->
                        add("GTFS: $updatedText")
                    }
                }
                Text(
                    text = statusDetails.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            GtfsSyncProgressBanner(syncState = chromeState.gtfsSyncState)
        }
    }

    contextStation?.let { station ->
        StationContextMenuDialog(
            stationName = station.stationName,
            subtitle = localizeTransportText(station.subtitle ?: station.city, language),
            weather = resolveWeatherForStation(station, chromeState.stationWeatherMap),
            isFavorite = station.id in chromeState.favoriteStationIds,
            onDismiss = { contextStation = null },
            onOpenDepartures = { onSelectStation(station.id) },
            onInsertIntoSearch = { onInsertStationIntoSearch(station) },
            onToggleFavorite = { onToggleFavoriteStation(station.id) },
            onPlanFromHere = onPlanFromStation?.let { cb -> { cb(station) } },
            onPlanToHere = onPlanToStation?.let { cb -> { cb(station) } }
        )
    }
}

@Composable
private fun GtfsSyncProgressBanner(
    syncState: GtfsSyncState
) {
    val colors = TenerifeGuideTheme.colors
    val isVisible = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing

    AnimatedVisibility(visible = isVisible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.boardSurfaceElevated)
                .border(1.dp, colors.accentAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = colors.accentAmber,
                    modifier = Modifier.size(18.dp)
                )
                val language = LocalAppLanguage.current
                val statusLabel = when (syncState) {
                    is GtfsSyncState.Downloading -> {
                        val pct = syncState.progressPercent
                        if (pct != null) {
                            tr(
                                "Stahování jízdních řádů TITSA… $pct %",
                                "Downloading TITSA timetables… $pct %"
                            )
                        } else {
                            val mb = syncState.bytesDownloaded / (1024.0 * 1024.0)
                            tr(
                                "Stahování jízdních řádů TITSA… %.1f MB".format(mb),
                                "Downloading TITSA timetables… %.1f MB".format(mb)
                            )
                        }
                    }
                    is GtfsSyncState.Importing -> {
                        val translatedStage = localizeTransportText(syncState.stageLabel, language)
                        if (syncState.processedRows > 0) {
                            "$translatedStage (${syncState.processedRows} ${tr("řádků", "rows")})"
                        } else {
                            translatedStage
                        }
                    }
                    else -> ""
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }

            when (syncState) {
                is GtfsSyncState.Downloading -> {
                    val pct = syncState.progressPercent
                    if (pct != null) {
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accentAmber,
                            trackColor = colors.boardBorder
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accentAmber,
                            trackColor = colors.boardBorder
                        )
                    }
                }
                is GtfsSyncState.Importing -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accentAmber,
                        trackColor = colors.boardBorder
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun StationSelectorButton(
    selectedStation: StationConfig,
    weather: StationWeatherInfo?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.boardSurfaceElevated)
            .border(1.dp, colors.boardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = colors.accentAmber,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = selectedStation.stationName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = localizeTransportText(
                    selectedStation.subtitle ?: selectedStation.city,
                    LocalAppLanguage.current
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
        }
        if (weather != null) {
            StationWeatherBadge(weather = weather, compact = true)
        }
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = tr("Vybrat stanici", "Select station"),
            tint = colors.textSecondary
        )
    }
}
