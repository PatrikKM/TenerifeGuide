package cz.tenerife.guide.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DepartureBoard
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData

private val STATION_TO_NODE_ID = mapOf(
    DefaultStationRegistry.SANTA_CRUZ_ID to "santa_cruz",
    DefaultStationRegistry.PUERTO_DE_LA_CRUZ_ID to "puerto_cruz",
    DefaultStationRegistry.LA_LAGUNA_ID to "la_laguna",
    DefaultStationRegistry.COSTA_ADEJE_ID to "costa_adeje",
    DefaultStationRegistry.LOS_CRISTIANOS_ID to "los_cristianos",
    DefaultStationRegistry.AEROPUERTO_SUR_ID to "tfs",
    DefaultStationRegistry.AEROPUERTO_NORTE_ID to "tfn"
)

/**
 * Converts a [StationConfig] into a [PlannerPlace] suitable for the `Od–Do` trip planner.
 */
fun stationConfigToPlannerPlace(station: StationConfig): PlannerPlace {
    val nodeId = STATION_TO_NODE_ID[station.id]
    val node = nodeId?.let { id -> TitsaIslandNetworkData.nodes.firstOrNull { it.id == id } }
    return PlannerPlace(
        id = "station_${station.id}",
        name = station.stationName,
        subtitle = station.subtitle ?: station.city,
        stopIds = station.titsaStopIds,
        nodeId = node?.id,
        x = node?.x,
        y = node?.y
    )
}

/**
 * Resolves `(T)` weather information for a [StationConfig] if it represents a transfer hub.
 */
fun resolveWeatherForStation(
    station: StationConfig,
    weatherMap: Map<String, StationWeatherInfo>
): StationWeatherInfo? {
    weatherMap[station.id]?.let { return it }
    val hub = TenerifeStationWeatherProvider.TRANSFER_HUBS.firstOrNull { profile ->
        profile.keywords.any { kw -> TitsaTextMatcher.matches(station.stationName, kw) }
    } ?: return null
    return weatherMap[hub.hubKey]
}

/**
 * Context menu opened on long-press over a station, `(T)` hub, or favorite station entry.
 */
@Composable
fun StationContextMenuDialog(
    stationName: String,
    subtitle: String?,
    weather: StationWeatherInfo?,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onOpenDepartures: (() -> Unit)? = null,
    onInsertIntoSearch: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onPlanFromHere: (() -> Unit)? = null,
    onPlanToHere: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stationName,
                    style = MaterialTheme.typography.titleMedium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = localizeTransportText(subtitle, LocalAppLanguage.current),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (weather != null) {
                    StationWeatherBadge(
                        weather = weather,
                        compact = false,
                        showConditionText = true
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (onOpenDepartures != null) {
                    ContextActionItem(
                        icon = Icons.Outlined.DepartureBoard,
                        label = tr("Přejít na odjezdy stanice", "Open station departures"),
                        onClick = {
                            onDismiss()
                            onOpenDepartures()
                        }
                    )
                }
                if (onInsertIntoSearch != null) {
                    ContextActionItem(
                        icon = Icons.Outlined.Search,
                        label = tr("Vložit do vyhledávacího pole", "Insert into search box"),
                        onClick = {
                            onDismiss()
                            onInsertIntoSearch()
                        }
                    )
                }
                HorizontalDivider()
                ContextActionItem(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    label = if (isFavorite) {
                        tr("Odebrat stanici z oblíbených", "Remove station from favorites")
                    } else {
                        tr("Přidat stanici do oblíbených", "Add station to favorites")
                    },
                    onClick = {
                        onDismiss()
                        onToggleFavorite()
                    }
                )
                if (onPlanFromHere != null || onPlanToHere != null) {
                    HorizontalDivider()
                }
                if (onPlanFromHere != null) {
                    ContextActionItem(
                        icon = Icons.AutoMirrored.Rounded.AltRoute,
                        label = tr("Plánovat trasu Odtud (Od–Do)", "Plan route From here (From–To)"),
                        onClick = {
                            onDismiss()
                            onPlanFromHere()
                        }
                    )
                }
                if (onPlanToHere != null) {
                    ContextActionItem(
                        icon = Icons.AutoMirrored.Rounded.AltRoute,
                        label = tr("Plánovat trasu Sem (Od–Do)", "Plan route To here (From–To)"),
                        onClick = {
                            onDismiss()
                            onPlanToHere()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Zavřít", "Close"))
            }
        }
    )
}

/**
 * Context menu opened on long-press over a bus line number badge or favorite line entry.
 */
@Composable
fun LineContextMenuDialog(
    lineNumber: String,
    routeLongName: String?,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onOpenDepartures: (() -> Unit)? = null,
    onOpenLineDetail: (() -> Unit)? = null,
    onInsertIntoSearch: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tr("Linka $lineNumber", "Line $lineNumber"),
                    style = MaterialTheme.typography.titleMedium
                )
                if (!routeLongName.isNullOrBlank()) {
                    Text(
                        text = routeLongName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (onOpenDepartures != null) {
                    ContextActionItem(
                        icon = Icons.Outlined.DepartureBoard,
                        label = tr("Přejít na odjezdy linky $lineNumber", "Open departures for line $lineNumber"),
                        onClick = {
                            onDismiss()
                            onOpenDepartures()
                        }
                    )
                }
                if (onOpenLineDetail != null) {
                    ContextActionItem(
                        icon = Icons.Outlined.Map,
                        label = tr("Zobrazit trasu a diagram linky", "View route & line diagram"),
                        onClick = {
                            onDismiss()
                            onOpenLineDetail()
                        }
                    )
                }
                if (onInsertIntoSearch != null) {
                    ContextActionItem(
                        icon = Icons.Outlined.Search,
                        label = tr("Vložit do vyhledávacího pole", "Insert into search box"),
                        onClick = {
                            onDismiss()
                            onInsertIntoSearch()
                        }
                    )
                }
                HorizontalDivider()
                ContextActionItem(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    label = if (isFavorite) {
                        tr("Odebrat linku z oblíbených", "Remove line from favorites")
                    } else {
                        tr("Přidat linku do oblíbených", "Add line to favorites")
                    },
                    onClick = {
                        onDismiss()
                        onToggleFavorite()
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Zavřít", "Close"))
            }
        }
    )
}

@Composable
private fun ContextActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
