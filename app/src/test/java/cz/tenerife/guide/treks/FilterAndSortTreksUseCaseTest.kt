package cz.tenerife.guide.treks

import cz.tenerife.guide.core.domain.treks.FilterAndSortTreksUseCase
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import cz.tenerife.guide.core.model.treks.TrekDifficulty
import cz.tenerife.guide.core.model.treks.TrekFilter
import cz.tenerife.guide.core.model.treks.TrekRegion
import cz.tenerife.guide.core.model.treks.TrekSortOption
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterAndSortTreksUseCaseTest {

    private val useCase = FilterAndSortTreksUseCase()

    private val sampleTreks = listOf(
        trek("anaga_long", TrekRegion.ANAGA, RouteType.LOOP, 14.3, 1550, TrekDifficulty.HARD, true),
        trek("anaga_short", TrekRegion.ANAGA, RouteType.ONE_WAY, 5.2, 120, TrekDifficulty.MODERATE, false),
        trek("los_gigantes_65", TrekRegion.LOS_GIGANTES, RouteType.ONE_WAY, 8.3, 120, TrekDifficulty.MODERATE, true),
        trek("teide_easy", TrekRegion.TEIDE, RouteType.LOOP, 3.6, 175, TrekDifficulty.EASY, true),
        trek("teno_loop", TrekRegion.TENO, RouteType.LOOP, 11.2, 540, TrekDifficulty.MODERATE, true)
    )

    @Test
    fun `default filter shows only Anaga treks`() {
        val result = useCase(sampleTreks, TrekFilter(), favoriteIds = emptySet())
        assertEquals(listOf("anaga_long", "anaga_short"), result.map { it.id })
    }

    @Test
    fun `los gigantes region filter returns only Los Gigantes treks`() {
        val result = useCase(
            sampleTreks,
            TrekFilter(region = RegionFilter.LOS_GIGANTES),
            favoriteIds = emptySet()
        )
        assertEquals(listOf("los_gigantes_65"), result.map { it.id })
    }

    @Test
    fun `other region filter excludes Anaga treks`() {
        val result = useCase(
            sampleTreks,
            TrekFilter(region = RegionFilter.OTHER),
            favoriteIds = emptySet()
        )
        assertEquals(listOf("los_gigantes_65", "teide_easy", "teno_loop"), result.map { it.id })
    }

    @Test
    fun `titsa and favorite filters combine cleanly`() {
        val result = useCase(
            sampleTreks,
            TrekFilter(
                region = RegionFilter.ALL,
                onlyTitsaAccessible = true,
                onlyFavorites = true,
                routeType = RouteType.LOOP
            ),
            favoriteIds = setOf("anaga_long", "anaga_short", "teide_easy")
        )
        assertEquals(listOf("anaga_long", "teide_easy"), result.map { it.id })
    }

    @Test
    fun `sorts by distance, elevation, and difficulty`() {
        val byDistance = useCase(
            sampleTreks,
            TrekFilter(region = RegionFilter.ALL, sortOption = TrekSortOption.DISTANCE_ASC),
            emptySet()
        )
        assertEquals(
            listOf("teide_easy", "anaga_short", "los_gigantes_65", "teno_loop", "anaga_long"),
            byDistance.map { it.id }
        )

        val byElevationDesc = useCase(
            sampleTreks,
            TrekFilter(region = RegionFilter.ALL, sortOption = TrekSortOption.ELEVATION_DESC),
            emptySet()
        )
        assertEquals(
            listOf("anaga_long", "teno_loop", "teide_easy", "anaga_short", "los_gigantes_65"),
            byElevationDesc.map { it.id }
        )

        val byDifficultyAsc = useCase(
            sampleTreks,
            TrekFilter(region = RegionFilter.ALL, sortOption = TrekSortOption.DIFFICULTY_ASC),
            emptySet()
        )
        assertEquals(
            listOf("teide_easy", "anaga_short", "los_gigantes_65", "teno_loop", "anaga_long"),
            byDifficultyAsc.map { it.id }
        )
    }

    private fun trek(
        id: String,
        region: TrekRegion,
        routeType: RouteType,
        distanceKm: Double,
        elevationGainM: Int,
        difficulty: TrekDifficulty,
        titsaAccessible: Boolean
    ): Trek = Trek(
        id = id,
        name = id,
        trailCode = "PR-TF",
        region = region,
        routeType = routeType,
        distanceKm = distanceKm,
        elevationGainM = elevationGainM,
        estimatedDurationMinutes = 120,
        difficulty = difficulty,
        startPointName = "Start",
        endPointName = "Cíl",
        titsaBusLines = if (titsaAccessible) listOf("076") else emptyList(),
        titsaAccessible = titsaAccessible,
        titsaAccessNotes = "",
        description = "",
        fieldWarnings = listOf("Test"),
        permitFree = true,
        coordinates = TrekCoordinates(
            start = GeoPoint(28.5, -16.2),
            end = GeoPoint(28.5, -16.2),
            waypoints = emptyList()
        )
    )
}
