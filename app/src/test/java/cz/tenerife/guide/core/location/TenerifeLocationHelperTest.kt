package cz.tenerife.guide.core.location

import cz.tenerife.guide.core.domain.treks.BuildMapyComUrlUseCase
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TenerifeLocationHelperTest {

    private val buildMapyComUrl = BuildMapyComUrlUseCase()

    @Test
    fun `isOnTenerife accepts Tenerife landmarks and rejects Prague or invalid coordinates`() {
        assertTrue(TenerifeLocationHelper.isOnTenerife(TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ))
        assertTrue(TenerifeLocationHelper.isOnTenerife(28.5305, -16.2804)) // Cruz del Carmen
        assertTrue(TenerifeLocationHelper.isOnTenerife(28.2723, -16.6425)) // Teide

        assertFalse(TenerifeLocationHelper.isOnTenerife(50.0755, 14.4378)) // Prague
        assertFalse(TenerifeLocationHelper.isOnTenerife(40.4168, -3.7038)) // Madrid
        assertFalse(TenerifeLocationHelper.isOnTenerife(Double.NaN, -16.25))
        assertFalse(TenerifeLocationHelper.isOnTenerife(28.45, Double.POSITIVE_INFINITY))
    }

    @Test
    fun `distanceKm calculates realistic distance between Santa Cruz and Cruz del Carmen`() {
        val cruzDelCarmen = GeoPoint(latitude = 28.5305, longitude = -16.2804)
        val distance = TenerifeLocationHelper.distanceKm(
            from = TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ,
            to = cruzDelCarmen
        )
        assertTrue("Expected ~8.5 km, got $distance", distance in 7.0..10.5)
        assertEquals(0.0, TenerifeLocationHelper.distanceKm(cruzDelCarmen, cruzDelCarmen), 0.001)
    }

    @Test
    fun `buildRouteFromOrigin formats MapyCom route from user location to trek start`() {
        val origin = TenerifeLocationHelper.DEMO_LOCATION_SANTA_CRUZ
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 28.5305, longitude = -16.2804),
            end = GeoPoint(latitude = 28.5670, longitude = -16.3292),
            waypoints = listOf(GeoPoint(latitude = 28.5608, longitude = -16.3065))
        )

        val url = buildMapyComUrl.buildRouteFromOrigin(
            origin = origin,
            trekCoordinates = coordinates,
            navigate = true
        )

        assertTrue(url.startsWith("https://mapy.com/fnc/v1/route?mapset=outdoor&routeType=foot_hiking"))
        assertTrue("Unexpected start param in $url", url.contains("&start=-16.2512,28.4586"))
        assertTrue("Unexpected end param in $url", url.contains("&end=-16.2804,28.5305"))
        assertTrue(url.endsWith("&navigate=true"))
    }
}
