package cz.tenerife.guide.core.data.transport.gtfs

import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import java.text.Normalizer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Represents a logical bus station grouping one or more physical GTFS stop poles.
 */
data class StopSearchGroup(
    val primaryStop: GtfsStopEntity,
    val stops: List<GtfsStopEntity>
) {
    val displayName: String
        get() = stops
            .map { it.stopName.trim() }
            .filter { it.isNotEmpty() }
            .maxWithOrNull(
                compareBy<String>(
                    { hasDiacritics(it) },
                    { it.length }
                )
            )
            ?: primaryStop.stopName

    val allStopIds: List<String>
        get() = stops.map { it.stopId }.distinct()

    val allStopCodes: List<String>
        get() = stops.map { stop ->
            stop.stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stop.stopId
        }.distinct()

    val isBidirectional: Boolean
        get() = stops.size > 1

    private fun hasDiacritics(value: String): Boolean {
        for (i in 0 until value.length) {
            if (value[i].code > 127) return true
        }
        return false
    }
}

/**
 * Helpers for accent-insensitive GTFS stop search and $O(N)$ bucketed proximity pairing
 * of opposite-direction bus stops, implemented without [Regex] overhead.
 */
object StopGroupingHelper {

    const val MAX_SIBLING_DISTANCE_METERS = 500.0
    const val LAT_DELTA_DEGREES = 0.005
    const val LON_DELTA_DEGREES = 0.006

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun normalizeStopName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return ""

        val hasNonAscii = trimmed.any { it.code > 127 }
        val source = if (hasNonAscii) {
            Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        } else {
            trimmed
        }

        val sb = StringBuilder(source.length)
        var lastWasSpace = true
        for (i in 0 until source.length) {
            val ch = source[i]
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            ) {
                continue
            }
            if (ch.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(ch.uppercaseChar())
                lastWasSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    fun normalizeForSiblingMatch(name: String): String {
        val norm = normalizeStopName(name)
        return if (norm.endsWith("(T)")) {
            norm.substring(0, norm.length - 3).trimEnd()
        } else {
            norm
        }
    }

    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun isSiblingStop(
        anchor: GtfsStopEntity,
        candidate: GtfsStopEntity,
        maxDistanceMeters: Double = MAX_SIBLING_DISTANCE_METERS
    ): Boolean {
        if (anchor.stopId == candidate.stopId) return true

        val anchorParent = anchor.parentStation?.trim()?.takeIf { it.isNotEmpty() }
        val candidateParent = candidate.parentStation?.trim()?.takeIf { it.isNotEmpty() }
        if (anchorParent == candidate.stopId ||
            candidateParent == anchor.stopId ||
            (anchorParent != null && anchorParent == candidateParent)
        ) {
            return true
        }

        if (normalizeForSiblingMatch(anchor.stopName) != normalizeForSiblingMatch(candidate.stopName)) {
            return false
        }

        return isWithinDistance(anchor, candidate, maxDistanceMeters)
    }

    fun searchAndGroupStops(
        allStops: List<GtfsStopEntity>,
        query: String,
        limit: Int = 30
    ): List<StopSearchGroup> {
        val trimmed = query.trim()
        val expandedQuery = TitsaTextMatcher.expandedString(trimmed)
        val queryTokens = TitsaTextMatcher.significantTokens(trimmed)
        val normalizedQuery = normalizeStopName(trimmed)
        if ((expandedQuery.isEmpty() && normalizedQuery.isEmpty()) || allStops.isEmpty()) {
            return emptyList()
        }

        val directMatches = allStops.filter { stop ->
            TitsaTextMatcher.matchesPrecomputed(
                expandedCandidate = TitsaTextMatcher.expandedString(stop.stopName),
                candidateSignificantTokens = TitsaTextMatcher.significantTokens(stop.stopName),
                expandedQuery = expandedQuery,
                querySignificantTokens = queryTokens
            ) ||
                stop.stopId.contains(trimmed, ignoreCase = true) ||
                (stop.stopCode ?: "").contains(trimmed, ignoreCase = true)
        }
        if (directMatches.isEmpty()) return emptyList()

        // O(N) bucket indexing so large GTFS catalogs (4,000+ stops) never do O(M * N) scans
        val byNormName = HashMap<String, MutableList<GtfsStopEntity>>(allStops.size / 2 + 1)
        val byParent = HashMap<String, MutableList<GtfsStopEntity>>()
        val byStopId = HashMap<String, GtfsStopEntity>(allStops.size)
        val siblingNormById = HashMap<String, String>(allStops.size)

        for (stop in allStops) {
            byStopId[stop.stopId] = stop
            val sibNorm = normalizeForSiblingMatch(stop.stopName)
            siblingNormById[stop.stopId] = sibNorm
            byNormName.getOrPut(sibNorm) { ArrayList(2) }.add(stop)
            val parent = stop.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            if (parent != null) {
                byParent.getOrPut(parent) { ArrayList(2) }.add(stop)
            }
        }

        val collectedById = LinkedHashMap<String, GtfsStopEntity>()
        fun addIfSibling(anchor: GtfsStopEntity, candidate: GtfsStopEntity) {
            if (candidate.stopId in collectedById) return
            val anchorParent = anchor.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            val candParent = candidate.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            val parentMatch = anchorParent == candidate.stopId ||
                candParent == anchor.stopId ||
                (anchorParent != null && anchorParent == candParent)
            if (parentMatch) {
                collectedById[candidate.stopId] = candidate
                return
            }
            if (siblingNormById[anchor.stopId] == siblingNormById[candidate.stopId] &&
                isWithinDistance(anchor, candidate, MAX_SIBLING_DISTANCE_METERS)
            ) {
                collectedById[candidate.stopId] = candidate
            }
        }

        for (match in directMatches) {
            collectedById[match.stopId] = match
        }
        for (match in directMatches) {
            val sibNorm = siblingNormById[match.stopId].orEmpty()
            byNormName[sibNorm].orEmpty().forEach { addIfSibling(match, it) }
            val parent = match.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            if (parent != null) {
                byStopId[parent]?.let { addIfSibling(match, it) }
                byParent[parent].orEmpty().forEach { addIfSibling(match, it) }
            }
            byParent[match.stopId].orEmpty().forEach { addIfSibling(match, it) }
        }

        val visited = HashSet<String>(collectedById.size)
        val groups = ArrayList<StopSearchGroup>()

        for (seed in collectedById.values) {
            if (!visited.add(seed.stopId)) continue
            val cluster = ArrayList<GtfsStopEntity>()
            val queue = ArrayDeque<GtfsStopEntity>()
            queue.add(seed)

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                cluster.add(current)

                val currentParent = current.parentStation?.trim()?.takeIf { it.isNotEmpty() }
                val sibNorm = siblingNormById[current.stopId].orEmpty()

                fun checkBucket(bucket: List<GtfsStopEntity>?) {
                    if (bucket == null) return
                    for (candidate in bucket) {
                        if (candidate.stopId !in collectedById || candidate.stopId in visited) continue
                        val candParent = candidate.parentStation?.trim()?.takeIf { it.isNotEmpty() }
                        val sameParent = currentParent == candidate.stopId ||
                            candParent == current.stopId ||
                            (currentParent != null && currentParent == candParent)
                        val sameSib = siblingNormById[current.stopId] == siblingNormById[candidate.stopId] &&
                            isWithinDistance(current, candidate, MAX_SIBLING_DISTANCE_METERS)
                        if (sameParent || sameSib) {
                            visited.add(candidate.stopId)
                            queue.add(candidate)
                        }
                    }
                }

                checkBucket(byNormName[sibNorm])
                if (currentParent != null) {
                    byStopId[currentParent]?.let { parentEntity ->
                        if (parentEntity.stopId in collectedById && visited.add(parentEntity.stopId)) {
                            queue.add(parentEntity)
                        }
                    }
                    checkBucket(byParent[currentParent])
                }
                checkBucket(byParent[current.stopId])
            }

            val sortedCluster = cluster.sortedBy { it.stopId }
            val primary = sortedCluster.firstOrNull { stop ->
                stop.stopId.equals(trimmed, ignoreCase = true) ||
                    stop.stopCode.equals(trimmed, ignoreCase = true)
            } ?: sortedCluster.first()

            groups.add(StopSearchGroup(primaryStop = primary, stops = sortedCluster))
        }

        val finalExpandedQuery = expandedQuery.ifEmpty { normalizedQuery }
        return groups
            .sortedWith(
                compareBy<StopSearchGroup>(
                    { groupPriority(it, trimmed, finalExpandedQuery) },
                    { normalizeStopName(it.displayName) },
                    { it.primaryStop.stopId }
                )
            )
            .take(limit)
    }

    private fun isWithinDistance(
        anchor: GtfsStopEntity,
        candidate: GtfsStopEntity,
        maxDistanceMeters: Double
    ): Boolean {
        val aLat = anchor.stopLat ?: return false
        val aLon = anchor.stopLon ?: return false
        val cLat = candidate.stopLat ?: return false
        val cLon = candidate.stopLon ?: return false
        return distanceMeters(aLat, aLon, cLat, cLon) <= maxDistanceMeters
    }

    private fun groupPriority(
        group: StopSearchGroup,
        rawQuery: String,
        expandedQuery: String
    ): Int {
        val exactIdOrCode = group.stops.any { stop ->
            stop.stopId.equals(rawQuery, ignoreCase = true) ||
                stop.stopCode.equals(rawQuery, ignoreCase = true)
        }
        if (exactIdOrCode) return 0

        val normalizedName = TitsaTextMatcher.expandedString(group.displayName)
        if (normalizedName == expandedQuery) return 1
        if (normalizedName.startsWith(expandedQuery)) return 2
        if (normalizedName.contains(expandedQuery)) return 3
        if (TitsaTextMatcher.matches(group.displayName, rawQuery)) return 3
        return 4
    }
}
