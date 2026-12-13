package cz.tenerife.guide.transport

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
import cz.tenerife.guide.core.data.transport.repository.MockDepartureRepository
import cz.tenerife.guide.core.di.BoardLineLaunchRequest
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.feature.board.DepartureBoardUiState
import cz.tenerife.guide.feature.board.DepartureBoardViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DepartureBoardViewModelTest {

    private val fixedNow = ZonedDateTime.of(
        2026, 12, 8, 17, 30, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    private fun createViewModel(
        testScope: TestScope,
        gtfsDao: GtfsDao? = null
    ): DepartureBoardViewModel {
        val registry = DefaultStationRegistry()
        val repository = MockDepartureRepository(registry, clock)
        val dispatcher = UnconfinedTestDispatcher(testScope.testScheduler)
        return DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repository,
            canaryClock = clock,
            gtfsDao = gtfsDao,
            coroutineScopeOverride = testScope.backgroundScope,
            enableClockTicker = false,
            ioDispatcher = dispatcher,
            searchDebounceMs = 0L
        )
    }

    @Test
    fun filtersByLineNumberAndDestinationAndHandlesEmptySearch() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
        advanceUntilIdle()

        val initial = viewModel.uiState.first { it is DepartureBoardUiState.Success } as DepartureBoardUiState.Success
        assertEquals(6, initial.filteredDepartures.size)
        assertFalse(initial.isFilteredEmpty)

        viewModel.onSearchQueryChange("110")
        advanceUntilIdle()
        val byLine = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(1, byLine.filteredDepartures.size)
        assertEquals("110", byLine.filteredDepartures.first().lineNumber)

        viewModel.onSearchQueryChange("Teresitas")
        advanceUntilIdle()
        val byDestination = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(1, byDestination.filteredDepartures.size)
        assertEquals("910", byDestination.filteredDepartures.first().lineNumber)

        viewModel.onSearchQueryChange("neexistujici_cil_xyz")
        advanceUntilIdle()
        val noMatches = viewModel.uiState.value as DepartureBoardUiState.Success
        assertTrue(noMatches.isFilteredEmpty)
        assertTrue(noMatches.filteredDepartures.isEmpty())

        viewModel.onClearSearch()
        advanceUntilIdle()
        val cleared = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(6, cleared.filteredDepartures.size)

        uiCollector.cancel()
        chromeCollector.cancel()
    }

    @Test
    fun switchingToStationWithoutScheduleEmitsEmptyState() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onSelectStation(DefaultStationRegistry.LA_LAGUNA_ID)
        advanceUntilIdle()

        val emptyState = viewModel.uiState.value
        assertTrue(emptyState is DepartureBoardUiState.Empty)
        assertEquals(
            "Intercambiador La Laguna",
            (emptyState as DepartureBoardUiState.Empty).stationName
        )

        uiCollector.cancel()
    }

    @Test
    fun globalSearchFindsLine110IndependentlyOfActiveStationAndSwitchesToServingStation() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = createViewModel(this)
            val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
            val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
            advanceUntilIdle()

            // Switch to La Laguna where Mock repository has 0 departures
            viewModel.onSelectStation(DefaultStationRegistry.LA_LAGUNA_ID)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value is DepartureBoardUiState.Empty)

            // Search for line 110: global search finds it independently of active station
            viewModel.onSearchQueryChange("110")
            advanceUntilIdle()
            assertTrue(viewModel.globalSearchState.value.matchingRoutes.any { it.lineNumber == "110" })

            // Opening departures for line 110 automatically switches to serving Santa Cruz station
            viewModel.onOpenGlobalLineDepartures("110")
            advanceUntilIdle()
            assertEquals(DefaultStationRegistry.SANTA_CRUZ_ID, viewModel.chromeState.value.selectedStation.id)
            val success = viewModel.uiState.value as DepartureBoardUiState.Success
            assertEquals(1, success.filteredDepartures.size)
            assertEquals("110", success.filteredDepartures.first().lineNumber)

            uiCollector.cancel()
            chromeCollector.cancel()
        }

    @Test
    fun globalSearchFindsPuntaDelHidalgoStopAndLine050IndependentlyOfActiveStation() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = createViewModel(this, gtfsDao = BoardGlobalSearchFakeDao(fixedNow))
            val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
            val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
            advanceUntilIdle()

            viewModel.onSearchQueryChange("Punta del Hidalgo")
            advanceUntilIdle()

            val global = viewModel.globalSearchState.value
            assertTrue(global.matchingRoutes.any { it.lineNumber == "050" })
            assertTrue(global.matchingStations.any { it.name.contains("HIDALGO", ignoreCase = true) })

            uiCollector.cancel()
            chromeCollector.cancel()
        }

    @Test
    fun externalSearchFilterWithStationNamePopulatesGlobalSearchMatches() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = createViewModel(this, gtfsDao = BoardGlobalSearchFakeDao(fixedNow))
            val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
            val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
            advanceUntilIdle()

            viewModel.onApplyExternalLineFilter("Punta")
            advanceUntilIdle()

            assertEquals("Punta", viewModel.chromeState.value.searchQuery)
            val global = viewModel.globalSearchState.value
            assertTrue(global.matchingStations.any { it.name.contains("HIDALGO", ignoreCase = true) })
            assertTrue(global.matchingRoutes.any { it.lineNumber == "050" })

            uiCollector.cancel()
            chromeCollector.cancel()
        }

    @Test
    fun openingLineDeparturesWithContextUsesActualBoardingStopAndReverseDirectionFlips() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = createViewModel(this)
            val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
            val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
            advanceUntilIdle()

            viewModel.onOpenLineDeparturesWithContext(
                BoardLineLaunchRequest(
                    lineNumber = "910",
                    boardStopName = "San Andrés",
                    targetDestinationName = "Intercambiador Sta. Cruz"
                )
            )
            advanceUntilIdle()

            assertEquals("San Andrés", viewModel.chromeState.value.selectedStation.stationName)
            val success = viewModel.uiState.value as DepartureBoardUiState.Success
            assertFalse(success.filteredDepartures.isEmpty())
            val firstDep = success.filteredDepartures.first()
            assertEquals("910", firstDep.lineNumber)
            assertEquals("San Andrés", firstDep.originStationName)
            assertEquals("Intercambiador Sta. Cruz", firstDep.destination)
            assertFalse(firstDep.upcomingTrips.isEmpty())

            // Reversing direction flips back to Intercambiador Sta. Cruz -> San Andrés
            viewModel.onReverseActiveDirection()
            advanceUntilIdle()
            assertEquals("Intercambiador Sta. Cruz", viewModel.chromeState.value.selectedStation.stationName)

            uiCollector.cancel()
            chromeCollector.cancel()
        }

    private class BoardGlobalSearchFakeDao(now: ZonedDateTime) : GtfsDao {
        private val metadataFlow = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 1,
                routesCount = 1,
                tripsCount = 0,
                stopTimesCount = 0
            )
        )
        private val stops = listOf(
            GtfsStopEntity("2841", "2841", "PTA. HIDALGO", 28.5720, -16.3280, 0, null, null)
        )
        private val routes = listOf(
            GtfsRouteEntity("R050", "050", "LA LAGUNA - TEGUESTE - PTA. HIDALGO", 700, "F87171", null)
        )

        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadataFlow
        override suspend fun getMetadata(): GtfsMetadataEntity? = metadataFlow.value
        override suspend fun upsertMetadata(metadata: GtfsMetadataEntity) = Unit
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
        override suspend fun getAllStops() = stops
        override suspend fun findStopsInBoundingBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double) =
            emptyList<GtfsStopEntity>()
        override suspend fun getBusRoutes() = routes
        override suspend fun getRoutesServingStopIds(stopIds: List<String>) = emptyList<GtfsRouteEntity>()
        override suspend fun getTripStopCountsForRoute(routeId: String) = emptyList<RawRouteTripCountRow>()
        override suspend fun getBusTripStopCounts() = emptyList<RawRouteTripCountRow>()
        override suspend fun getTripStopLinksForTrips(tripIds: List<String>) = emptyList<RawTripStopLinkRow>()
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
