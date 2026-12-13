package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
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
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import cz.tenerife.guide.feature.lines.TitsaLinesViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaLinesFilterAndNetworkTest {

    @Test
    fun filtersOutTramsAndAcceptsStandardAndExtendedBusTypes() {
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T1", longName = "Intercambiador - Trinidad"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T2", longName = "La Cuesta - Tíncer"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "L1", longName = "Tranvía de Tenerife"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "99", longName = "Servicio Metrotenerife"))

        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "014", longName = "Santa Cruz - La Laguna"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "110", longName = "Santa Cruz - Costa Adeje"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 700, shortName = "050", longName = "La Laguna - Punta del Hidalgo"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 704, shortName = "105", longName = "Santa Cruz - Punta del Hidalgo"))
    }

    @Test
    fun identifiesTransferPointsAndRegularStopsAccurately() {
        assertTrue(TitsaBusLineFilter.isTransferStopName("SAN ISIDRO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("EL TEIDE - EL PORTILLO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("INTERCAMBIADOR STA. CRUZ"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("ESTACIÓN ICOD (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("AEROPUERTO TENERIFE NORTE"))

        assertFalse(TitsaBusLineFilter.isTransferStopName("SAN ANDRÉS"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("MERIDIANO"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("TAGANANA"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("PUNTA DEL HIDALGO"))
    }

    @Test
    fun islandNetworkTopologyIncludesPuntaDelHidalgoAndAllNodeAndCorridorLines() {
        val nodeIds = TitsaIslandNetworkData.nodes.map { it.id }.toSet()
        val corridorIds = TitsaIslandNetworkData.corridors.map { it.id }.toSet()
        val fallbackKeys = TitsaIslandNetworkData.fallbackBusRoutes
            .map { TitsaBusLineFilter.normalizeLineKey(it.shortName) }
            .toSet()

        assertTrue("punta_del_hidalgo" in nodeIds)
        assertTrue(TitsaIslandNetworkData.nodes.any { it.isTransferHub })
        assertTrue(TitsaIslandNetworkData.nodes.any { !it.isTransferHub })

        for (edge in TitsaIslandNetworkData.edges) {
            assertTrue("Missing fromId: ${edge.fromId}", edge.fromId in nodeIds)
            assertTrue("Missing toId: ${edge.toId}", edge.toId in nodeIds)
            assertTrue("Missing corridorId: ${edge.corridorId}", edge.corridorId in corridorIds)
        }

        for (node in TitsaIslandNetworkData.nodes) {
            for (line in node.lines) {
                assertTrue(
                    "Line '$line' on node '${node.id}' missing in fallbackBusRoutes",
                    TitsaBusLineFilter.normalizeLineKey(line) in fallbackKeys
                )
            }
        }

        for (corridor in TitsaIslandNetworkData.corridors) {
            for (line in corridor.summaryLines) {
                assertTrue(
                    "Line '$line' on corridor '${corridor.id}' missing in fallbackBusRoutes",
                    TitsaBusLineFilter.normalizeLineKey(line) in fallbackKeys
                )
            }
        }

        val allLabels = TitsaIslandNetworkData.corridors.map { it.name } +
            TitsaIslandNetworkData.nodes.map { it.name } +
            TitsaIslandNetworkData.fallbackBusRoutes.map { "${it.shortName} ${it.longName}" }
        assertTrue(
            allLabels.none { label ->
                val norm = TitsaBusLineFilter.normalizeText(label)
                norm.contains("TRANVIA") || norm.contains("TRAM")
            }
        )
    }

    @Test
    fun textMatcherHandlesAbbreviationsArticlesAndAccents() {
        assertTrue(TitsaTextMatcher.matches("PUNTA HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("PUNTA HIDALGO (T)", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("PTA. HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("LA LAGUNA - TEGUESTE - PTA. HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("INTERCAMBIADOR STA. CRUZ", "Santa Cruz"))
        assertTrue(TitsaTextMatcher.matches("S. ANDRES", "San Andrés"))
        assertFalse(TitsaTextMatcher.matches("COSTA ADEJE", "Punta del Hidalgo"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun dismissingFullscreenSearchRestoresPreviousSelectionAndQueriesCleanly() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = TitsaLinesViewModel(
                gtfsDao = EmptyLinesFakeDao(),
                coroutineScopeOverride = backgroundScope,
                ioDispatcher = UnconfinedTestDispatcher(testScheduler),
                searchDebounceMs = 0L
            )
            advanceUntilIdle()

            val santaCruz = PlannerPlace(
                id = "node_santa_cruz",
                name = "Santa Cruz",
                subtitle = "Intercambiador",
                nodeId = "santa_cruz"
            )
            val costaAdeje = PlannerPlace(
                id = "node_costa_adeje",
                name = "Costa Adeje",
                subtitle = "Estación",
                nodeId = "costa_adeje"
            )

            viewModel.onSelectPlannerOrigin(santaCruz)
            viewModel.onSelectPlannerDestination(costaAdeje)

            // User starts typing in Origin, then presses Back -> restores Santa Cruz cleanly
            viewModel.onPlannerOriginQueryChange("La Laguna")
            advanceUntilIdle()
            viewModel.onRestorePlannerOrigin(santaCruz, santaCruz.name)
            assertEquals(santaCruz, viewModel.uiState.value.plannerOrigin)
            assertEquals("Santa Cruz", viewModel.uiState.value.plannerOriginQuery)
            assertTrue(viewModel.uiState.value.plannerOriginSuggestions.isEmpty())

            // User starts typing in Destination, then presses Back -> restores Costa Adeje cleanly
            viewModel.onPlannerDestinationQueryChange("Punta")
            advanceUntilIdle()
            viewModel.onRestorePlannerDestination(costaAdeje, costaAdeje.name)
            assertEquals(costaAdeje, viewModel.uiState.value.plannerDestination)
            assertEquals("Costa Adeje", viewModel.uiState.value.plannerDestinationQuery)
            assertTrue(viewModel.uiState.value.plannerDestinationSuggestions.isEmpty())

            // User opens diagram search and cancels with Back -> restores snapshot & selected node
            val prevNodeId = viewModel.uiState.value.selectedNodeId
            viewModel.onDiagramSearchQueryChange("Adeje")
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.diagramSearchMatches.isEmpty())

            viewModel.onDismissDiagramSearch("")
            assertEquals("", viewModel.uiState.value.diagramSearchQuery)
            assertTrue(viewModel.uiState.value.diagramSearchMatches.isEmpty())
            assertEquals(prevNodeId, viewModel.uiState.value.selectedNodeId)
            assertNull(viewModel.uiState.value.selectedMinorStop)
        }

    private class EmptyLinesFakeDao : GtfsDao {
        private val metadataFlow = MutableStateFlow<GtfsMetadataEntity?>(null)
        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadataFlow
        override suspend fun getMetadata(): GtfsMetadataEntity? = null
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
        override suspend fun getAllStops() = emptyList<GtfsStopEntity>()
        override suspend fun findStopsInBoundingBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double) =
            emptyList<GtfsStopEntity>()
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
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
