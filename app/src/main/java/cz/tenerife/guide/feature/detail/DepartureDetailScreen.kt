package cz.tenerife.guide.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.BoardEmptyView
import cz.tenerife.guide.core.ui.components.BoardErrorView
import cz.tenerife.guide.core.ui.components.BoardLoadingView
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.detail.components.DetailHeaderCard
import cz.tenerife.guide.feature.detail.components.RouteTimelineSection
import cz.tenerife.guide.feature.detail.components.UpcomingDeparturesSection

@Composable
fun DepartureDetailRouteScreen(
    onBackClick: () -> Unit,
    onReverseDirectionClick: (BoardLineLaunchRequest) -> Unit = {},
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    viewModel: DepartureDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DepartureDetailScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onReverseDirectionClick = onReverseDirectionClick,
        favoriteCount = favoriteCount,
        language = language,
        onToggleLanguage = onToggleLanguage,
        onOpenFavorites = onOpenFavorites,
        onOpenHelp = onOpenHelp,
        onRequestExit = onRequestExit,
        onRetryClick = viewModel::loadDetail,
        onToggleFavoriteClick = viewModel::onToggleFavoriteLine,
        onSelectUpcomingTrip = viewModel::onSelectUpcomingTrip,
        onResetToOriginalTrip = viewModel::onSelectOriginalTrip
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepartureDetailScreen(
    uiState: DepartureDetailUiState,
    onBackClick: () -> Unit,
    onReverseDirectionClick: (BoardLineLaunchRequest) -> Unit = {},
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onRetryClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit = {},
    onSelectUpcomingTrip: (String) -> Unit,
    onResetToOriginalTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val topBarTitle = when (uiState) {
        is DepartureDetailUiState.Success -> tr(
            "Linka ${uiState.detail.departure.lineNumber}",
            "Line ${uiState.detail.departure.lineNumber}"
        )
        else -> tr("Detail spoje", "Trip Detail")
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.boardBackground),
        containerColor = colors.boardBackground,
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = tr("Zpět na tabuli", "Back to board"),
                                tint = colors.textPrimary
                            )
                        }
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
            when (uiState) {
                is DepartureDetailUiState.Loading -> {
                    BoardLoadingView(message = tr("Načítám detail spoje…", "Loading trip details…"))
                }

                is DepartureDetailUiState.Empty -> {
                    BoardEmptyView(
                        title = tr("Spoj nebyl nalezen", "Trip not found"),
                        message = localizeTransportText(uiState.message, language),
                        actionLabel = tr("Zpět na tabuli", "Back to board"),
                        onActionClick = onBackClick
                    )
                }

                is DepartureDetailUiState.Error -> {
                    BoardErrorView(
                        message = localizeTransportText(uiState.message, language),
                        onRetry = onRetryClick
                    )
                }

                is DepartureDetailUiState.Success -> {
                    val detail = uiState.detail
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item(key = "header") {
                            DetailHeaderCard(
                                detail = detail,
                                currentCanaryTime = uiState.currentCanaryTime,
                                onReverseDirectionClick = {
                                    val lastStop = detail.activeStops.lastOrNull()
                                    val reverseOrigin = lastStop?.name?.takeIf { it.isNotBlank() }
                                        ?: detail.activeDestination
                                    val reverseOriginIds = lastStop
                                        ?.let { listOfNotNull(it.stopId, it.titsaStopCode.takeIf { c -> c.isNotBlank() }) }
                                        ?.distinct()
                                        .orEmpty()
                                    onReverseDirectionClick(
                                        BoardLineLaunchRequest(
                                            lineNumber = detail.departure.lineNumber,
                                            boardStopName = reverseOrigin,
                                            boardStopIds = reverseOriginIds,
                                            targetDestinationName = detail.departure.originStationName
                                        )
                                    )
                                },
                                headerActions = {
                                    IconButton(onClick = onToggleFavoriteClick) {
                                        Icon(
                                            imageVector = if (detail.departure.isFavorite) {
                                                Icons.Filled.Star
                                            } else {
                                                Icons.Outlined.StarOutline
                                            },
                                            contentDescription = if (detail.departure.isFavorite) {
                                                tr("Odebrat linku z oblíbených", "Remove line from favorites")
                                            } else {
                                                tr("Přidat linku do oblíbených", "Add line to favorites")
                                            },
                                            tint = if (detail.departure.isFavorite) colors.accentAmber else colors.textMuted
                                        )
                                    }
                                }
                            )
                        }

                        item(key = "timeline") {
                            RouteTimelineSection(
                                activeTripId = detail.activeTripId,
                                stops = detail.activeStops,
                                lineColorHex = detail.departure.lineColorHex,
                                delayMinutes = detail.activeDelayMinutes
                            )
                        }

                        item(key = "upcoming") {
                            UpcomingDeparturesSection(
                                lineNumber = detail.departure.lineNumber,
                                upcomingTrips = detail.upcomingTrips,
                                activeTripId = detail.activeTripId,
                                isShowingOriginalTrip = detail.isShowingOriginalTrip,
                                isLastTripOfDay = detail.isLastTripOfDay,
                                currentCanaryTime = uiState.currentCanaryTime,
                                onSelectTrip = onSelectUpcomingTrip,
                                onResetToOriginalTrip = onResetToOriginalTrip
                            )
                        }
                    }
                }
            }
        }
    }
}
