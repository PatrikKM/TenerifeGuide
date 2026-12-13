package cz.tenerife.guide.core.model.treks

/**
 * Geographic region of Tenerife covered by the trek catalog.
 */
enum class TrekRegion {
    ANAGA,
    LOS_GIGANTES,
    TEIDE,
    TENO
}

/**
 * Route topology indicating whether the trail returns to its starting point.
 */
enum class RouteType {
    LOOP,
    ONE_WAY
}

/**
 * Relative physical difficulty of a trek, ordered by [sortRank].
 */
enum class TrekDifficulty(val sortRank: Int) {
    EASY(1),
    MODERATE(2),
    HARD(3)
}

/**
 * Immutable geographic coordinates in WGS-84 decimal degrees.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

/**
 * Start, end, and intermediate trail waypoints used to route along footpaths.
 */
data class TrekCoordinates(
    val start: GeoPoint,
    val end: GeoPoint,
    val waypoints: List<GeoPoint>
)

/**
 * Core domain representation of an offline, permit-free Tenerife trek.
 */
data class Trek(
    val id: String,
    val name: String,
    val trailCode: String,
    val region: TrekRegion,
    val routeType: RouteType,
    val distanceKm: Double,
    val elevationGainM: Int,
    val estimatedDurationMinutes: Int,
    val difficulty: TrekDifficulty,
    val startPointName: String,
    val endPointName: String,
    val titsaBusLines: List<String>,
    val titsaAccessible: Boolean,
    val titsaAccessNotes: String,
    val description: String,
    val fieldWarnings: List<String>,
    val permitFree: Boolean,
    val permitNote: String? = null,
    val coordinates: TrekCoordinates,
    val gpxSource: String? = null,
    val gpxFile: String? = null
)
