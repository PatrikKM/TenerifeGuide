package cz.tenerife.guide.feature.trek_detail

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.domain.treks.DurationFormatter
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.DifficultyBadge
import cz.tenerife.guide.core.ui.components.ErrorStateView
import cz.tenerife.guide.core.ui.components.FieldWarningBox
import cz.tenerife.guide.core.ui.components.LoadingStateView
import cz.tenerife.guide.core.ui.components.PermitFreeBadge
import cz.tenerife.guide.core.ui.components.PermitRequiredBadge
import cz.tenerife.guide.core.ui.components.TitsaLinePill
import cz.tenerife.guide.core.ui.components.TrailCodeBadge
import cz.tenerife.guide.core.ui.components.formatDistanceKm
import cz.tenerife.guide.core.ui.components.localizedLabel
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TrekDetailRouteScreen(
    onNavigateBack: () -> Unit,
    onNavigateToTitsaLine: (String) -> Unit,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onToggleDemoMode: (Boolean) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    viewModel: TrekDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingMapyUrlForInstallPrompt by remember { mutableStateOf<String?>(null) }
    var outsideTenerifeDistanceKm by remember { mutableStateOf<Int?>(null) }
    var gpsUnavailablePrompt by remember { mutableStateOf(false) }
    var confirmDeleteCustomTrek by remember { mutableStateOf(false) }

    fun launchExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = tr(
                        language,
                        "Nelze otevřít odkaz: v zařízení chybí Mapy.com i webový prohlížeč.",
                        "Cannot open URL: neither Mapy.com nor a web browser is installed."
                    )
                )
            }
        }
    }

    fun openMapyUrlSmart(url: String) {
        if (TenerifeLocationHelper.isMapyComInstalled(context)) {
            launchExternalUrl(url)
        } else {
            pendingMapyUrlForInstallPrompt = url
        }
    }

    fun startRouteFromLocationNow() {
        val state = uiState as? TrekDetailUiState.Success ?: return
        if (state.demoModeEnabled) {
            val url = viewModel.buildRouteFromOriginUrl(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ)
                ?: return
            openMapyUrlSmart(url)
            return
        }
        val loc = TenerifeLocationHelper.getBestLastKnownLocation(context)
        if (loc == null) {
            gpsUnavailablePrompt = true
            return
        }
        if (TenerifeLocationHelper.isOnTenerife(loc)) {
            val url = viewModel.buildRouteFromOriginUrl(loc) ?: return
            openMapyUrlSmart(url)
        } else {
            outsideTenerifeDistanceKm = TenerifeLocationHelper
                .distanceKm(loc, state.trek.coordinates.start)
                .roundToInt()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            startRouteFromLocationNow()
        } else {
            gpsUnavailablePrompt = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TrekDetailUiEffect.NavigateBack -> onNavigateBack()

                is TrekDetailUiEffect.OpenExternalUrl -> {
                    openMapyUrlSmart(effect.url)
                }

                is TrekDetailUiEffect.CopyUrlToClipboard -> {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText(
                            tr(language, "Trasa v Mapy.com", "Mapy.com route"),
                            effect.url
                        )
                    )
                    snackbarHostState.showSnackbar(
                        message = tr(
                            language,
                            "Odkaz na trasu v Mapy.com byl zkopírován do schránky.",
                            "Mapy.com route link copied to clipboard."
                        )
                    )
                }

                is TrekDetailUiEffect.NavigateToTitsaLine -> {
                    onNavigateToTitsaLine(effect.lineNumber)
                }

                is TrekDetailUiEffect.CustomTrekDeleted -> {
                    Toast.makeText(
                        context,
                        tr(
                            language,
                            "Trasa \"${effect.trekName}\" byla smazána.",
                            "Trail \"${effect.trekName}\" was deleted."
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                    onNavigateBack()
                }

                is TrekDetailUiEffect.CustomTrekDeleteError -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    TrekDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        isMapyInstalled = TenerifeLocationHelper.isMapyComInstalled(context),
        favoriteCount = favoriteCount,
        language = language,
        onToggleLanguage = onToggleLanguage,
        onOpenFavorites = onOpenFavorites,
        onOpenHelp = onOpenHelp,
        onRequestExit = onRequestExit,
        onRouteFromMyLocationClick = {
            val state = uiState as? TrekDetailUiState.Success ?: return@TrekDetailScreen
            if (state.demoModeEnabled || TenerifeLocationHelper.getBestLastKnownLocation(context) != null) {
                startRouteFromLocationNow()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        },
        onDownloadMapyComClick = {
            launchExternalUrl(TenerifeLocationHelper.MAPY_COM_PLAY_STORE_URL)
        },
        onOpenPermitPortalClick = { portalUrl ->
            launchExternalUrl(portalUrl)
        },
        onDeleteCustomTrekClick = {
            confirmDeleteCustomTrek = true
        },
        onEvent = viewModel::onEvent
    )

    if (confirmDeleteCustomTrek) {
        val currentName = (uiState as? TrekDetailUiState.Success)
            ?.trek
            ?.localizedName(language)
            .orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDeleteCustomTrek = false },
            title = {
                Text(
                    text = tr(language, "Smazat vlastní trasu?", "Delete custom trail?"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        language,
                        "Opravdu chcete trvale odstranit vlastní GPX trasu \"$currentName\" z tohoto zařízení?",
                        "Permanently delete custom GPX trail \"$currentName\" from this device?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteCustomTrek = false
                        viewModel.onEvent(TrekDetailUiEvent.DeleteCustomTrek)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(tr(language, "Smazat", "Delete"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCustomTrek = false }) {
                    Text(tr(language, "Zrušit", "Cancel"))
                }
            }
        )
    }

    pendingMapyUrlForInstallPrompt?.let { pendingUrl ->
        AlertDialog(
            onDismissRequest = { pendingMapyUrlForInstallPrompt = null },
            title = {
                Text(
                    text = tr("Vyžadováno stažení Mapy.com", "Mapy.com Download Recommended"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Pro plnohodnotné turistické mapy Tenerife a offline vedení po stezkách je nutné stáhnout bezplatnou aplikaci Mapy.com z Google Play. Chcete ji stáhnout, nebo trasu otevřít v prohlížeči?",
                        "For full Tenerife outdoor trails and offline guidance, please download the free Mapy.com app from Google Play. Download Mapy.com or open in browser?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingMapyUrlForInstallPrompt = null
                        launchExternalUrl(TenerifeLocationHelper.MAPY_COM_PLAY_STORE_URL)
                    }
                ) {
                    Text(tr("Stáhnout Mapy.com", "Download Mapy.com"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingMapyUrlForInstallPrompt = null
                        launchExternalUrl(pendingUrl)
                    }
                ) {
                    Text(tr("Otevřít v prohlížeči", "Open in browser"))
                }
            }
        )
    }

    outsideTenerifeDistanceKm?.let { distKm ->
        AlertDialog(
            onDismissRequest = { outsideTenerifeDistanceKm = null },
            title = {
                Text(
                    text = tr("Jste mimo ostrov Tenerife", "You are outside Tenerife"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Vaše aktuální GPS poloha je přibližně $distKm km od startu trasy mimo ostrov Tenerife.\n\nPro vyzkoušení trasy z místa polohy na ostrově zapněte ukázkový Demo režim (výchozí bod Santa Cruz de Tenerife), nebo otevřete samotnou trasu treku.",
                        "Your current GPS location is about $distKm km away outside Tenerife.\n\nTo preview routing from an island position, turn on Showcase Demo Mode (Santa Cruz starting point), or open the trail route directly."
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        outsideTenerifeDistanceKm = null
                        onToggleDemoMode(true)
                        viewModel.buildRouteFromOriginUrl(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ)?.let {
                            openMapyUrlSmart(it)
                        }
                    }
                ) {
                    Text(tr("Zapnout Demo (Santa Cruz)", "Enable Demo (Santa Cruz)"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        outsideTenerifeDistanceKm = null
                        viewModel.onEvent(TrekDetailUiEvent.OpenInMapyCom)
                    }
                ) {
                    Text(tr("Otevřít jen trasu", "Open trail only"))
                }
            }
        )
    }

    if (gpsUnavailablePrompt) {
        AlertDialog(
            onDismissRequest = { gpsUnavailablePrompt = false },
            title = {
                Text(
                    text = tr("GPS poloha nedostupná", "GPS location unavailable"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = tr(
                        "Nepodařilo se získat aktuální GPS polohu zařízení. Zapněte ukázkový Demo režim (Santa Cruz), nebo otevřete trasu přímo.",
                        "Could not read device GPS location. Enable Showcase Demo Mode (Santa Cruz) or open the trail directly."
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        gpsUnavailablePrompt = false
                        onToggleDemoMode(true)
                        viewModel.buildRouteFromOriginUrl(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ)?.let {
                            openMapyUrlSmart(it)
                        }
                    }
                ) {
                    Text(tr("Zapnout Demo (Santa Cruz)", "Enable Demo (Santa Cruz)"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        gpsUnavailablePrompt = false
                        viewModel.onEvent(TrekDetailUiEvent.OpenInMapyCom)
                    }
                ) {
                    Text(tr("Otevřít trasu treku", "Open trail route"))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrekDetailScreen(
    uiState: TrekDetailUiState,
    snackbarHostState: SnackbarHostState,
    isMapyInstalled: Boolean = true,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onRouteFromMyLocationClick: () -> Unit = {},
    onDownloadMapyComClick: () -> Unit = {},
    onOpenPermitPortalClick: (String) -> Unit = {},
    onDeleteCustomTrekClick: () -> Unit = {},
    onEvent: (TrekDetailUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = tr("Detail trasy", "Trail Detail"),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(TrekDetailUiEvent.NavigateBack) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Zpět na seznam tras", "Back to trails list")
                        )
                    }
                },
                actions = {
                    if (uiState is TrekDetailUiState.Success) {
                        IconButton(onClick = { onEvent(TrekDetailUiEvent.ToggleFavorite) }) {
                            Icon(
                                imageVector = if (uiState.isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = if (uiState.isFavorite) {
                                    tr("Odebrat z oblíbených", "Remove from favorites")
                                } else {
                                    tr("Přidat do oblíbených", "Add to favorites")
                                },
                                tint = if (uiState.isFavorite) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        when (uiState) {
            TrekDetailUiState.Loading -> {
                LoadingStateView(modifier = Modifier.padding(innerPadding))
            }

            is TrekDetailUiState.Error -> {
                ErrorStateView(
                    message = uiState.message,
                    actionLabel = tr("Zpět na seznam", "Back to list"),
                    onAction = { onEvent(TrekDetailUiEvent.NavigateBack) },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is TrekDetailUiState.Success -> {
                val trek = uiState.trek
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (trek.permitFree) {
                            PermitFreeBadge()
                        } else {
                            PermitRequiredBadge()
                        }
                        TrailCodeBadge(text = trek.trailCode)
                        TrailCodeBadge(
                            text = trek.region.localizedLabel(language),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        DifficultyBadge(difficulty = trek.difficulty)
                        if (trek.isUserCustom) {
                            TrailCodeBadge(
                                text = tr("Vlastní GPX", "Custom GPX"),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        } else {
                            trek.gpxSource?.let { source ->
                                TrailCodeBadge(
                                    text = source,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (!trek.permitFree) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isMascaPermit = trek.permitNote?.contains(
                                    "caminobarrancodemasca.com",
                                    ignoreCase = true
                                ) == true
                                val permitPortalUrl = if (isMascaPermit) {
                                    TenerifeLocationHelper.MASCA_PERMIT_URL
                                } else {
                                    TenerifeLocationHelper.TENERIFE_ON_URL
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = tr(
                                            "NUTNÝ PERMIT K VSTUPU (${trek.region.localizedLabel(language)})",
                                            "MANDATORY TRAIL PERMIT (${trek.region.localizedLabel(language)})"
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = trek.localizedPermitNote(language)
                                        ?: tr(
                                            "POZOR: Zóna s omezeným vstupem, nutný permit zdarma přes Tenerife ON.",
                                            "WARNING: Restricted reserve area, free permit via Tenerife ON required."
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                OutlinedButton(
                                    onClick = { onOpenPermitPortalClick(permitPortalUrl) },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                ) {
                                    Text(
                                        if (isMascaPermit) {
                                            tr(
                                                "Otevřít caminobarrancodemasca.com",
                                                "Open caminobarrancodemasca.com"
                                            )
                                        } else {
                                            tr("Otevřít portál Tenerife ON", "Open Tenerife ON portal")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = trek.localizedName(language),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = trek.localizedDescription(language),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    MapyActionCard(
                        trek = trek,
                        autoNavigate = uiState.autoNavigate,
                        demoModeEnabled = uiState.demoModeEnabled,
                        isMapyInstalled = isMapyInstalled,
                        onSetAutoNavigate = { enabled ->
                            onEvent(TrekDetailUiEvent.SetAutoNavigate(enabled))
                        },
                        onOpenInMapyCom = { onEvent(TrekDetailUiEvent.OpenInMapyCom) },
                        onRouteFromMyLocation = onRouteFromMyLocationClick,
                        onDownloadMapyComClick = onDownloadMapyComClick,
                        onCopyMapyUrl = { onEvent(TrekDetailUiEvent.CopyMapyUrl) }
                    )

                    TechnicalSpecsCard(trek = trek)

                    TitsaTransportCard(
                        trek = trek,
                        onOpenLine = { line ->
                            onEvent(TrekDetailUiEvent.OpenTitsaLine(line))
                        }
                    )

                    FieldWarningBox(warnings = trek.localizedFieldWarnings(language))

                    if (trek.isUserCustom) {
                        OutlinedButton(
                            onClick = onDeleteCustomTrekClick,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr("Smazat vlastní trasu", "Delete custom trail"))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun MapyActionCard(
    trek: Trek,
    autoNavigate: Boolean,
    demoModeEnabled: Boolean,
    isMapyInstalled: Boolean,
    onSetAutoNavigate: (Boolean) -> Unit,
    onOpenInMapyCom: () -> Unit,
    onRouteFromMyLocation: () -> Unit,
    onDownloadMapyComClick: () -> Unit,
    onCopyMapyUrl: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = tr("Rovnou spustit navigaci", "Start turn-by-turn navigation"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tr("Přidá parametr navigate=true do Mapy.com", "Appends navigate=true parameter to Mapy.com"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = autoNavigate,
                    onCheckedChange = onSetAutoNavigate
                )
            }

            Button(
                onClick = onOpenInMapyCom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Otevřít trasu v Mapy.com", "Open trail in Mapy.com"),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onRouteFromMyLocation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (demoModeEnabled) {
                        tr("Trasa z mé polohy (Demo: Santa Cruz)", "Route from my location (Demo: Santa Cruz)")
                    } else {
                        tr("Trasa z místa mé polohy", "Route from my current location")
                    }
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMapyInstalled) {
                            tr(
                                "Mapy.com nainstalováno ✓ — pro použití v horách bez signálu si v Mapy.com stáhněte offline mapu Kanárských ostrovů.",
                                "Mapy.com installed ✓ — download the Canary Islands offline map inside Mapy.com before hiking."
                            )
                        } else {
                            tr(
                                "Nutné stažení Mapy.com: Pro zobrazení turistické mapy Tenerife a navigaci po stezkách si stáhněte bezplatnou aplikaci Mapy.com.",
                                "Mapy.com download required: For Tenerife outdoor trail maps & offline guidance, download the free Mapy.com app."
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isMapyInstalled) {
                        TextButton(
                            onClick = onDownloadMapyComClick,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Stáhnout Mapy.com (Google Play)", "Download Mapy.com (Google Play)"))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onCopyMapyUrl,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = tr("Zkopírovat odkaz do schránky", "Copy route link to clipboard"))
            }

            val gpxLabel = trek.gpxFile?.let { " • $it" }.orEmpty()
            Text(
                text = tr(
                    "Profil Pěší turistika • ${trek.coordinates.waypoints.size} průjezdních bodů$gpxLabel",
                    "Outdoor hiking • ${trek.coordinates.waypoints.size} waypoints$gpxLabel"
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TechnicalSpecsCard(trek: Trek) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val language = LocalAppLanguage.current
            Text(
                text = tr("Technické parametry trasy", "Technical trail parameters"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SpecRow(label = tr("Délka", "Distance"), value = formatDistanceKm(trek.distanceKm))
            SpecRow(label = tr("Nastoupané metry", "Elevation gain"), value = "+${trek.elevationGainM} m")
            SpecRow(
                label = tr("Odhadovaný čas", "Estimated duration"),
                value = DurationFormatter.format(trek.estimatedDurationMinutes)
            )
            SpecRow(label = tr("Náročnost", "Difficulty"), value = trek.difficulty.localizedLabel(language))
            SpecRow(label = tr("Typ trasy", "Route type"), value = trek.routeType.localizedLabel(language))

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            SpecRow(label = tr("Výchozí bod", "Start point"), value = trek.localizedStartPoint(language))
            SpecRow(label = tr("Cílový bod", "End point"), value = trek.localizedEndPoint(language))
            if (!trek.gpxFile.isNullOrBlank()) {
                SpecRow(label = "Offline GPX", value = trek.gpxFile)
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TitsaTransportCard(
    trek: Trek,
    onOpenLine: (String) -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsBus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr("Autobusy TITSA", "TITSA Buses"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val language = LocalAppLanguage.current
            if (trek.titsaBusLines.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    trek.titsaBusLines.forEach { line ->
                        TitsaLinePill(
                            lineNumber = line,
                            onClick = { onOpenLine(line) }
                        )
                    }
                }
                Text(
                    text = tr(
                        "Klepnutím na číslo linky otevřete její trasu a zastávky TITSA",
                        "Tap a bus line number to view its route and TITSA stops"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = trek.localizedTitsaAccessNotes(language),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
