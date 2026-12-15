package cz.tenerife.guide.core.data.treks.dto

import kotlinx.serialization.Serializable

/**
 * Root JSON schema stored in `assets/treks_tenerife.json`.
 */
@Serializable
data class TrekCatalogDto(
    val schemaVersion: Int,
    val island: String,
    val updatedAt: String = "",
    val treks: List<TrekDto> = emptyList()
)

@Serializable
data class TrekDto(
    val id: String,
    val name: String,
    val nameEn: String? = null,
    val trailCode: String,
    val region: String,
    val routeType: String,
    val distanceKm: Double,
    val elevationGainM: Int,
    val estimatedDurationMinutes: Int,
    val difficulty: String,
    val startPointName: String,
    val startPointNameEn: String? = null,
    val endPointName: String,
    val endPointNameEn: String? = null,
    val titsaBusLines: List<String> = emptyList(),
    val titsaAccessible: Boolean = false,
    val titsaAccessNotes: String = "",
    val titsaAccessNotesEn: String? = null,
    val description: String = "",
    val descriptionEn: String? = null,
    val fieldWarnings: List<String> = emptyList(),
    val fieldWarningsEn: List<String> = emptyList(),
    val permitFree: Boolean = true,
    val permitNote: String? = null,
    val permitNoteEn: String? = null,
    val coordinates: TrekCoordinatesDto,
    val gpxSource: String? = null,
    val gpxFile: String? = null,
    val isUserCustom: Boolean = false
)

@Serializable
data class TrekCoordinatesDto(
    val start: GeoPointDto,
    val end: GeoPointDto,
    val waypoints: List<GeoPointDto> = emptyList()
)

@Serializable
data class GeoPointDto(
    val latitude: Double,
    val longitude: Double
)
