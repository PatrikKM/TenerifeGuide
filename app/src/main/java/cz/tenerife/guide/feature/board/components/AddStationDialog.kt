package cz.tenerife.guide.feature.board.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import cz.tenerife.guide.core.data.transport.gtfs.StopSearchGroup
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
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        containerColor = colors.boardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddLocationAlt,
                    contentDescription = null,
                    tint = colors.accentAmber
                )
                Text(
                    text = "Přidat stanici z GTFS",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasGtfsData) {
                    Text(
                        text = "Pro vyhledávání všech zastávek na Tenerife nejprve stáhněte offline jízdní řády TITSA (GTFS).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { next ->
                            query = next
                            onSearchQueryChange(next)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Název zastávky, město nebo kód (min. 2 znaky)…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        query = ""
                                        onSearchQueryChange("")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = "Vymazat",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.boardSurfaceElevated,
                            unfocusedContainerColor = colors.boardSurfaceElevated,
                            focusedBorderColor = colors.accentAmber,
                            unfocusedBorderColor = colors.boardBorder,
                            cursorColor = colors.accentAmber,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )

                    when {
                        query.trim().length < 2 -> {
                            Text(
                                text = "Zadejte např. „Adeje“, „Candelaria“, „Icod“ nebo kód zastávky.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted
                            )
                        }
                        searchResults.isEmpty() -> {
                            Text(
                                text = "Žádná zastávka v lokální GTFS databázi neodpovídá dotazu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = searchResults,
                                    key = { it.primaryStop.stopId }
                                ) { group ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectStopGroup(group) },
                                        color = colors.boardSurfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, colors.boardBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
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
                                                "Oba směry (${group.stops.size} $stopWord) · TITSA ${group.allStopCodes.joinToString()}"
                                            } else {
                                                "Kód TITSA: ${group.allStopCodes.first()}" +
                                                    (group.primaryStop.platformCode?.let { " · Dársena $it" } ?: "")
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Zavřít", color = colors.accentAmber)
            }
        }
    )
}
