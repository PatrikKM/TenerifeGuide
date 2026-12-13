package cz.tenerife.guide.treks

import cz.tenerife.guide.core.domain.treks.BuildMapyComUrlUseCase
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class BuildMapyComUrlUseCaseTest {

    private val useCase = BuildMapyComUrlUseCase()

    @Test
    fun `builds exact url with strict LON_LAT order and semicolon separated waypoints`() {
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 28.5305, longitude = -16.2804),
            end = GeoPoint(latitude = 28.5738, longitude = -16.3292),
            waypoints = listOf(
                GeoPoint(latitude = 28.5522, longitude = -16.2862),
                GeoPoint(latitude = 28.565, longitude = -16.295)
            )
        )

        val url = useCase(coordinates = coordinates, navigate = false)

        assertEquals(
            "https://mapy.com/fnc/v1/route" +
                "?mapset=outdoor" +
                "&routeType=foot_hiking" +
                "&start=-16.2804,28.5305" +
                "&end=-16.3292,28.5738" +
                "&waypoints=-16.2862,28.5522;-16.295,28.565",
            url
        )
        assertFalse(url.contains("navigate="))
    }

    @Test
    fun `appends navigate=true only when navigation flag is enabled`() {
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 28.5407, longitude = -16.2313),
            end = GeoPoint(latitude = 28.5407, longitude = -16.2313),
            waypoints = listOf(GeoPoint(latitude = 28.5558, longitude = -16.2114))
        )

        val url = useCase(coordinates = coordinates, navigate = true)

        assertEquals(
            "https://mapy.com/fnc/v1/route" +
                "?mapset=outdoor" +
                "&routeType=foot_hiking" +
                "&start=-16.2313,28.5407" +
                "&end=-16.2313,28.5407" +
                "&waypoints=-16.2114,28.5558" +
                "&navigate=true",
            url
        )
    }

    @Test
    fun `omits waypoints parameter when waypoints list is empty`() {
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 28.3046, longitude = -16.5666),
            end = GeoPoint(latitude = 28.2932, longitude = -16.6145),
            waypoints = emptyList()
        )

        val url = useCase(coordinates = coordinates, navigate = false)

        assertEquals(
            "https://mapy.com/fnc/v1/route" +
                "?mapset=outdoor" +
                "&routeType=foot_hiking" +
                "&start=-16.5666,28.3046" +
                "&end=-16.6145,28.2932",
            url
        )
        assertFalse(url.contains("waypoints="))
    }

    @Test
    fun `uses decimal dot regardless of Czech default system locale`() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("cs-CZ"))
            val coordinates = TrekCoordinates(
                start = GeoPoint(latitude = 28.5628, longitude = -16.2667),
                end = GeoPoint(latitude = 28.5628, longitude = -16.2667),
                waypoints = listOf(GeoPoint(latitude = 28.5666, longitude = -16.2654))
            )

            val url = useCase(coordinates = coordinates, navigate = true)

            assertTrue(url.contains("start=-16.2667,28.5628"))
            assertTrue(url.contains("waypoints=-16.2654,28.5666"))
            assertTrue(url.endsWith("&navigate=true"))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throws when more than 15 waypoints are provided`() {
        val tooManyWaypoints = List(16) { index ->
            GeoPoint(latitude = 28.5 + index * 0.001, longitude = -16.2 - index * 0.001)
        }
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 28.5308, longitude = -16.2799),
            end = GeoPoint(latitude = 28.5738, longitude = -16.3292),
            waypoints = tooManyWaypoints
        )

        useCase(coordinates = coordinates, navigate = false)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throws when coordinates are out of WGS84 bounds`() {
        val coordinates = TrekCoordinates(
            start = GeoPoint(latitude = 95.0, longitude = -16.2799),
            end = GeoPoint(latitude = 28.5738, longitude = -16.3292),
            waypoints = emptyList()
        )

        useCase(coordinates = coordinates, navigate = false)
    }
}
