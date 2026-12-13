package cz.tenerife.guide.core.data.treks.mapper

import cz.tenerife.guide.core.data.treks.dto.GeoPointDto
import cz.tenerife.guide.core.data.treks.dto.TrekCoordinatesDto
import cz.tenerife.guide.core.data.treks.dto.TrekDto
import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import cz.tenerife.guide.core.model.treks.TrekDifficulty
import cz.tenerife.guide.core.model.treks.TrekRegion

/**
 * Maps serialized DTO models from `treks_tenerife.json` into domain models.
 */
fun TrekDto.toDomain(): Trek = Trek(
    id = id,
    name = name,
    trailCode = trailCode,
    region = parseRegion(region),
    routeType = parseRouteType(routeType),
    distanceKm = distanceKm,
    elevationGainM = elevationGainM,
    estimatedDurationMinutes = estimatedDurationMinutes,
    difficulty = parseDifficulty(difficulty),
    startPointName = startPointName,
    endPointName = endPointName,
    titsaBusLines = titsaBusLines,
    titsaAccessible = titsaAccessible,
    titsaAccessNotes = titsaAccessNotes,
    description = description,
    fieldWarnings = fieldWarnings,
    permitFree = permitFree,
    permitNote = permitNote,
    coordinates = coordinates.toDomain(),
    gpxSource = gpxSource,
    gpxFile = gpxFile
)

private fun TrekCoordinatesDto.toDomain(): TrekCoordinates = TrekCoordinates(
    start = start.toDomain(),
    end = end.toDomain(),
    waypoints = waypoints.map { it.toDomain() }
)

private fun GeoPointDto.toDomain(): GeoPoint = GeoPoint(
    latitude = latitude,
    longitude = longitude
)

private fun parseRegion(raw: String): TrekRegion = when (raw.uppercase()) {
    "ANAGA" -> TrekRegion.ANAGA
    "LOS_GIGANTES" -> TrekRegion.LOS_GIGANTES
    "TEIDE" -> TrekRegion.TEIDE
    "TENO" -> TrekRegion.TENO
    else -> throw IllegalArgumentException("Unsupported trek region: $raw")
}

private fun parseRouteType(raw: String): RouteType = when (raw.uppercase()) {
    "LOOP" -> RouteType.LOOP
    "ONE_WAY" -> RouteType.ONE_WAY
    else -> throw IllegalArgumentException("Unsupported route type: $raw")
}

private fun parseDifficulty(raw: String): TrekDifficulty = when (raw.uppercase()) {
    "EASY" -> TrekDifficulty.EASY
    "MODERATE" -> TrekDifficulty.MODERATE
    "HARD" -> TrekDifficulty.HARD
    else -> throw IllegalArgumentException("Unsupported trek difficulty: $raw")
}
