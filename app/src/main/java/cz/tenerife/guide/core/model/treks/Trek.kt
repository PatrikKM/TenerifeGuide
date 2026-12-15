package cz.tenerife.guide.core.model.treks

import cz.tenerife.guide.core.ui.i18n.AppLanguage

/**
 * Geographic region of Tenerife covered by the trek catalog.
 */
enum class TrekRegion {
    ANAGA,
    LOS_GIGANTES,
    TEIDE,
    TENO,
    SANTA_CRUZ_NORTH,
    SOUTH_MEDANO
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
    val nameEn: String? = null,
    val trailCode: String,
    val region: TrekRegion,
    val routeType: RouteType,
    val distanceKm: Double,
    val elevationGainM: Int,
    val estimatedDurationMinutes: Int,
    val difficulty: TrekDifficulty,
    val startPointName: String,
    val startPointNameEn: String? = null,
    val endPointName: String,
    val endPointNameEn: String? = null,
    val titsaBusLines: List<String>,
    val titsaAccessible: Boolean,
    val titsaAccessNotes: String,
    val titsaAccessNotesEn: String? = null,
    val description: String,
    val descriptionEn: String? = null,
    val fieldWarnings: List<String>,
    val fieldWarningsEn: List<String> = emptyList(),
    val permitFree: Boolean,
    val permitNote: String? = null,
    val permitNoteEn: String? = null,
    val coordinates: TrekCoordinates,
    val gpxSource: String? = null,
    val gpxFile: String? = null,
    val isUserCustom: Boolean = false
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.EN && !nameEn.isNullOrBlank()) nameEn else name

    fun localizedStartPoint(language: AppLanguage): String =
        if (language == AppLanguage.EN && !startPointNameEn.isNullOrBlank()) startPointNameEn else startPointName

    fun localizedEndPoint(language: AppLanguage): String =
        if (language == AppLanguage.EN && !endPointNameEn.isNullOrBlank()) endPointNameEn else endPointName

    fun localizedTitsaAccessNotes(language: AppLanguage): String =
        if (language == AppLanguage.EN && !titsaAccessNotesEn.isNullOrBlank()) titsaAccessNotesEn else titsaAccessNotes

    fun localizedDescription(language: AppLanguage): String =
        if (language == AppLanguage.EN && !descriptionEn.isNullOrBlank()) descriptionEn else description

    fun localizedFieldWarnings(language: AppLanguage): List<String> =
        if (language == AppLanguage.EN && fieldWarningsEn.isNotEmpty()) fieldWarningsEn else fieldWarnings

    fun localizedPermitNote(language: AppLanguage): String? =
        if (language == AppLanguage.EN && !permitNoteEn.isNullOrBlank()) permitNoteEn else permitNote
}
