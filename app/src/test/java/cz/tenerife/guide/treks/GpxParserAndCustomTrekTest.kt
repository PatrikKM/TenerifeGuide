package cz.tenerife.guide.treks

import cz.tenerife.guide.core.data.treks.gpx.GpxParser
import cz.tenerife.guide.core.data.treks.source.CustomTrekDataSource
import cz.tenerife.guide.core.domain.treks.BuildMapyComUrlUseCase
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class GpxParserAndCustomTrekTest {

    @Test
    fun `parse trkpt loop suppresses elevation jitter and caps waypoints`() {
        val gpxBuilder = StringBuilder().apply {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<gpx version="1.1" creator="Test" xmlns="http://www.topografix.com/GPX/1/1">""")
            append("<metadata><name>Cruz del Carmen Loop</name><desc>Laurel forest trail</desc></metadata>")
            append("<trk><trkseg>")
            // 20-point triangular loop in Anaga (~2.4 km) with steady 120 m climb and +/-1.5m jitter
            val coords = listOf(
                Triple(28.5310, -16.2800, 920.0),
                Triple(28.5325, -16.2785, 921.5),
                Triple(28.5340, -16.2770, 920.2),
                Triple(28.5355, -16.2755, 925.0),
                Triple(28.5370, -16.2740, 940.0),
                Triple(28.5380, -16.2725, 960.0),
                Triple(28.5385, -16.2710, 980.0),
                Triple(28.5388, -16.2695, 1000.0),
                Triple(28.5390, -16.2680, 1020.0),
                Triple(28.5380, -16.2690, 1040.0),
                Triple(28.5370, -16.2705, 1020.0),
                Triple(28.5360, -16.2720, 1000.0),
                Triple(28.5350, -16.2735, 980.0),
                Triple(28.5340, -16.2750, 960.0),
                Triple(28.5330, -16.2765, 940.0),
                Triple(28.5320, -16.2780, 925.0),
                Triple(28.5315, -16.2790, 921.0),
                Triple(28.5311, -16.2799, 920.0)
            )
            coords.forEach { (lat, lon, ele) ->
                append("""<trkpt lat="$lat" lon="$lon"><ele>$ele</ele></trkpt>""")
            }
            append("</trkseg></trk></gpx>")
        }

        val parsed = GpxParser.parse(gpxBuilder.toString()).getOrThrow()

        assertEquals("Cruz del Carmen Loop", parsed.suggestedName)
        assertEquals("Laurel forest trail", parsed.suggestedDescription)
        assertEquals(TrekRegion.ANAGA, parsed.suggestedRegion)
        assertEquals(RouteType.LOOP, parsed.routeType)
        assertEquals(18, parsed.pointCount)
        assertTrue("Expected distance > 1.5 km, got ${parsed.distanceKm}", parsed.distanceKm > 1.5)
        assertTrue("Expected elevation gain in 115..125 m, got ${parsed.elevationGainM}", parsed.elevationGainM in 115..125)
        assertTrue(parsed.coordinates.waypoints.size <= GpxParser.MAX_SAMPLED_WAYPOINTS)
    }

    @Test
    fun `parse falls back to rtept and wpt and detects Teno and Teide regions`() {
        val rteGpx = """
            <gpx version="1.1">
              <rte>
                <name>Teno Ridge</name>
                <rtept lat="28.3420" lon="-16.8600"><ele>600</ele></rtept>
                <rtept lat="28.3500" lon="-16.8700"><ele>650</ele></rtept>
                <rtept lat="28.3620" lon="-16.8850"><ele>720</ele></rtept>
              </rte>
            </gpx>
        """.trimIndent()

        val parsedTeno = GpxParser.parse(rteGpx).getOrThrow()
        assertEquals(TrekRegion.TENO, parsedTeno.suggestedRegion)
        assertEquals(RouteType.ONE_WAY, parsedTeno.routeType)
        assertEquals(3, parsedTeno.pointCount)
        assertEquals(120, parsedTeno.elevationGainM)

        val wptGpx = """
            <gpx version="1.1">
              <wpt lat="28.2600" lon="-16.6200"><ele>2100</ele></wpt>
              <wpt lat="28.2750" lon="-16.6350"><ele>2350</ele></wpt>
            </gpx>
        """.trimIndent()

        val parsedTeide = GpxParser.parse(wptGpx).getOrThrow()
        assertEquals(TrekRegion.TEIDE, parsedTeide.suggestedRegion)
        assertEquals(2, parsedTeide.pointCount)

        val southMedanoGpx = """
            <gpx version="1.1">
              <wpt lat="28.0310" lon="-16.5490"><ele>45</ele></wpt>
              <wpt lat="28.0390" lon="-16.5420"><ele>15</ele></wpt>
            </gpx>
        """.trimIndent()
        assertEquals(TrekRegion.SOUTH_MEDANO, GpxParser.parse(southMedanoGpx).getOrThrow().suggestedRegion)

        val santaCruzNorthGpx = """
            <gpx version="1.1">
              <wpt lat="28.3080" lon="-16.3720"><ele>45</ele></wpt>
              <wpt lat="28.3160" lon="-16.3680"><ele>115</ele></wpt>
            </gpx>
        """.trimIndent()
        assertEquals(TrekRegion.SANTA_CRUZ_NORTH, GpxParser.parse(santaCruzNorthGpx).getOrThrow().suggestedRegion)
    }

    @Test
    fun `parse rejects blank XML, DOCTYPE XXE, wrong root, and single coordinate`() {
        assertTrue(GpxParser.parse("   ").isFailure)
        assertTrue(GpxParser.parse("<html><body>not gpx</body></html>").isFailure)
        assertTrue(
            GpxParser.parse(
                """<!DOCTYPE gpx [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><gpx><wpt lat="28.5" lon="-16.2"/><wpt lat="28.6" lon="-16.3"/></gpx>"""
            ).isFailure
        )
        assertTrue(
            GpxParser.parse(
                """<gpx><trk><trkseg><trkpt lat="28.5" lon="-16.2"/></trkseg></trk></gpx>"""
            ).isFailure
        )
    }

    @Test
    fun `custom trek data source saves loads builds mapy url and deletes cleanly`() = runBlocking {
        val tempDir = Files.createTempDirectory("custom-trek-test").toFile()
        try {
            val gpxXml = """
                <gpx version="1.1">
                  <trk><name>Taganana Ridge</name>
                    <trkseg>
                      <trkpt lat="28.555" lon="-16.215"><ele>220</ele></trkpt>
                      <trkpt lat="28.562" lon="-16.210"><ele>380</ele></trkpt>
                      <trkpt lat="28.568" lon="-16.204"><ele>490</ele></trkpt>
                    </trkseg>
                  </trk>
                </gpx>
            """.trimIndent()
            val parsed = GpxParser.parse(gpxXml).getOrThrow()
            val json = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
            val dataSource = CustomTrekDataSource(tempDir, json, Dispatchers.IO)

            val newTrek = Trek(
                id = "custom-test1",
                name = "Hřeben Taganany",
                nameEn = "Hřeben Taganany",
                trailCode = "GPX",
                region = parsed.suggestedRegion,
                routeType = parsed.routeType,
                distanceKm = parsed.distanceKm,
                elevationGainM = parsed.elevationGainM,
                estimatedDurationMinutes = parsed.estimatedDurationMinutes,
                difficulty = parsed.difficulty,
                startPointName = "Taganana",
                startPointNameEn = "Taganana",
                endPointName = "Vyhlídka",
                endPointNameEn = "Vyhlídka",
                titsaBusLines = listOf("946"),
                titsaAccessible = true,
                titsaAccessNotes = "Bus 946",
                titsaAccessNotesEn = "Bus 946",
                description = "Skvělá vlastní trasa nad Tagananou.",
                descriptionEn = "Skvělá vlastní trasa nad Tagananou.",
                fieldWarnings = emptyList(),
                fieldWarningsEn = emptyList(),
                permitFree = true,
                coordinates = parsed.coordinates,
                gpxSource = "GPX",
                isUserCustom = true
            )

            val saved = dataSource.saveCustomTrek(newTrek, gpxXml)
            val storedGpxFile = File(tempDir, saved.gpxFile ?: "")
            assertTrue(storedGpxFile.exists())

            val loaded = dataSource.loadCustomTreks()
            assertEquals(1, loaded.size)
            assertEquals("Hřeben Taganany", loaded.first().name)
            assertTrue(loaded.first().isUserCustom)

            val mapyUrl = BuildMapyComUrlUseCase()(loaded.first().coordinates, navigate = false)
            assertTrue(mapyUrl.startsWith("https://mapy.com/"))

            assertTrue(dataSource.deleteCustomTrek("custom-test1"))
            assertFalse(storedGpxFile.exists())
            assertTrue(dataSource.loadCustomTreks().isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
