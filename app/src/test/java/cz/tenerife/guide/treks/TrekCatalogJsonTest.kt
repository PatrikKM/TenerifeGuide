package cz.tenerife.guide.treks

import cz.tenerife.guide.core.data.treks.dto.TrekCatalogDto
import cz.tenerife.guide.core.data.treks.mapper.toDomain
import cz.tenerife.guide.core.domain.treks.BuildMapyComUrlUseCase
import cz.tenerife.guide.core.model.treks.TrekRegion
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TrekCatalogJsonTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
    }

    private val buildMapyComUrl = BuildMapyComUrlUseCase()

    @Test
    fun `bundled treks json parses cleanly with 63 treks, local GPX files and valid Tenerife coordinates`() {
        val assetFile = locateCatalogAsset()
        val assetsRoot = assetFile.parentFile
        val catalog = json.decodeFromString<TrekCatalogDto>(assetFile.readText(Charsets.UTF_8))

        assertEquals(1, catalog.schemaVersion)
        assertEquals("Tenerife", catalog.island)
        assertEquals(63, catalog.treks.size)

        val treks = catalog.treks.map { it.toDomain() }
        assertEquals(treks.size, treks.map { it.id }.toSet().size)
        assertEquals(23, treks.count { it.region == TrekRegion.ANAGA })
        assertEquals(8, treks.count { it.region == TrekRegion.LOS_GIGANTES })
        assertEquals(8, treks.count { it.region == TrekRegion.TEIDE })
        assertEquals(15, treks.count { it.region == TrekRegion.TENO })
        assertEquals(5, treks.count { it.region == TrekRegion.SANTA_CRUZ_NORTH })
        assertEquals(4, treks.count { it.region == TrekRegion.SOUTH_MEDANO })
        assertEquals(8, treks.count { it.gpxSource == "Wikiloc GPX" })
        assertEquals(37, treks.count { it.gpxSource == "Offline GPX" })
        assertEquals(60, treks.count { it.permitFree })

        val permitRequiredIds = treks.filterNot { it.permitFree }.map { it.id }.toSet()
        assertEquals(
            setOf("anaga_pra_72_el_pijaral", "anaga_pra_18_monte_de_aguirre", "teno_masca_gorge"),
            permitRequiredIds
        )

        val bannedNonAnagaKeywords = listOf(
            "barranco del infierno",
            "pico del teide",
            "pnt 10",
            "montaña blanca",
            "pnt 07"
        )

        treks.forEach { trek ->
            assertTrue("Trek ${trek.id} must have non-blank nameEn", !trek.nameEn.isNullOrBlank())
            assertTrue("Trek ${trek.id} must have non-blank startPointNameEn", !trek.startPointNameEn.isNullOrBlank())
            assertTrue("Trek ${trek.id} must have non-blank endPointNameEn", !trek.endPointNameEn.isNullOrBlank())
            assertTrue("Trek ${trek.id} must have non-blank descriptionEn", !trek.descriptionEn.isNullOrBlank())
            assertTrue("Trek ${trek.id} must have non-empty fieldWarningsEn", trek.fieldWarningsEn.isNotEmpty())
            if (!trek.permitFree) {
                assertTrue(
                    "Permit-required trek ${trek.id} must have permitNote",
                    !trek.permitNote.isNullOrBlank()
                )
                assertTrue(
                    "Permit-required trek ${trek.id} must have permitNoteEn",
                    !trek.permitNoteEn.isNullOrBlank()
                )
            }
            val gpxPath = trek.gpxFile
            if (gpxPath != null) {
                val gpxFile = File(assetsRoot, gpxPath)
                assertTrue("Missing local GPX asset $gpxPath for ${trek.id}", gpxFile.exists())
                assertTrue(
                    "GPX file $gpxPath for ${trek.id} must contain <gpx",
                    gpxFile.readText(Charsets.UTF_8).contains("<gpx")
                )
            }
            assertTrue("Trek ${trek.id} must have field warnings", trek.fieldWarnings.isNotEmpty())
            assertTrue("Trek ${trek.id} must have trail waypoints", trek.coordinates.waypoints.isNotEmpty())

            val lowerName = "${trek.name} ${trek.trailCode}".lowercase()
            bannedNonAnagaKeywords.forEach { banned ->
                assertFalse(
                    "Trek ${trek.id} matched banned keyword '$banned'",
                    lowerName.contains(banned)
                )
            }

            val allPoints = listOf(trek.coordinates.start, trek.coordinates.end) + trek.coordinates.waypoints
            allPoints.forEach { point ->
                assertTrue(
                    "Latitude out of Tenerife range for ${trek.id}: ${point.latitude}",
                    point.latitude in 27.9..28.7
                )
                assertTrue(
                    "Longitude must be negative (west) in Tenerife for ${trek.id}: ${point.longitude}",
                    point.longitude in -17.0..-16.0
                )
            }

            val url = buildMapyComUrl(trek.coordinates, navigate = true)
            assertTrue(url.startsWith("https://mapy.com/fnc/v1/route?mapset=outdoor&routeType=foot_hiking"))
            assertTrue(url.contains("&navigate=true"))
        }
    }

    @Test
    fun `json parser ignores unknown future fields without breaking`() {
        val raw = """
            {
              "schemaVersion": 2,
              "island": "La Gomera",
              "futureCatalogField": "ignored",
              "treks": [
                {
                  "id": "test_trek",
                  "name": "Testovací trasa",
                  "trailCode": "PR-LG 1",
                  "region": "ANAGA",
                  "routeType": "LOOP",
                  "distanceKm": 5.0,
                  "elevationGainM": 200,
                  "estimatedDurationMinutes": 90,
                  "difficulty": "EASY",
                  "startPointName": "Start",
                  "endPointName": "Cíl",
                  "futureTrekBadge": true,
                  "coordinates": {
                    "start": { "latitude": 28.53, "longitude": -16.28, "altitudeM": 920 },
                    "end": { "latitude": 28.53, "longitude": -16.28 }
                  }
                }
              ]
            }
        """.trimIndent()

        val catalog = json.decodeFromString<TrekCatalogDto>(raw)
        assertEquals(2, catalog.schemaVersion)
        assertEquals(1, catalog.treks.size)
        assertEquals("test_trek", catalog.treks.first().id)
    }

    private fun locateCatalogAsset(): File {
        val candidates = listOf(
            File("src/main/assets/treks_tenerife.json"),
            File("app/src/main/assets/treks_tenerife.json")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate treks_tenerife.json from ${File(".").absolutePath}")
    }
}
