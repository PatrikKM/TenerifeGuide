package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.feature.lines.TitsaNearestStopFinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaNearestStopsTest {

    @Test
    fun `walking route URLs format coordinates cleanly for Mapy com and Google Maps without API keys`() {
        val origin = GeoPoint(latitude = 28.4586, longitude = -16.2512)
        val stop = GeoPoint(latitude = 28.4648, longitude = -16.2921)

        val mapyUrl = TenerifeLocationHelper.buildMapyComWalkingRouteUrl(origin, stop, navigate = true)
        assertTrue(mapyUrl.startsWith("https://mapy.com/fnc/v1/route?mapset=outdoor&routeType=foot_fast"))
        assertTrue(mapyUrl.contains("start=-16.2512,28.4586"))
        assertTrue(mapyUrl.contains("end=-16.2921,28.4648"))
        assertTrue(mapyUrl.contains("navigate=true"))

        val googleUrl = TenerifeLocationHelper.buildGoogleMapsWalkingRouteUrl(origin, stop)
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&origin=28.4586,-16.2512&destination=28.4648,-16.2921&travelmode=walking",
            googleUrl
        )
        assertFalse(googleUrl.contains("key="))
    }

    @Test
    fun `GTFS nearest finder deduplicates multi-platform stops and returns top 3 sorted by distance`() {
        val origin = GeoPoint(28.4586, -16.2512) // Santa Cruz Intercambiador
        val stops = listOf(
            // Two platforms belonging to the same Intercambiador parent station
            GtfsStopEntity("918101", "9181", "INTERCAMBIADOR STA. CRUZ (DARSENA 1)", 28.4587, -16.2513, 0, "P_SC", "1"),
            GtfsStopEntity("918102", "9182", "Intercambiador Sta. Cruz", 28.4589, -16.2515, 0, "P_SC", "2"),
            // Same normalized base name within 350 m (no parentStation)
            GtfsStopEntity("9001", "9001", "PLAZA EUROPA", 28.4670, -16.2480, 0, null, null),
            GtfsStopEntity("9002", "9002", "Plaza Europa (Andén 2)", 28.4673, -16.2482, 0, null, null),
            // Two more distinct further stops + 1 invalid coordinate stop
            GtfsStopEntity("9003", "9003", "Tres de Mayo", 28.4605, -16.2545, 0, null, null),
            GtfsStopEntity("9004", "9004", "Mercado Nuestra Señora", 28.4630, -16.2525, 0, null, null),
            GtfsStopEntity("9999", "9999", "Invalid Far Away", 10.0, 20.0, 0, null, null)
        )

        val result = TitsaNearestStopFinder.findNearestFromGtfsStops(origin, stops, limit = 3)
        assertEquals(3, result.size)
        assertEquals(listOf("918101", "918102"), result[0].stopIds)
        assertTrue(result[1].stopIds == listOf("9003"))
        assertTrue(result[2].stopIds == listOf("9004"))
        assertTrue(result[0].distanceKm <= result[1].distanceKm)
        assertTrue(result[1].distanceKm <= result[2].distanceKm)
        assertTrue(result[0].isTransferHub)
    }

    @Test
    fun `offline fallback returns 3 closest stops across Santa Cruz, El Medano, and Punta de Teno`() {
        val nearSc = TitsaNearestStopFinder.findNearestFromOfflineFallback(GeoPoint(28.4586, -16.2512), limit = 3)
        assertEquals(3, nearSc.size)
        assertEquals("santa_cruz", nearSc.first().nodeId)

        val nearMedano = TitsaNearestStopFinder.findNearestFromOfflineFallback(GeoPoint(28.0462, -16.5364), limit = 3)
        assertEquals(3, nearMedano.size)
        assertEquals("el_medano", nearMedano.first().nodeId)

        val nearTeno = TitsaNearestStopFinder.findNearestFromOfflineFallback(GeoPoint(28.3422, -16.9225), limit = 3)
        assertEquals(3, nearTeno.size)
        assertEquals("punta_de_teno", nearTeno.first().nodeId)
    }
}
