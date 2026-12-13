package cz.tenerife.guide

import cz.tenerife.guide.core.data.transport.local.GtfsCalendarDateEntity
import cz.tenerife.guide.core.data.transport.local.GtfsCalendarEntity
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsMetadataEntity
import cz.tenerife.guide.core.data.transport.local.GtfsRouteEntity
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.data.transport.local.GtfsStopTimeEntity
import cz.tenerife.guide.core.data.transport.local.GtfsTripEntity
import cz.tenerife.guide.core.data.transport.local.RawGtfsDepartureRow
import cz.tenerife.guide.core.data.transport.local.RawRouteTripCountRow
import cz.tenerife.guide.core.data.transport.local.RawTripStopLinkRow
import cz.tenerife.guide.core.data.transport.local.RawTripStopRow
import cz.tenerife.guide.core.data.treks.dto.TrekCatalogDto
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import cz.tenerife.guide.feature.lines.TitsaLinesTab
import cz.tenerife.guide.feature.lines.TitsaLinesViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedIntegrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
    }

    @Test
    fun `every TITSA bus line referenced in treks json exists in fallbackBusRoutes`() {
        val assetFile = listOf(
            File("src/main/assets/treks_tenerife.json"),
            File("app/src/main/assets/treks_tenerife.json")
        ).first { it.exists() }

        val catalog = json.decodeFromString<TrekCatalogDto>(assetFile.readText(Charsets.UTF_8))
        val referencedLines = catalog.treks.flatMap { it.titsaBusLines }.distinct()
        val fallbackLineKeys = TitsaIslandNetworkData.fallbackBusRoutes
            .map { TitsaBusLineFilter.normalizeLineKey(it.shortName) }
            .toSet()

        assertTrue(referencedLines.isNotEmpty())
        referencedLines.forEach { line ->
            val key = TitsaBusLineFilter.normalizeLineKey(line)
            assertTrue(
                "Trek TITSA line '$line' missing from TitsaIslandNetworkData.fallbackBusRoutes",
                key in fallbackLineKeys
            )
        }
    }

    @Test
    fun `TitsaLinesViewModel opens line from trek detail in ROUTE_LIST and selects route`() =
        runTest(UnconfinedTestDispatcher()) {
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val viewModel = TitsaLinesViewModel(
                gtfsDao = ReactiveFakeGtfsDao(),
                coroutineScopeOverride = backgroundScope,
                ioDispatcher = dispatcher,
                searchDebounceMs = 0L
            )
            advanceUntilIdle()

            viewModel.onOpenLineFromDiagram("946")
            assertEquals(TitsaLinesTab.ROUTE_LIST, viewModel.uiState.value.activeTab)
            assertEquals("946", viewModel.uiState.value.routeSearchQuery)
            assertNotNull(viewModel.uiState.value.selectedRoute)
            assertEquals("946", viewModel.uiState.value.selectedRoute?.shortName)

            viewModel.onOpenLineFromDiagram("076")
            assertEquals(TitsaLinesTab.ROUTE_LIST, viewModel.uiState.value.activeTab)
            assertEquals("076", viewModel.uiState.value.routeSearchQuery)
            assertEquals("076", viewModel.uiState.value.selectedRoute?.shortName)
        }

    @Test
    fun `TitsaLinesViewModel reloads reactively after GTFS download, searches Punta del Hidalgo, and plans transfer`() =
        runTest(UnconfinedTestDispatcher()) {
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val fakeDao = ReactiveFakeGtfsDao()
            val viewModel = TitsaLinesViewModel(
                gtfsDao = fakeDao,
                coroutineScopeOverride = backgroundScope,
                ioDispatcher = dispatcher,
                searchDebounceMs = 0L
            )
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.hasGtfsData)

            fakeDao.populateSampleGtfsData()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.hasGtfsData)
            assertTrue(viewModel.uiState.value.busRoutes.any { it.shortName == "050" })

            viewModel.onRouteSearchQueryChange("Punta del Hidalgo")
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.filteredBusRoutes.any { it.shortName == "050" })

            viewModel.onPlannerOriginQueryChange("Santa Cruz")
            viewModel.onPlannerDestinationQueryChange("Punta del Hidalgo")
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.plannerOriginSuggestions.isNotEmpty())
            assertTrue(viewModel.uiState.value.plannerDestinationSuggestions.isNotEmpty())

            viewModel.onPlanJourney()
            advanceUntilIdle()
            val results = viewModel.uiState.value.plannerResults
            assertTrue(results.isNotEmpty())
            assertEquals(listOf("014", "050"), results.first().legs.map { it.lineNumber })
        }

    @Test
    fun `AppThemeMode and UserPreferences defaults behave as expected`() {
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue(null))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue("unknown"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorageValue("light"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStorageValue("dark"))

        val defaults = UserPreferences()
        assertEquals(AppThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(false, defaults.highContrastEnabled)
        assertEquals(false, defaults.autoNavigateDefault)
    }

    private class ReactiveFakeGtfsDao : GtfsDao {
        private val metadataFlow = MutableStateFlow<GtfsMetadataEntity?>(null)
        private val routes = mutableListOf<GtfsRouteEntity>()
        private val stops = mutableListOf<GtfsStopEntity>()
        private val tripCounts = mutableListOf<RawRouteTripCountRow>()
        private val tripLinks = mutableListOf<RawTripStopLinkRow>()

        fun populateSampleGtfsData() {
            stops.clear()
            stops.add(
                GtfsStopEntity("9181", "9181", "INTERCAMBIADOR STA. CRUZ", 28.4590, -16.2560, 0, null, "2")
            )
            stops.add(
                GtfsStopEntity("2625", "2625", "INTERCAMBIADOR LA LAGUNA", 28.4810, -16.3175, 0, null, "1")
            )
            stops.add(
                GtfsStopEntity("2841", "2841", "PTA. HIDALGO", 28.5720, -16.3280, 0, null, null)
            )
            routes.clear()
            routes.add(
                GtfsRouteEntity("R014", "014", "SANTA CRUZ - LA LAGUNA", 3, "22C55E", null)
            )
            routes.add(
                GtfsRouteEntity("R050", "050", "LA LAGUNA - TEGUESTE - PTA. HIDALGO", 700, "F87171", null)
            )
            tripCounts.clear()
            tripCounts.add(RawRouteTripCountRow("R014", 0, "T014", 2))
            tripCounts.add(RawRouteTripCountRow("R050", 0, "T050", 2))

            tripLinks.clear()
            tripLinks.add(RawTripStopLinkRow("R014", 0, "T014", "9181", "9181", "INTERCAMBIADOR STA. CRUZ", 28.4590, -16.2560, "2", 1))
            tripLinks.add(RawTripStopLinkRow("R014", 0, "T014", "2625", "2625", "INTERCAMBIADOR LA LAGUNA", 28.4810, -16.3175, "1", 2))
            tripLinks.add(RawTripStopLinkRow("R050", 0, "T050", "2625", "2625", "INTERCAMBIADOR LA LAGUNA", 28.4810, -16.3175, "1", 1))
            tripLinks.add(RawTripStopLinkRow("R050", 0, "T050", "2841", "2841", "PTA. HIDALGO", 28.5720, -16.3280, null, 2))

            metadataFlow.value = GtfsMetadataEntity(
                lastUpdatedEpochMillis = 1_765_000_000_000L,
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = stops.size,
                routesCount = routes.size,
                tripsCount = 2,
                stopTimesCount = 4
            )
        }

        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadataFlow
        override suspend fun getMetadata(): GtfsMetadataEntity? = metadataFlow.value
        override suspend fun upsertMetadata(metadata: GtfsMetadataEntity) { metadataFlow.value = metadata }
        override suspend fun insertStops(items: List<GtfsStopEntity>) = Unit
        override suspend fun insertRoutes(items: List<GtfsRouteEntity>) = Unit
        override suspend fun insertTrips(items: List<GtfsTripEntity>) = Unit
        override suspend fun insertStopTimes(items: List<GtfsStopTimeEntity>) = Unit
        override suspend fun insertCalendars(items: List<GtfsCalendarEntity>) = Unit
        override suspend fun insertCalendarDates(items: List<GtfsCalendarDateEntity>) = Unit
        override suspend fun clearStops() = Unit
        override suspend fun clearRoutes() = Unit
        override suspend fun clearTrips() = Unit
        override suspend fun clearStopTimes() = Unit
        override suspend fun clearCalendars() = Unit
        override suspend fun clearCalendarDates() = Unit
        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findChildStopsByParents(parentIds: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findStopsByNameKeyword(keyword: String) = emptyList<GtfsStopEntity>()
        override suspend fun searchStops(query: String, limit: Int) = emptyList<GtfsStopEntity>()
        override suspend fun getAllStops() = stops.toList()
        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ) = emptyList<GtfsStopEntity>()
        override suspend fun getBusRoutes() = routes.toList()
        override suspend fun getRoutesServingStopIds(stopIds: List<String>) =
            if (stopIds.any { it == "2841" }) routes.filter { it.routeId == "R050" } else emptyList()
        override suspend fun getBusTripStopCounts() = tripCounts.toList()
        override suspend fun getTripStopCountsForRoute(routeId: String) =
            tripCounts.filter { it.routeId == routeId }
        override suspend fun getTripStopLinksForTrips(tripIds: List<String>) =
            tripLinks.filter { it.tripId in tripIds }
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarsForDate(date: String) = emptyList<GtfsCalendarEntity>()
        override suspend fun getCalendarDatesForDate(date: String) = emptyList<GtfsCalendarDateEntity>()
        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()
        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()
        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow? = null
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int) = emptyList<RawTripStopRow>()
        override suspend fun getFullTripStops(tripId: String) = emptyList<RawTripStopRow>()
    }
}
