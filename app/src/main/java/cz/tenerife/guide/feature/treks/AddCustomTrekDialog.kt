package cz.tenerife.guide.feature.treks

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cz.tenerife.guide.core.data.treks.gpx.GpxParser
import cz.tenerife.guide.core.data.treks.gpx.ParsedGpxTrack
import cz.tenerife.guide.core.data.treks.source.CustomTrekDataSource
import cz.tenerife.guide.core.domain.treks.DurationFormatter
import cz.tenerife.guide.core.model.treks.NewCustomTrekInput
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.TrekDifficulty
import cz.tenerife.guide.core.model.treks.TrekRegion
import cz.tenerife.guide.core.ui.components.formatDistanceKm
import cz.tenerife.guide.core.ui.components.localizedLabel
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fullscreen dialog allowing users to import a local `.gpx` file, review parsed metrics,
 * name and describe the trail, and save it offline into the Treks catalog.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddCustomTrekDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (NewCustomTrekInput) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var gpxXmlContent by remember { mutableStateOf<String?>(null) }
    var parsedGpx by remember { mutableStateOf<ParsedGpxTrack?>(null) }
    var gpxErrorMessage by remember { mutableStateOf<String?>(null) }
    var isReadingFile by remember { mutableStateOf(false) }

    var trailName by rememberSaveable { mutableStateOf("") }
    var trailDescription by rememberSaveable { mutableStateOf("") }
    var startPointName by rememberSaveable { mutableStateOf("") }
    var endPointName by rememberSaveable { mutableStateOf("") }
    var titsaLinesRaw by rememberSaveable { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf(TrekRegion.ANAGA) }
    var selectedRouteType by remember { mutableStateOf(RouteType.ONE_WAY) }
    var selectedDifficulty by remember { mutableStateOf(TrekDifficulty.MODERATE) }

    val canSave = parsedGpx != null && gpxXmlContent != null && trailName.isNotBlank() && !isReadingFile

    fun submitSave() {
        val track = parsedGpx ?: return
        val xml = gpxXmlContent ?: return
        if (trailName.isBlank()) return
        val lines = titsaLinesRaw
            .split(',', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        onSave(
            NewCustomTrekInput(
                name = trailName.trim(),
                description = trailDescription.trim(),
                startPointName = startPointName.trim(),
                endPointName = endPointName.trim(),
                region = selectedRegion,
                routeType = selectedRouteType,
                difficulty = selectedDifficulty,
                titsaBusLines = lines,
                gpxXmlContent = xml,
                parsedGpx = track
            )
        )
    }

    val gpxPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isReadingFile = true
        gpxErrorMessage = null
        scope.launch {
            val loadResult = withContext(Dispatchers.IO) {
                CustomTrekDataSource.readGpxFromUri(context.contentResolver, uri).mapCatching { (fileName, xml) ->
                    val parsed = GpxParser.parse(xml).getOrThrow()
                    Triple(fileName, xml, parsed)
                }
            }
            isReadingFile = false
            loadResult
                .onSuccess { (fileName, xml, parsed) ->
                    selectedFileName = fileName
                    gpxXmlContent = xml
                    parsedGpx = parsed
                    gpxErrorMessage = null
                    val fallbackFromFile = fileName
                        .substringBeforeLast('.')
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                    if (trailName.isBlank()) {
                        trailName = parsed.suggestedName ?: fallbackFromFile
                    }
                    if (trailDescription.isBlank() && !parsed.suggestedDescription.isNullOrBlank()) {
                        trailDescription = parsed.suggestedDescription
                    }
                    selectedRegion = parsed.suggestedRegion
                    selectedRouteType = parsed.routeType
                    selectedDifficulty = parsed.difficulty
                }
                .onFailure { err ->
                    parsedGpx = null
                    gpxXmlContent = null
                    gpxErrorMessage = err.message ?: tr(
                        language,
                        "Soubor se nepodařilo načíst jako platné GPX.",
                        "Failed to parse the selected file as valid GPX."
                    )
                }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = tr(language, "Přidat vlastní GPX trasu", "Add custom GPX trail"),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr(language, "Zavřít", "Close")
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = ::submitSave,
                            enabled = canSave
                        ) {
                            Text(tr(language, "Uložit", "Save"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = tr(
                        language,
                        "Vyberte soubor .gpx z telefonu, upravte název a popis a uložte trasu offline mezi treky.",
                        "Choose a .gpx file from your device, edit the trail name and description, and save it offline."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { gpxPickerLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isReadingFile,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isReadingFile -> tr(language, "Načítám GPX...", "Reading GPX...")
                            selectedFileName != null -> tr(
                                language,
                                "Změnit soubor .gpx (${selectedFileName})",
                                "Change .gpx file (${selectedFileName})"
                            )
                            else -> tr(language, "Vybrat soubor .gpx", "Choose .gpx file")
                        }
                    )
                }

                gpxErrorMessage?.let { errorMsg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                parsedGpx?.let { track ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr(
                                        language,
                                        "GPX načteno (${track.pointCount} bodů)",
                                        "GPX loaded (${track.pointCount} points)"
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = tr(
                                    language,
                                    "Délka: ${formatDistanceKm(track.distanceKm)}  ·  Převýšení: +${track.elevationGainM} m  ·  Čas: ${DurationFormatter.format(track.estimatedDurationMinutes)}",
                                    "Distance: ${formatDistanceKm(track.distanceKm)}  ·  Gain: +${track.elevationGainM} m  ·  Duration: ${DurationFormatter.format(track.estimatedDurationMinutes)}"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = trailName,
                    onValueChange = { trailName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(tr(language, "Název trasy *", "Trail name *"))
                    },
                    placeholder = {
                        Text(tr(language, "Např. Vyhlídka Roque de Taborno", "E.g. Roque de Taborno Viewpoint"))
                    }
                )

                OutlinedTextField(
                    value = trailDescription,
                    onValueChange = { trailDescription = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    label = {
                        Text(tr(language, "Popis trasy", "Trail description"))
                    },
                    placeholder = {
                        Text(
                            tr(
                                language,
                                "Charakter cesty, vyhlídky, terén, voda po cestě nebo doporučení...",
                                "Trail character, viewpoints, terrain, water sources or tips..."
                            )
                        )
                    }
                )

                OutlinedTextField(
                    value = startPointName,
                    onValueChange = { startPointName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(tr(language, "Startovní místo (volitelné)", "Start point (optional)"))
                    }
                )

                OutlinedTextField(
                    value = endPointName,
                    onValueChange = { endPointName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(tr(language, "Cílové místo (volitelné)", "End point (optional)"))
                    }
                )

                OutlinedTextField(
                    value = titsaLinesRaw,
                    onValueChange = { titsaLinesRaw = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(tr(language, "Autobusy TITSA (volitelné, např. 076, 946)", "TITSA bus lines (optional, e.g. 076, 946)"))
                    }
                )

                Text(
                    text = tr(language, "Oblast", "Region"),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrekRegion.entries.forEach { region ->
                        FilterChip(
                            selected = selectedRegion == region,
                            onClick = { selectedRegion = region },
                            label = { Text(region.localizedLabel(language)) }
                        )
                    }
                }

                Text(
                    text = tr(language, "Typ trasy", "Route type"),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RouteType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedRouteType == type,
                            onClick = { selectedRouteType = type },
                            label = { Text(type.localizedLabel(language)) }
                        )
                    }
                }

                Text(
                    text = tr(language, "Náročnost", "Difficulty"),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrekDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = selectedDifficulty == diff,
                            onClick = { selectedDifficulty = diff },
                            label = { Text(diff.localizedLabel(language)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = ::submitSave,
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Text(tr(language, "Uložit trasu", "Save trail"))
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
