package cz.tenerife.guide.feature.lines

import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.model.treks.GeoPoint

/**
 * Nearby TITSA bus stop resolved offline from GTFS stops or the core island network.
 */
data class NearestBusStop(
    val id: String,
    val name: String,
    val stopCode: String?,
    val stopIds: List<String>,
    val nodeId: String?,
    val coordinates: GeoPoint,
    val distanceKm: Double,
    val walkingMinutes: Int,
    val isTransferHub: Boolean,
    val linesPreview: List<String>,
    val fromGtfs: Boolean
) {
    fun toPlannerPlace(): PlannerPlace = PlannerPlace(
        id = id,
        name = name,
        subtitle = stopCode?.let { "#$it" } ?: "",
        stopIds = stopIds,
        nodeId = nodeId,
        lat = coordinates.latitude,
        lon = coordinates.longitude
    )
}

/**
 * Pure-Kotlin offline finder returning the 3 closest distinct TITSA bus stops to a GPS/Demo origin.
 */
object TitsaNearestStopFinder {

    private const val DEDUP_DISTANCE_METERS = 350.0
    private val PLATFORM_SUFFIX_REGEX = Regex(
        """\s*(\((D[ÁA]RSENA|AND[ÉE]N|PLATAFORMA)[^)]*\)|-\s*(D[ÁA]RSENA|AND[ÉE]N|PLATAFORMA)\s*\w+|\b(D[ÁA]RSENA|AND[ÉE]N)\s*\d+\b)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val NON_HUB_FALLBACK_COORDS: Map<String, GeoPoint> = mapOf(
        "san_andres" to GeoPoint(28.5048, -16.1931),
        "las_teresitas" to GeoPoint(28.5082, -16.1856),
        "cruz_del_carmen" to GeoPoint(28.5306, -16.2804),
        "taborno" to GeoPoint(28.5540, -16.2654),
        "afur" to GeoPoint(28.5536, -16.2484),
        "el_bailadero" to GeoPoint(28.5511, -16.2089),
        "taganana" to GeoPoint(28.5612, -16.2156),
        "almaciga" to GeoPoint(28.5718, -16.1981),
        "igueste" to GeoPoint(28.5269, -16.1561),
        "chamorga" to GeoPoint(28.5653, -16.1617),
        "tegueste" to GeoPoint(28.5236, -16.3364),
        "bajamar" to GeoPoint(28.5553, -16.3458),
        "punta_del_hidalgo" to GeoPoint(28.5720, -16.3282),
        "garachico" to GeoPoint(28.3736, -16.7644),
        "los_silos" to GeoPoint(28.3665, -16.8169),
        "punta_de_teno" to GeoPoint(28.3422, -16.9225),
        "masca" to GeoPoint(28.3054, -16.8404),
        "los_gigantes" to GeoPoint(28.2454, -16.8414),
        "vilaflor" to GeoPoint(28.1589, -16.6361),
        "arona" to GeoPoint(28.0996, -16.6808),
        "el_medano" to GeoPoint(28.0462, -16.5364),
        "las_galletas" to GeoPoint(28.0076, -16.6606),
        "parador_canadas" to GeoPoint(28.2238, -16.6269)
    )

    private data class CandidateWithDistance(
        val stop: GtfsStopEntity,
        val point: GeoPoint,
        val distanceKm: Double,
        val normalizedBaseName: String
    )

    fun findNearestFromGtfsStops(
        origin: GeoPoint,
        stops: List<GtfsStopEntity>,
        limit: Int = 3
    ): List<NearestBusStop> {
        if (limit <= 0 || stops.isEmpty()) return emptyList()

        val sortedCandidates = stops.mapNotNull { stop ->
            val lat = stop.stopLat ?: return@mapNotNull null
            val lon = stop.stopLon ?: return@mapNotNull null
            if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
            if (lat !in 27.90..28.70 || lon !in -17.05..-16.00) return@mapNotNull null
            val pt = GeoPoint(lat, lon)
            CandidateWithDistance(
                stop = stop,
                point = pt,
                distanceKm = TenerifeLocationHelper.distanceKm(origin, pt),
                normalizedBaseName = normalizeStopBaseName(stop.stopName)
            )
        }.sortedBy { it.distanceKm }

        if (sortedCandidates.isEmpty()) return emptyList()

        val grouped = mutableListOf<MutableList<CandidateWithDistance>>()
        for (candidate in sortedCandidates) {
            val matchingGroup = grouped.firstOrNull { group ->
                val anchor = group.first()
                val sameParent = !candidate.stop.parentStation.isNullOrBlank() &&
                    candidate.stop.parentStation == anchor.stop.parentStation
                val sameBaseNearby = candidate.normalizedBaseName.isNotEmpty() &&
                    candidate.normalizedBaseName == anchor.normalizedBaseName &&
                    StopGroupingHelper.distanceMeters(
                        anchor.point.latitude,
                        anchor.point.longitude,
                        candidate.point.latitude,
                        candidate.point.longitude
                    ) <= DEDUP_DISTANCE_METERS
                sameParent || sameBaseNearby
            }
            if (matchingGroup != null) {
                matchingGroup.add(candidate)
            } else {
                grouped.add(mutableListOf(candidate))
                // Once we have enough distinct groups past a safe margin, stop clustering the rest of 4000+ stops.
                if (grouped.size >= limit && candidate.distanceKm > grouped[limit - 1].first().distanceKm + 0.5) {
                    break
                }
            }
        }

        return grouped.take(limit).map { group ->
            val closest = group.first()
            val displayName = group
                .map { it.stop.stopName.trim() }
                .filter { it.isNotEmpty() }
                .maxWithOrNull(
                    compareBy<String>(
                        { chCountNonAscii(it) > 0 },
                        { !PLATFORM_SUFFIX_REGEX.containsMatchIn(it) },
                        { it.length }
                    )
                ) ?: closest.stop.stopName.trim()

            val allStopIds = group.map { it.stop.stopId }.distinct()
            val primaryCode = group.firstNotNullOfOrNull {
                it.stop.stopCode?.trim()?.takeIf { code -> code.isNotEmpty() }
            } ?: closest.stop.stopId

            NearestBusStop(
                id = "nearest_gtfs_${closest.stop.stopId}",
                name = displayName,
                stopCode = primaryCode,
                stopIds = allStopIds,
                nodeId = null,
                coordinates = closest.point,
                distanceKm = closest.distanceKm,
                walkingMinutes = TenerifeLocationHelper.estimateWalkingMinutes(closest.distanceKm),
                isTransferHub = group.any { TitsaBusLineFilter.isTransferStopName(it.stop.stopName) },
                linesPreview = emptyList(),
                fromGtfs = true
            )
        }
    }

    fun findNearestFromOfflineFallback(
        origin: GeoPoint,
        limit: Int = 3
    ): List<NearestBusStop> {
        if (limit <= 0) return emptyList()
        val nodesById = TitsaIslandNetworkData.nodes.associateBy { it.id }
        val candidates = mutableListOf<NearestBusStop>()
        val seenIds = mutableSetOf<String>()

        for (hub in TenerifeStationWeatherProvider.TRANSFER_HUBS) {
            val node = nodesById[hub.hubKey]
            val point = GeoPoint(hub.lat, hub.lon)
            val distKm = TenerifeLocationHelper.distanceKm(origin, point)
            seenIds.add(hub.hubKey)
            candidates.add(
                NearestBusStop(
                    id = "nearest_node_${hub.hubKey}",
                    name = node?.name ?: hub.keywords.firstOrNull().orEmpty(),
                    stopCode = null,
                    stopIds = emptyList(),
                    nodeId = hub.hubKey,
                    coordinates = point,
                    distanceKm = distKm,
                    walkingMinutes = TenerifeLocationHelper.estimateWalkingMinutes(distKm),
                    isTransferHub = node?.isTransferHub ?: true,
                    linesPreview = node?.lines.orEmpty().take(6),
                    fromGtfs = false
                )
            )
        }

        for ((nodeId, point) in NON_HUB_FALLBACK_COORDS) {
            if (!seenIds.add(nodeId)) continue
            val node = nodesById[nodeId] ?: continue
            val distKm = TenerifeLocationHelper.distanceKm(origin, point)
            candidates.add(
                NearestBusStop(
                    id = "nearest_node_$nodeId",
                    name = node.name,
                    stopCode = null,
                    stopIds = emptyList(),
                    nodeId = node.id,
                    coordinates = point,
                    distanceKm = distKm,
                    walkingMinutes = TenerifeLocationHelper.estimateWalkingMinutes(distKm),
                    isTransferHub = node.isTransferHub,
                    linesPreview = node.lines.take(6),
                    fromGtfs = false
                )
            )
        }

        return candidates.sortedBy { it.distanceKm }.take(limit)
    }

    private fun normalizeStopBaseName(name: String): String {
        val stripped = PLATFORM_SUFFIX_REGEX.replace(name.trim(), "")
        return StopGroupingHelper.normalizeForSiblingMatch(stripped)
    }

    private fun chCountNonAscii(text: String): Int = text.count { it.code > 127 }
}
