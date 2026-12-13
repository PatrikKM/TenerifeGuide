package cz.tenerife.guide.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.ui.components.ExitAppConfirmDialog
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.board.DepartureBoardRouteScreen
import cz.tenerife.guide.feature.detail.DepartureDetailRouteScreen
import cz.tenerife.guide.feature.favorites.FavoritesRouteScreen
import cz.tenerife.guide.feature.help.ReadmeScreen
import cz.tenerife.guide.feature.lines.TitsaLinesRouteScreen
import cz.tenerife.guide.feature.lines.TripPlannerRouteScreen
import cz.tenerife.guide.feature.settings.SettingsRouteScreen
import cz.tenerife.guide.feature.trek_detail.TrekDetailRouteScreen
import cz.tenerife.guide.feature.treks.TreksRouteScreen

@Composable
fun AppNavHost(
    navigationBridge: TransitNavigationBridge,
    favoriteCount: Int = 0,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit = {},
    demoModeEnabled: Boolean = false,
    onToggleDemoMode: (Boolean) -> Unit = {},
    onExitApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelItems = TopLevelDestination.items
    val showBottomBar = topLevelItems.any { item ->
        currentDestination?.route?.startsWith(item.routeClassName) == true
    }
    val tabHistory = remember { NavigationBackHistory<Any>(DepartureBoardRoute) }
    var externalBoardSearchReturnTarget by remember { mutableStateOf<Any?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    val colors = TenerifeGuideTheme.colors

    fun navigateToTopLevel(
        route: Any,
        recordInHistory: Boolean = true
    ) {
        if (recordInHistory) {
            tabHistory.push(route)
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openFavoritesScreen() {
        val favoritesRouteName = FavoritesRoute::class.qualifiedName.orEmpty()
        if (currentDestination?.route?.startsWith(favoritesRouteName) == true) return
        navController.navigate(FavoritesRoute) {
            launchSingleTop = true
        }
    }

    fun openHelpReadmeScreen() {
        val helpRouteName = HelpReadmeRoute::class.qualifiedName.orEmpty()
        if (currentDestination?.route?.startsWith(helpRouteName) == true) return
        navController.navigate(HelpReadmeRoute) {
            launchSingleTop = true
        }
    }

    fun navigateToBoardWithLine(
        lineNumber: String,
        returnTarget: Any? = null
    ) {
        externalBoardSearchReturnTarget = returnTarget
        navigationBridge.requestBoardLineFilter(lineNumber)
        navigateToTopLevel(DepartureBoardRoute, recordInHistory = returnTarget == null)
    }

    fun navigateToBoardWithRequest(
        request: BoardLineLaunchRequest,
        returnTarget: Any? = null
    ) {
        externalBoardSearchReturnTarget = returnTarget
        navigationBridge.requestBoardLineDepartures(request)
        navigateToTopLevel(DepartureBoardRoute, recordInHistory = returnTarget == null)
    }

    fun handleBackNavigation() {
        if (!showBottomBar) {
            if (!navController.popBackStack()) {
                navigateToTopLevel(tabHistory.current, recordInHistory = false)
            }
            return
        }
        val previous = tabHistory.popBack()
        if (previous != null) {
            navigateToTopLevel(previous, recordInHistory = false)
        }
    }

    fun handleReturnFromExternalBoardSearch() {
        val target = externalBoardSearchReturnTarget
        externalBoardSearchReturnTarget = null
        when (target) {
            is FavoritesRoute -> openFavoritesScreen()
            is TitsaLineInspectRoute -> navController.navigate(target) { launchSingleTop = true }
            is DepartureDetailRoute -> navController.navigate(target) { launchSingleTop = true }
            else -> handleBackNavigation()
        }
    }

    // Intercept system hardware/gesture Back on top-level tabs so Back only traverses real history
    // and never exits the application unexpectedly.
    BackHandler(enabled = showBottomBar) {
        handleBackNavigation()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = colors.boardDivider)
                    NavigationBar(
                        containerColor = colors.boardSurface,
                        contentColor = colors.textPrimary
                    ) {
                        topLevelItems.forEach { destination ->
                            val selected = currentDestination?.route
                                ?.startsWith(destination.routeClassName) == true
                            val labelText = destination.localizedLabel(language)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = labelText
                                    )
                                },
                                label = {
                                    Text(
                                        text = labelText,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accentAmber,
                                    selectedTextColor = colors.accentAmber,
                                    indicatorColor = colors.accentAmberContainer,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = DepartureBoardRoute
            ) {
                composable<DepartureBoardRoute> {
                    DepartureBoardRouteScreen(
                        navigationBridge = navigationBridge,
                        onDepartureClick = { stationId, departureId ->
                            navController.navigate(
                                DepartureDetailRoute(
                                    stationId = stationId,
                                    departureId = departureId
                                )
                            ) {
                                launchSingleTop = true
                            }
                        },
                        onOpenLineDetail = { lineNumber ->
                            navController.navigate(TitsaLineInspectRoute(lineNumber = lineNumber)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenTripPlanner = {
                            navigateToTopLevel(TripPlannerRoute)
                        },
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onReturnFromExternalSearch = ::handleReturnFromExternalBoardSearch,
                        onClearExternalSearchReturn = { externalBoardSearchReturnTarget = null },
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<DepartureDetailRoute> { entry ->
                    val detailRoute = entry.toRoute<DepartureDetailRoute>()
                    DepartureDetailRouteScreen(
                        onBackClick = ::handleBackNavigation,
                        onReverseDirectionClick = { request ->
                            navigateToBoardWithRequest(
                                request = request,
                                returnTarget = detailRoute
                            )
                        },
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<TripPlannerRoute> {
                    TripPlannerRouteScreen(
                        navigationBridge = navigationBridge,
                        onOpenLineDetail = { lineNumber ->
                            navController.navigate(TitsaLineInspectRoute(lineNumber = lineNumber)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenLineOnBoard = { request ->
                            navigateToBoardWithRequest(request)
                        },
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<TitsaLinesRoute> {
                    TitsaLinesRouteScreen(
                        showBackButton = false,
                        initialLineNumber = null,
                        navigationBridge = navigationBridge,
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true },
                        onOpenTripPlanner = {
                            navigateToTopLevel(TripPlannerRoute)
                        },
                        onOpenLineOnBoard = { request ->
                            navigateToBoardWithRequest(request)
                        }
                    )
                }

                composable<TitsaLineInspectRoute> { entry ->
                    val route = entry.toRoute<TitsaLineInspectRoute>()
                    TitsaLinesRouteScreen(
                        showBackButton = true,
                        initialLineNumber = route.lineNumber,
                        navigationBridge = navigationBridge,
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true },
                        onOpenTripPlanner = {
                            navigateToTopLevel(TripPlannerRoute)
                        },
                        onOpenLineOnBoard = { request ->
                            navigateToBoardWithRequest(
                                request = request,
                                returnTarget = TitsaLineInspectRoute(lineNumber = route.lineNumber)
                            )
                        }
                    )
                }

                composable<TreksRoute> {
                    TreksRouteScreen(
                        onNavigateToDetail = { trekId ->
                            navController.navigate(TrekDetailRoute(trekId = trekId)) {
                                launchSingleTop = true
                            }
                        },
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<TrekDetailRoute> {
                    TrekDetailRouteScreen(
                        onNavigateBack = ::handleBackNavigation,
                        onNavigateToTitsaLine = { lineNumber ->
                            navController.navigate(TitsaLineInspectRoute(lineNumber = lineNumber)) {
                                launchSingleTop = true
                            }
                        },
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<SettingsRoute> {
                    SettingsRouteScreen(
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<FavoritesRoute> {
                    FavoritesRouteScreen(
                        navigationBridge = navigationBridge,
                        onOpenBoardForStation = {
                            navigateToTopLevel(DepartureBoardRoute)
                        },
                        onOpenBoardWithQuery = { query ->
                            navigateToBoardWithLine(query, returnTarget = FavoritesRoute)
                        },
                        onOpenLineDetail = { lineNumber ->
                            navController.navigate(TitsaLineInspectRoute(lineNumber = lineNumber)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenTripPlanner = {
                            navigateToTopLevel(TripPlannerRoute)
                        },
                        onOpenTrekDetail = { trekId ->
                            navController.navigate(TrekDetailRoute(trekId = trekId)) {
                                launchSingleTop = true
                            }
                        },
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        onOpenHelp = ::openHelpReadmeScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true }
                    )
                }

                composable<HelpReadmeRoute> {
                    ReadmeScreen(
                        favoriteCount = favoriteCount,
                        language = language,
                        onToggleLanguage = onToggleLanguage,
                        demoModeEnabled = demoModeEnabled,
                        onToggleDemoMode = onToggleDemoMode,
                        onOpenFavorites = ::openFavoritesScreen,
                        onBackClick = ::handleBackNavigation,
                        onRequestExit = { showExitDialog = true }
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        ExitAppConfirmDialog(
            onDismiss = { showExitDialog = false },
            onConfirmExit = {
                showExitDialog = false
                onExitApp()
            }
        )
    }
}
