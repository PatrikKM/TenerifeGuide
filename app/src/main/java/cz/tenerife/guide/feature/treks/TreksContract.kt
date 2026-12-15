package cz.tenerife.guide.feature.treks

import cz.tenerife.guide.core.model.treks.NewCustomTrekInput
import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekFilter
import cz.tenerife.guide.core.model.treks.TrekSortOption

sealed interface TreksUiState {
    data object Loading : TreksUiState

    data class Success(
        val treks: List<Trek>,
        val totalAvailableCount: Int,
        val filter: TrekFilter,
        val favoriteIds: Set<String>,
        val highContrastEnabled: Boolean
    ) : TreksUiState

    data class Error(val message: String) : TreksUiState
}

sealed interface TreksUiEvent {
    data class SelectRegion(val region: RegionFilter) : TreksUiEvent
    data class ToggleRouteType(val routeType: RouteType) : TreksUiEvent
    data object ToggleTitsaOnly : TreksUiEvent
    data object ToggleFavoritesOnly : TreksUiEvent
    data class SelectSort(val sortOption: TrekSortOption) : TreksUiEvent
    data object ResetFilters : TreksUiEvent
    data class ToggleFavorite(val trekId: String) : TreksUiEvent
    data object ToggleHighContrast : TreksUiEvent
    data class OpenTrek(val trekId: String) : TreksUiEvent
    data class AddCustomTrek(val input: NewCustomTrekInput) : TreksUiEvent
    data object Retry : TreksUiEvent
}

sealed interface TreksUiEffect {
    data class NavigateToDetail(val trekId: String) : TreksUiEffect
    data class CustomTrekAdded(val trekName: String) : TreksUiEffect
    data class CustomTrekError(val message: String) : TreksUiEffect
}
