package cz.tenerife.guide.feature.board.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.gtfs.StopSearchGroup
import cz.tenerife.guide.core.ui.components.FullscreenSearchDialog
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme

@Composable
fun AddStationDialog(
    hasGtfsData: Boolean,
    searchResults: List<StopSearchGroup>,
    onSearchQueryChange: (String) -> Unit,
    onSelectStopGroup: (StopSearchGroup) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TenerifeGuideTheme.colors
    var query by rememberSaveable { mutableStateOf("") }

    FullscreenSearchDialog(
        query = query,
        onQueryChange = { next ->
            query = next
            onSearchQueryChange(next)
        },
        onClearQuery = {
            query = ""
            onSearchQueryChange("")
        },
        placeholder = tr(
            "Přidat stanici z GTFS (název, obec, kód)…",
            "Add GTFS stop (name, town, code)…"
        ),
        subtitle = tr(
            "Vyberte libovolnou zastávku TITSA pro připnutí na tabuli odjezdů",
            "Select any TITSA bus stop to pin to the departure board"
        ),
        autoFocus = hasGtfsData,
        onBackClick = onDismiss
    ) {
        when {
            !hasGtfsData -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = colors.boardSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.boardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddLocationAlt,
                                contentDescription = null,
                                tint = colors.accentAmber,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = tr("Chybí offline data GTFS", "Offline GTFS data missing"),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = tr(
                                    "Pro vyhledávání všech zastávek na Tenerife nejprve stáhněte offline jízdní řády TITSA (GTFS).",
                                    "To search all Tenerife bus stops, please download the offline TITSA timetables (GTFS) first."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            query.trim().length < 2 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = tr(
                            "Zadejte alespoň 2 znaky – např. „Adeje“, „Candelaria“, „Icod“, „Punta del Hidalgo“ nebo kód zastávky.",
                            "Enter at least 2 characters — e.g. \"Adeje\", \"Candelaria\", \"Icod\", \"Punta del Hidalgo\" or a stop code."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            searchResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tr(
                            "Žádná zastávka v lokální GTFS databázi neodpovídá dotazu.",
                            "No stops in the local GTFS database match your query."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = searchResults,
                        key = { it.primaryStop.stopId }
                    ) { group ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectStopGroup(group) },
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
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = colors.accentAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        softWrap = true,
                                        maxLines = Int.MAX_VALUE
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val subtitle = if (group.isBidirectional) {
                                        val stopWord = if (group.stops.size in 2..4) {
                                            "zastávky"
                                        } else {
                                            "zastávek"
                                        }
                                        tr(
                                            "Oba směry (${group.stops.size} $stopWord) · TITSA ${group.allStopCodes.joinToString()}",
                                            "Both directions (${group.stops.size} stops) · TITSA ${group.allStopCodes.joinToString()}"
                                        )
                                    } else {
                                        tr("Kód TITSA", "TITSA code") + ": ${group.allStopCodes.first()}" +
                                            (group.primaryStop.platformCode?.let { tr(" · Dársena $it", " · Bay $it") } ?: "")
                                    }
                                    Text(
                                        text = subtitle,
                                        style = BoardMonoStyles.platformNumber,
                                        color = colors.accentAmber,
                                        softWrap = true,
                                        maxLines = Int.MAX_VALUE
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
