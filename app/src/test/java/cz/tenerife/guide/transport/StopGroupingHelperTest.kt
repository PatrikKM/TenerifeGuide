package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopGroupingHelperTest {

    @Test
    fun groupsSanAndresAccentedAndUnaccentedPolesWithin500Meters() {
        val stopToSantaCruz = GtfsStopEntity(
            stopId = "1590",
            stopCode = "1590",
            stopName = "SAN ANDRES",
            stopLat = 28.5048,
            stopLon = -16.1932,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopToMountains = GtfsStopEntity(
            stopId = "9328",
            stopCode = "9328",
            stopName = "SAN ANDRÉS",
            stopLat = 28.5056,
            stopLon = -16.1924,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val distantStopSameName = GtfsStopEntity(
            stopId = "8888",
            stopCode = "8888",
            stopName = "SAN ANDRÉS",
            stopLat = 28.3600,
            stopLon = -16.3600,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        val groups = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(stopToSantaCruz, stopToMountains, distantStopSameName),
            query = "San Andres"
        )

        assertEquals(2, groups.size)

        val localGroup = groups.first { "1590" in it.allStopIds }
        assertTrue(localGroup.isBidirectional)
        assertEquals(listOf("1590", "9328"), localGroup.allStopIds)
        assertEquals("SAN ANDRÉS", localGroup.displayName)

        val distantGroup = groups.first { "8888" in it.allStopIds }
        assertFalse(distantGroup.isBidirectional)
        assertEquals(listOf("8888"), distantGroup.allStopIds)
    }

    @Test
    fun matchesTerminalSuffixVariantsWithinProximity() {
        val sanIsidroT = GtfsStopEntity(
            stopId = "7134",
            stopCode = "7134",
            stopName = "SAN ISIDRO (T)",
            stopLat = 28.0750,
            stopLon = -16.5560,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val sanIsidroOpposite = GtfsStopEntity(
            stopId = "1126",
            stopCode = "1126",
            stopName = "SAN ISIDRO",
            stopLat = 28.0754,
            stopLon = -16.5557,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        assertTrue(StopGroupingHelper.isSiblingStop(sanIsidroT, sanIsidroOpposite))
        val groups = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(sanIsidroT, sanIsidroOpposite),
            query = "San Isidro"
        )
        assertEquals(1, groups.size)
        assertEquals(listOf("1126", "7134"), groups.first().allStopIds)
    }

    @Test
    fun matchesPuntaDelHidalgoAcrossAbbreviatedAndArticlelessGtfsNames() {
        val ptaStop = GtfsStopEntity(
            stopId = "2841",
            stopCode = "2841",
            stopName = "PTA. HIDALGO",
            stopLat = 28.5728,
            stopLon = -16.3292,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val puntaTStop = GtfsStopEntity(
            stopId = "2842",
            stopCode = "2842",
            stopName = "PUNTA HIDALGO (T)",
            stopLat = 28.5719,
            stopLon = -16.3278,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        val groups = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(ptaStop, puntaTStop),
            query = "Punta del Hidalgo"
        )

        val returnedIds = groups.flatMap { it.allStopIds }.toSet()
        assertTrue("2841" in returnedIds)
        assertTrue("2842" in returnedIds)
    }

    @Test
    fun searchesLarge4500StopCatalogWithShortTwoLetterQueryFastWithoutCrash() {
        val stops = ArrayList<GtfsStopEntity>(4500)
        repeat(4496) { i ->
            val prefix = when (i % 4) {
                0 -> "LA CALETA"
                1 -> "LA CUESTA"
                2 -> "LAS GALLETAS"
                else -> "PLAYA PARAISO"
            }
            stops.add(
                GtfsStopEntity(
                    stopId = "S_$i",
                    stopCode = "${1000 + i}",
                    stopName = "$prefix $i",
                    stopLat = 28.10 + (i % 50) * 0.009,
                    stopLon = -16.70 + (i % 40) * 0.011,
                    locationType = 0,
                    parentStation = null,
                    platformCode = null
                )
            )
        }
        stops.add(
            GtfsStopEntity("2625", "2625", "INTERCAMBIADOR LA LAGUNA", 28.481, -16.317, 0, null, "1")
        )
        stops.add(
            GtfsStopEntity("2841", "2841", "PTA. HIDALGO", 28.5728, -16.3292, 0, null, null)
        )
        stops.add(
            GtfsStopEntity("2842", "2842", "PUNTA HIDALGO (T)", 28.5719, -16.3278, 0, null, null)
        )
        stops.add(
            GtfsStopEntity("2843", "2843", "PUNTA DEL HIDALGO", 28.5721, -16.3280, 0, null, null)
        )

        val startMs = System.currentTimeMillis()
        val laResults = StopGroupingHelper.searchAndGroupStops(stops, "la", limit = 30)
        val puntaResults = StopGroupingHelper.searchAndGroupStops(stops, "Punta del Hidalgo", limit = 30)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(30, laResults.size)
        assertTrue(puntaResults.isNotEmpty())
        assertTrue(puntaResults.flatMap { it.allStopIds }.any { it in setOf("2841", "2842", "2843") })
        assertTrue("Expected search over 4,500 stops in <1000ms, took ${elapsedMs}ms", elapsedMs < 1000L)
    }
}
