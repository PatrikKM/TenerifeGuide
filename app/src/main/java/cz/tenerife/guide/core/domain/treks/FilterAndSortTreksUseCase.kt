package cz.tenerife.guide.core.domain.treks

import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekFilter
import cz.tenerife.guide.core.model.treks.TrekRegion
import cz.tenerife.guide.core.model.treks.TrekSortOption
import javax.inject.Inject

/**
 * Applies active region, route type, TITSA, favorite filters and sorting criteria to the trek list.
 */
class FilterAndSortTreksUseCase @Inject constructor() {

    operator fun invoke(
        treks: List<Trek>,
        filter: TrekFilter,
        favoriteIds: Set<String>
    ): List<Trek> {
        val filtered = treks.filter { trek ->
            val matchesRegion = when (filter.region) {
                RegionFilter.ANAGA -> trek.region == TrekRegion.ANAGA
                RegionFilter.LOS_GIGANTES -> trek.region == TrekRegion.LOS_GIGANTES
                RegionFilter.ALL -> true
                RegionFilter.OTHER -> trek.region != TrekRegion.ANAGA
            }
            val matchesType = filter.routeType == null || trek.routeType == filter.routeType
            val matchesTitsa = !filter.onlyTitsaAccessible || trek.titsaAccessible
            val matchesFavorite = !filter.onlyFavorites || trek.id in favoriteIds

            matchesRegion && matchesType && matchesTitsa && matchesFavorite
        }

        return when (filter.sortOption) {
            TrekSortOption.DEFAULT -> filtered
            TrekSortOption.DISTANCE_ASC -> filtered.sortedBy { it.distanceKm }
            TrekSortOption.DISTANCE_DESC -> filtered.sortedByDescending { it.distanceKm }
            TrekSortOption.ELEVATION_ASC -> filtered.sortedBy { it.elevationGainM }
            TrekSortOption.ELEVATION_DESC -> filtered.sortedByDescending { it.elevationGainM }
            TrekSortOption.DIFFICULTY_ASC -> filtered.sortedWith(
                compareBy<Trek> { it.difficulty.sortRank }.thenBy { it.distanceKm }
            )
            TrekSortOption.DIFFICULTY_DESC -> filtered.sortedWith(
                compareByDescending<Trek> { it.difficulty.sortRank }.thenByDescending { it.distanceKm }
            )
        }
    }
}
