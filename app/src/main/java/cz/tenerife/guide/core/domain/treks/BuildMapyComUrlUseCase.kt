package cz.tenerife.guide.core.domain.treks

import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import java.util.Locale
import javax.inject.Inject

/**
 * Generates official Mapy.com outdoor hiking URLs without requiring any network API or key.
 *
 * Mapy.com strictly expects `LON,LAT` order; for Tenerife, longitude is always negative (west).
 */
class BuildMapyComUrlUseCase @Inject constructor() {

    operator fun invoke(
        coordinates: TrekCoordinates,
        navigate: Boolean
    ): String {
        validatePoint(coordinates.start, "start")
        validatePoint(coordinates.end, "end")
        require(coordinates.waypoints.size <= MAX_WAYPOINTS) {
            "Mapy.com supports at most $MAX_WAYPOINTS waypoints, got ${coordinates.waypoints.size}."
        }
        coordinates.waypoints.forEachIndexed { index, point ->
            validatePoint(point, "waypoint[$index]")
        }

        return buildString {
            append(BASE_URL)
            append("?mapset=outdoor")
            append("&routeType=foot_hiking")
            append("&start=").append(formatLonLat(coordinates.start))
            append("&end=").append(formatLonLat(coordinates.end))

            if (coordinates.waypoints.isNotEmpty()) {
                append("&waypoints=")
                append(coordinates.waypoints.joinToString(separator = ";", transform = ::formatLonLat))
            }

            if (navigate) {
                append("&navigate=true")
            }
        }
    }

    /**
     * Builds a hiking/access URL from an explicit GPS/Demo [origin] to the trek start
     * (and end/waypoints if they fit within Mapy.com's 15-waypoint limit).
     */
    fun buildRouteFromOrigin(
        origin: GeoPoint,
        trekCoordinates: TrekCoordinates,
        navigate: Boolean
    ): String {
        validatePoint(origin, "origin")
        validatePoint(trekCoordinates.start, "start")
        validatePoint(trekCoordinates.end, "end")

        return buildString {
            append(BASE_URL)
            append("?mapset=outdoor")
            append("&routeType=foot_hiking")
            append("&start=").append(formatLonLat(origin))
            append("&end=").append(formatLonLat(trekCoordinates.start))
            if (navigate) {
                append("&navigate=true")
            }
        }
    }

    private fun validatePoint(point: GeoPoint, label: String) {
        require(point.latitude.isFinite() && point.latitude in -90.0..90.0) {
            "Invalid latitude for $label: ${point.latitude}"
        }
        require(point.longitude.isFinite() && point.longitude in -180.0..180.0) {
            "Invalid longitude for $label: ${point.longitude}"
        }
    }

    private fun formatLonLat(point: GeoPoint): String {
        val lon = formatCoordinate(point.longitude)
        val lat = formatCoordinate(point.latitude)
        return "$lon,$lat"
    }

    private fun formatCoordinate(value: Double): String {
        val normalized = if (value == 0.0) 0.0 else value
        val formatted = String.format(Locale.US, "%.6f", normalized)
            .trimEnd('0')
            .trimEnd('.')
        return if (formatted == "-0") "0" else formatted
    }

    companion object {
        const val BASE_URL = "https://mapy.com/fnc/v1/route"
        const val MAX_WAYPOINTS = 15
    }
}
