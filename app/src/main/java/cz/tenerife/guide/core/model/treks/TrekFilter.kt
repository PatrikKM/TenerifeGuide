package cz.tenerife.guide.core.model.treks

/**
 * High-level area filter shown in the main trek list; defaults to [ANAGA].
 */
enum class RegionFilter {
    ANAGA,
    LOS_GIGANTES,
    ALL,
    OTHER
}

/**
 * Sorting criteria available for the trek list.
 */
enum class TrekSortOption {
    DEFAULT,
    DISTANCE_ASC,
    DISTANCE_DESC,
    ELEVATION_ASC,
    ELEVATION_DESC,
    DIFFICULTY_ASC,
    DIFFICULTY_DESC
}

/**
 * Active filter and sort parameters for querying treks in the UI.
 */
data class TrekFilter(
    val region: RegionFilter = RegionFilter.ANAGA,
    val routeType: RouteType? = null,
    val onlyTitsaAccessible: Boolean = false,
    val onlyFavorites: Boolean = false,
    val sortOption: TrekSortOption = TrekSortOption.DEFAULT
) {
    val hasCustomFilters: Boolean
        get() = region != RegionFilter.ANAGA ||
            routeType != null ||
            onlyTitsaAccessible ||
            onlyFavorites ||
            sortOption != TrekSortOption.DEFAULT
}
