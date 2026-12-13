package cz.tenerife.guide.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import kotlinx.serialization.Serializable

/**
 * Top-level tab destinations in the 5-tab bottom NavigationBar.
 */
@Serializable
data object DepartureBoardRoute

@Serializable
data object TripPlannerRoute

@Serializable
data object TitsaLinesRoute

@Serializable
data object TreksRoute

@Serializable
data object SettingsRoute

/**
 * Detail & utility routes (bottom navigation bar is hidden on these screens).
 */
@Serializable
data class DepartureDetailRoute(
    val stationId: String,
    val departureId: String
)

@Serializable
data class TrekDetailRoute(val trekId: String)

@Serializable
data class TitsaLineInspectRoute(val lineNumber: String)

@Serializable
data object FavoritesRoute

@Serializable
data object HelpReadmeRoute

data class TopLevelDestination(
    val route: Any,
    val label: String,
    val englishLabel: String,
    val icon: ImageVector,
    val routeClassName: String
) {
    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.EN) englishLabel else label

    companion object {
        val items: List<TopLevelDestination> = listOf(
            TopLevelDestination(
                route = DepartureBoardRoute,
                label = "Odjezdy",
                englishLabel = "Departures",
                icon = Icons.Rounded.DirectionsBus,
                routeClassName = DepartureBoardRoute::class.qualifiedName.orEmpty()
            ),
            TopLevelDestination(
                route = TripPlannerRoute,
                label = "Od–Do",
                englishLabel = "From–To",
                icon = Icons.AutoMirrored.Rounded.AltRoute,
                routeClassName = TripPlannerRoute::class.qualifiedName.orEmpty()
            ),
            TopLevelDestination(
                route = TitsaLinesRoute,
                label = "Linky",
                englishLabel = "Lines",
                icon = Icons.Rounded.Map,
                routeClassName = TitsaLinesRoute::class.qualifiedName.orEmpty()
            ),
            TopLevelDestination(
                route = TreksRoute,
                label = "Treky",
                englishLabel = "Treks",
                icon = Icons.Rounded.Hiking,
                routeClassName = TreksRoute::class.qualifiedName.orEmpty()
            ),
            TopLevelDestination(
                route = SettingsRoute,
                label = "Nastavení",
                englishLabel = "Settings",
                icon = Icons.Rounded.Settings,
                routeClassName = SettingsRoute::class.qualifiedName.orEmpty()
            )
        )
    }
}
