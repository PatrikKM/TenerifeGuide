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
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.feature.lines.GtfsRoutePattern
import cz.tenerife.guide.feature.lines.OfflineTimetableLookup
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.RouteDiagramStop
import cz.tenerife.guide.feature.lines.TitsaTripPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TitsaTripPlannerTest {

    @Test
    fun fallbackPlannerFindsDirectOneTransferAndTwoTransferRoutesFromPuntaDelHidalgo() {
        val direct = TitsaTripPlanner.planFromFallback(
            originNodeId = "la_laguna",
            destinationNodeId = "punta_del_hidalgo"
        )
        assertTrue(direct.any { it.transferCount == 0 && it.legs.first().lineNumber in setOf("050", "105") })

        val oneTransfer = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "costa_adeje"
        )
        assertTrue(oneTransfer.isNotEmpty())
        assertTrue(oneTransfer.any { it.transferCount == 1 })

        val twoTransfer = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "parador_canadas"
        )
        assertTrue(twoTransfer.isNotEmpty())
        assertTrue(twoTransfer.first().legs.size in 2..3)

        val crossIslandMasca = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "masca"
        )
        assertTrue(crossIslandMasca.isNotEmpty())
        assertTrue(crossIslandMasca.first().legs.size in 2..4)
    }

    @Test
    fun gtfsPlannerMatchesSmallStopsAndAbbreviatedNamesForDirectAndTransferTrips() {
        val stopLaLaguna = RouteDiagramStop(
            stopId = "2625",
            stopCode = "2625",
            name = "INTERCAMBIADOR LA LAGUNA",
            isTransferHub = true,
            platformCode = "1",
            sequence = 1,
            lat = 28.4810,
            lon = -16.3175
        )
        val stopTegueste = RouteDiagramStop(
            stopId = "2701",
            stopCode = "2701",
            name = "TEGUESTE",
            isTransferHub = false,
            platformCode = null,
            sequence = 2,
            lat = 28.5230,
            lon = -16.3360
        )
        val stopPunta = RouteDiagramStop(
            stopId = "2841",
            stopCode = "2841",
            name = "PTA. HIDALGO",
            isTransferHub = false,
            platformCode = null,
            sequence = 3,
            lat = 28.5720,
            lon = -16.3280
        )
        val stopSantaCruz = RouteDiagramStop(
            stopId = "9181",
            stopCode = "9181",
            name = "INTERCAMBIADOR STA. CRUZ",
            isTransferHub = true,
            platformCode = "2",
            sequence = 2,
            lat = 28.4590,
            lon = -16.2560
        )

        val patterns = listOf(
            GtfsRoutePattern(
                routeId = "R050",
                shortName = "050",
                longName = "La Laguna - Punta del Hidalgo",
                colorHex = 0xFFF87171,
                directionId = 0,
                stops = listOf(stopLaLaguna, stopTegueste, stopPunta)
            ),
            GtfsRoutePattern(
                routeId = "R014",
                shortName = "014",
                longName = "Santa Cruz - La Laguna",
                colorHex = 0xFF22C55E,
                directionId = 0,
                stops = listOf(stopSantaCruz, stopLaLaguna.copy(sequence = 2))
            )
        )

        val originSc = PlannerPlace(
            id = "sc",
            name = "Santa Cruz",
            subtitle = "Intercambiador Sta. Cruz",
            stopIds = listOf("9181"),
            lat = 28.4590,
            lon = -16.2560
        )
        val destPunta = PlannerPlace(
            id = "punta",
            name = "Punta del Hidalgo",
            subtitle = "Zastávka",
            stopIds = emptyList(),
            lat = 28.5720,
            lon = -16.3280
        )

        val results = TitsaTripPlanner.planFromGtfs(
            origin = originSc,
            destination = destPunta,
            patterns = patterns
        )
        assertTrue(results.isNotEmpty())
        val best = results.first()
        assertEquals(1, best.transferCount)
        assertEquals(listOf("014", "050"), best.legs.map { it.lineNumber })
        assertTrue(best.fromGtfs)
        assertFalse(best.transferStopNames.isEmpty())
    }

    @Test
    fun reversePlanSanAndresToSantaCruzKeepsSanAndresStartAndFiltersGtfsTimesByDirection() = runTest {
        val fallbackReverse = TitsaTripPlanner.planFromFallback(
            originNodeId = "san_andres",
            destinationNodeId = "santa_cruz"
        )
        assertTrue(fallbackReverse.any { it.legs.first().lineNumber == "910" })
        val direct910 = fallbackReverse.first { it.legs.first().lineNumber == "910" }.legs.first()
        assertEquals("San Andrés", direct910.boardStopName)
        assertEquals("Intercambiador Sta. Cruz", direct910.alightStopName)

        val fixedNow = ZonedDateTime.of(2026, 12, 8, 17, 30, 0, 0, SystemCanaryClock.CANARY_ZONE_ID)
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = fixedNow
        }
        val fakeDao = ReverseDirectionFakeDao(fixedNow)

        val times = OfflineTimetableLookup.findUpcomingDeparturesForLeg(
            gtfsDao = fakeDao,
            canaryClock = clock,
            routeId = "R910",
            lineNumber = "910",
            directionId = null,
            boardStopIds = listOf("9163"),
            boardStopName = "SAN ANDRES",
            alightStopIds = listOf("9181"),
            alightStopName = "INTERCAMBIADOR STA. CRUZ",
            stopsCount = 3,
            limit = 5
        )
        assertEquals(2, times.size)
        assertEquals("18:10", times[0].departureTimeText)
        assertEquals("18:28", times[0].arrivalTimeText)
        assertEquals(18, times[0].durationMinutes)
        assertEquals(null, times[0].dayNote)
        assertEquals("18:10", times[1].departureTimeText)
        assertEquals("Zítra", times[1].dayNote)
        assertFalse(times.any { it.departureTimeText == "17:45" })
        assertFalse(times.first().isEstimated)
    }

    private class ReverseDirectionFakeDao(now: ZonedDateTime) : GtfsDao {
        private val metadataFlow = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 3,
                routesCount = 1,
                tripsCount = 2,
                stopTimesCount = 6
            )
        )
        private val outboundStops = listOf(
            RawTripStopRow("9181", "9181", "INTERCAMBIADOR STA. CRUZ", "31", 1, "17:35:00", "17:35:00", 63300, 63300, 28.459, -16.256),
            RawTripStopRow("9163", "9163", "SAN ANDRES (CENTRO)", null, 2, "17:45:00", "17:45:00", 63900, 63900, 28.504, -16.191),
            RawTripStopRow("9170", "9170", "PLAYA DE LAS TERESITAS", null, 3, "17:52:00", "17:52:00", 64320, 64320, 28.508, -16.185)
        )
        private val inboundStops = listOf(
            RawTripStopRow("9170", "9170", "PLAYA DE LAS TERESITAS", null, 1, "18:03:00", "18:03:00", 64980, 64980, 28.508, -16.185),
            RawTripStopRow("9163", "9163", "SAN ANDRES (CENTRO)", null, 2, "18:10:00", "18:10:00", 65400, 65400, 28.504, -16.191),
            RawTripStopRow("9181", "9181", "INTERCAMBIADOR STA. CRUZ", null, 3, "18:28:00", "18:28:00", 66480, 66480, 28.459, -16.256)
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
        override suspend fun getAllStops() = emptyList<GtfsStopEntity>()
        override suspend fun findStopsInBoundingBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double) = emptyList<GtfsStopEntity>()
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
        override suspend fun getRoutesServingStopIds(stopIds: List<String>) = emptyList<GtfsRouteEntity>()
        override suspend fun getTripStopCountsForRoute(routeId: String) = emptyList<RawRouteTripCountRow>()
        override suspend fun getBusTripStopCounts() = emptyList<RawRouteTripCountRow>()
        override suspend fun getTripStopLinksForTrips(tripIds: List<String>) = emptyList<RawTripStopLinkRow>()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarsForDate(date: String) = listOf(
            GtfsCalendarEntity("S_ALL", true, true, true, true, true, true, true, "20260101", "20261231")
        )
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
        ): List<RawGtfsDepartureRow> = listOf(
            RawGtfsDepartureRow("T_OUT", "R910", "910", "Santa Cruz - Teresitas", 3, "0284C7", "S_ALL", "Playa Teresitas", 0, "9163", "9163", "SAN ANDRES (CENTRO)", null, 2, "17:45:00", 63900, "PLAYA DE LAS TERESITAS", 64320),
            RawGtfsDepartureRow("T_IN", "R910", "910", "Santa Cruz - Teresitas", 3, "0284C7", "S_ALL", "Intercambiador Sta. Cruz", 1, "9163", "9163", "SAN ANDRES (CENTRO)", null, 2, "18:10:00", 65400, "INTERCAMBIADOR STA. CRUZ", 66480)
        )
        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow? = null
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int): List<RawTripStopRow> =
            when (tripId) {
                "T_OUT" -> outboundStops.filter { it.stopSequence >= fromStopSequence }
                "T_IN" -> inboundStops.filter { it.stopSequence >= fromStopSequence }
                else -> emptyList()
            }
        override suspend fun getFullTripStops(tripId: String): List<RawTripStopRow> = emptyList()
    }
}
