package cz.tenerife.guide.feature.lines

import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import kotlin.math.abs

/**
 * Location selectable in diagram search or in the offline transfer trip planner.
 */
data class PlannerPlace(
    val id: String,
    val name: String,
    val subtitle: String,
    val stopIds: List<String> = emptyList(),
    val nodeId: String? = null,
    val x: Float? = null,
    val y: Float? = null,
    val lat: Double? = null,
    val lon: Double? = null
)

/**
 * Directed stop pattern for a single GTFS or schematic bus route.
 */
data class GtfsRoutePattern(
    val routeId: String,
    val shortName: String,
    val longName: String,
    val colorHex: Long,
    val directionId: Int?,
    val stops: List<RouteDiagramStop>
)

/**
 * Single bus ride leg inside a [PlannedJourney].
 */
data class JourneyLeg(
    val routeId: String,
    val lineNumber: String,
    val routeLongName: String,
    val colorHex: Long,
    val boardStopName: String,
    val alightStopName: String,
    val stops: List<RouteDiagramStop>,
    val directionId: Int? = null,
    val upcomingDepartures: List<LegDepartureTime> = emptyList()
)

/**
 * Complete bus journey (0, 1, or 2 transfers) discovered completely offline.
 */
data class PlannedJourney(
    val id: String,
    val legs: List<JourneyLeg>,
    val transferStopNames: List<String>,
    val totalStops: Int,
    val fromGtfs: Boolean
) {
    val transferCount: Int
        get() = (legs.size - 1).coerceAtLeast(0)
}

/**
 * Offline multi-leg bus journey planner operating on TITSA GTFS route patterns or,
 * before GTFS download, on the expanded island fallback topology.
 */
object TitsaTripPlanner {

    private data class CandidateJourney(
        val legs: List<JourneyLeg>,
        val transferStopNames: List<String>,
        val nonHubTransferCount: Int,
        val totalStops: Int
    )

    private data class PatternIndexedStop(
        val patternIndex: Int,
        val stopIndex: Int,
        val stop: RouteDiagramStop,
        val nameKey: String
    )

    private data class PreindexedStop(
        val stop: RouteDiagramStop,
        val nameKey: String,
        val sigTokens: List<String>
    )

    fun planFromGtfs(
        origin: PlannerPlace,
        destination: PlannerPlace,
        patterns: List<GtfsRoutePattern>,
        maxResults: Int = 8,
        fromGtfs: Boolean = true
    ): List<PlannedJourney> {
        if (patterns.isEmpty()) return emptyList()
        if (origin.id == destination.id && origin.stopIds == destination.stopIds) return emptyList()

        val validPatterns = patterns.filter { it.stops.size >= 2 }
        if (validPatterns.isEmpty()) return emptyList()

        val originStopSet = origin.stopIds.toSet()
        val destinationStopSet = destination.stopIds.toSet()
        val originNameKey = StopGroupingHelper.normalizeForSiblingMatch(origin.name)
        val destinationNameKey = StopGroupingHelper.normalizeForSiblingMatch(destination.name)
        val originTokens = TitsaTextMatcher.significantTokens(originNameKey)
        val destinationTokens = TitsaTextMatcher.significantTokens(destinationNameKey)

        fun matchesPlace(
            indexed: PreindexedStop,
            place: PlannerPlace,
            placeStopSet: Set<String>,
            placeNameKey: String,
            placeTokens: List<String>
        ): Boolean {
            val stop = indexed.stop
            if (place.nodeId != null && stop.stopId == place.nodeId) return true
            if (stop.stopId in placeStopSet || stop.stopCode in placeStopSet) return true
            val exactNameMatch = placeNameKey.isNotEmpty() && indexed.nameKey == placeNameKey
            val tokenNameMatch = placeTokens.isNotEmpty() && indexed.sigTokens == placeTokens
            if (exactNameMatch || tokenNameMatch) {
                val pLat = place.lat
                val pLon = place.lon
                val sLat = stop.lat
                val sLon = stop.lon
                if (pLat != null && pLon != null && sLat != null && sLon != null) {
                    return StopGroupingHelper.distanceMeters(pLat, pLon, sLat, sLon) <= 650.0
                }
                return true
            }
            return false
        }

        val indexedByPattern = validPatterns.map { pattern ->
            pattern.stops.map { stop ->
                val nameKey = StopGroupingHelper.normalizeForSiblingMatch(stop.name)
                PreindexedStop(
                    stop = stop,
                    nameKey = nameKey,
                    sigTokens = TitsaTextMatcher.significantTokens(nameKey)
                )
            }
        }

        val originMatchesByPattern = HashMap<Int, List<Int>>()
        val destinationMatchesByPattern = HashMap<Int, List<Int>>()
        val byStopId = HashMap<String, MutableList<PatternIndexedStop>>()
        val byNameKey = HashMap<String, MutableList<PatternIndexedStop>>()

        indexedByPattern.forEachIndexed { pIdx, stops ->
            val oIndices = ArrayList<Int>()
            val dIndices = ArrayList<Int>()
            stops.forEachIndexed { sIdx, indexed ->
                if (matchesPlace(indexed, origin, originStopSet, originNameKey, originTokens)) {
                    oIndices.add(sIdx)
                }
                if (matchesPlace(indexed, destination, destinationStopSet, destinationNameKey, destinationTokens)) {
                    dIndices.add(sIdx)
                }
                val ref = PatternIndexedStop(pIdx, sIdx, indexed.stop, indexed.nameKey)
                byStopId.getOrPut(indexed.stop.stopId) { ArrayList() }.add(ref)
                if (indexed.nameKey.isNotEmpty()) {
                    byNameKey.getOrPut(indexed.nameKey) { ArrayList() }.add(ref)
                }
            }
            if (oIndices.isNotEmpty()) originMatchesByPattern[pIdx] = oIndices
            if (dIndices.isNotEmpty()) destinationMatchesByPattern[pIdx] = dIndices
        }

        if (originMatchesByPattern.isEmpty() || destinationMatchesByPattern.isEmpty()) {
            return emptyList()
        }

        val candidates = ArrayList<CandidateJourney>()

        // 1. Direct (0-transfer) connections
        for ((pIdx, oIndices) in originMatchesByPattern) {
            val dIndices = destinationMatchesByPattern[pIdx] ?: continue
            val bestPair = bestForwardPair(oIndices, dIndices) ?: continue
            val pattern = validPatterns[pIdx]
            val slice = pattern.stops.subList(bestPair.first, bestPair.second + 1)
            val leg = toLeg(pattern, slice)
            candidates.add(
                CandidateJourney(
                    legs = listOf(leg),
                    transferStopNames = emptyList(),
                    nonHubTransferCount = 0,
                    totalStops = slice.size
                )
            )
        }

        // 2. 1-transfer connections (keep best transfer per line pair to avoid duplicate bloat)
        val bestOneTransferByPair = HashMap<String, CandidateJourney>()
        for ((p1Idx, oIndices1) in originMatchesByPattern) {
            val p1 = validPatterns[p1Idx]
            val p1Stops = indexedByPattern[p1Idx]
            val p1LineKey = TitsaBusLineFilter.normalizeLineKey(p1.shortName)
            val firstBoardIdx = oIndices1.first()
            if (firstBoardIdx >= p1.stops.lastIndex) continue

            for (t1Idx in (firstBoardIdx + 1)..p1.stops.lastIndex) {
                val transferIndexed = p1Stops[t1Idx]
                val transferStop = transferIndexed.stop
                val nextRefs = collectCompatibleStops(transferStop, transferIndexed.nameKey, byStopId, byNameKey)

                for (nextRef in nextRefs) {
                    val p2Idx = nextRef.patternIndex
                    if (p2Idx == p1Idx) continue
                    val p2 = validPatterns[p2Idx]
                    val p2LineKey = TitsaBusLineFilter.normalizeLineKey(p2.shortName)
                    if (p2LineKey == p1LineKey) continue
                    val dIndices2 = destinationMatchesByPattern[p2Idx] ?: continue
                    val alightIdx = dIndices2.firstOrNull { it > nextRef.stopIndex } ?: continue

                    val totalStopsCount = (t1Idx - firstBoardIdx + 1) + (alightIdx - nextRef.stopIndex + 1) - 1
                    val nonHubPenalty = if (transferStop.isTransferHub || nextRef.stop.isTransferHub) 0 else 1
                    val linePairKey = "$p1LineKey>$p2LineKey"
                    val existingBest = bestOneTransferByPair[linePairKey]
                    val isBetter = existingBest == null ||
                        nonHubPenalty < existingBest.nonHubTransferCount ||
                        (nonHubPenalty == existingBest.nonHubTransferCount && totalStopsCount < existingBest.totalStops)
                    if (!isBetter) continue

                    val slice1 = p1.stops.subList(firstBoardIdx, t1Idx + 1)
                    val slice2 = p2.stops.subList(nextRef.stopIndex, alightIdx + 1)
                    bestOneTransferByPair[linePairKey] = CandidateJourney(
                        legs = listOf(toLeg(p1, slice1), toLeg(p2, slice2)),
                        transferStopNames = listOf(preferTransferDisplayName(transferStop, nextRef.stop)),
                        nonHubTransferCount = nonHubPenalty,
                        totalStops = totalStopsCount
                    )
                }
            }
        }
        candidates.addAll(bestOneTransferByPair.values)

        val distinctPreTwoTransfer = deduplicateAndRank(candidates, fromGtfs)
        if (distinctPreTwoTransfer.size >= 3 || distinctPreTwoTransfer.any { it.transferCount == 0 }) {
            return distinctPreTwoTransfer.take(maxResults)
        }

        // 3. 2-transfer connections via official (T) transfer hubs
        val firstLegBestToHub = LinkedHashMap<String, Triple<Int, Int, Int>>() // hubKey -> (p1Idx, boardIdx, t1Idx)
        for ((p1Idx, oIndices1) in originMatchesByPattern) {
            val p1Stops = indexedByPattern[p1Idx]
            val boardIdx = oIndices1.first()
            for (t1Idx in (boardIdx + 1)..p1Stops.lastIndex) {
                val indexed = p1Stops[t1Idx]
                if (!indexed.stop.isTransferHub) continue
                val hubKey = indexed.nameKey.ifEmpty { indexed.stop.stopId }
                val existing = firstLegBestToHub[hubKey]
                val dist = t1Idx - boardIdx
                if (existing == null || dist < (existing.third - existing.second)) {
                    firstLegBestToHub[hubKey] = Triple(p1Idx, boardIdx, t1Idx)
                }
            }
        }

        val lastLegBestFromHub = LinkedHashMap<String, Triple<Int, Int, Int>>() // hubKey -> (p3Idx, t2Idx, alightIdx)
        for ((p3Idx, dIndices3) in destinationMatchesByPattern) {
            val p3Stops = indexedByPattern[p3Idx]
            val alightIdx = dIndices3.last()
            for (t2Idx in 0 until alightIdx) {
                val indexed = p3Stops[t2Idx]
                if (!indexed.stop.isTransferHub) continue
                val hubKey = indexed.nameKey.ifEmpty { indexed.stop.stopId }
                val existing = lastLegBestFromHub[hubKey]
                val dist = alightIdx - t2Idx
                if (existing == null || dist < (existing.third - existing.second)) {
                    lastLegBestFromHub[hubKey] = Triple(p3Idx, t2Idx, alightIdx)
                }
            }
        }

        if (firstLegBestToHub.isNotEmpty() && lastLegBestFromHub.isNotEmpty()) {
            for (p2Idx in validPatterns.indices) {
                if (p2Idx in originMatchesByPattern && p2Idx in destinationMatchesByPattern) continue
                val p2 = validPatterns[p2Idx]
                val p2Stops = indexedByPattern[p2Idx]
                val p2LineKey = TitsaBusLineFilter.normalizeLineKey(p2.shortName)
                val hubHitsOnP2 = p2Stops.mapIndexedNotNull { idx, indexed ->
                    if (!indexed.stop.isTransferHub) null else idx to (indexed.nameKey.ifEmpty { indexed.stop.stopId })
                }
                if (hubHitsOnP2.size < 2) continue

                for ((h1Idx, h1Key) in hubHitsOnP2) {
                    val leg1Info = firstLegBestToHub[h1Key] ?: continue
                    val p1 = validPatterns[leg1Info.first]
                    if (TitsaBusLineFilter.normalizeLineKey(p1.shortName) == p2LineKey) continue

                    for ((h2Idx, h2Key) in hubHitsOnP2) {
                        if (h2Idx <= h1Idx || h2Key == h1Key) continue
                        val leg3Info = lastLegBestFromHub[h2Key] ?: continue
                        val p3 = validPatterns[leg3Info.first]
                        val p3LineKey = TitsaBusLineFilter.normalizeLineKey(p3.shortName)
                        if (p3LineKey == p2LineKey || p3LineKey == TitsaBusLineFilter.normalizeLineKey(p1.shortName)) {
                            continue
                        }

                        val slice1 = p1.stops.subList(leg1Info.second, leg1Info.third + 1)
                        val slice2 = p2.stops.subList(h1Idx, h2Idx + 1)
                        val slice3 = p3.stops.subList(leg3Info.second, leg3Info.third + 1)
                        val t1Stop = p1.stops[leg1Info.third]
                        val t2Stop = p3.stops[leg3Info.second]

                        candidates.add(
                            CandidateJourney(
                                legs = listOf(toLeg(p1, slice1), toLeg(p2, slice2), toLeg(p3, slice3)),
                                transferStopNames = listOf(t1Stop.name, t2Stop.name),
                                nonHubTransferCount = 0,
                                totalStops = slice1.size + slice2.size + slice3.size - 2
                            )
                        )
                    }
                }
            }
        }

        val withTwoTransfers = deduplicateAndRank(candidates, fromGtfs)
        if (withTwoTransfers.isNotEmpty()) {
            return withTwoTransfers.take(maxResults)
        }

        // 4. 3-transfer connections via two intermediate (T) hubs (bounded to top 3 shortest segments per hub pair)
        if (firstLegBestToHub.isNotEmpty() && lastLegBestFromHub.isNotEmpty()) {
            val segmentsByHubPair = HashMap<Pair<String, String>, MutableList<Triple<Int, Int, Int>>>()
            for (pIdx in validPatterns.indices) {
                val pStops = indexedByPattern[pIdx]
                val hits = pStops.mapIndexedNotNull { idx, indexed ->
                    if (indexed.stop.isTransferHub) idx to (indexed.nameKey.ifEmpty { indexed.stop.stopId }) else null
                }
                for (i in hits.indices) {
                    val (h1Idx, h1Key) = hits[i]
                    for (j in (i + 1) until hits.size) {
                        val (h2Idx, h2Key) = hits[j]
                        if (h2Key != h1Key) {
                            segmentsByHubPair
                                .getOrPut(h1Key to h2Key) { ArrayList() }
                                .add(Triple(pIdx, h1Idx, h2Idx))
                        }
                    }
                }
            }

            val hubSegmentsByStart = HashMap<String, MutableList<Pair<String, Triple<Int, Int, Int>>>>()
            for ((pair, segs) in segmentsByHubPair) {
                val top3 = segs.sortedBy { it.third - it.second }.take(3)
                val bucket = hubSegmentsByStart.getOrPut(pair.first) { ArrayList() }
                top3.forEach { bucket.add(pair.second to it) }
            }

            for ((h1Key, leg1Info) in firstLegBestToHub) {
                val p1 = validPatterns[leg1Info.first]
                val l1 = TitsaBusLineFilter.normalizeLineKey(p1.shortName)
                for ((midHubKey, seg2) in hubSegmentsByStart[h1Key].orEmpty()) {
                    val p2 = validPatterns[seg2.first]
                    val l2 = TitsaBusLineFilter.normalizeLineKey(p2.shortName)
                    if (l2 == l1) continue
                    for ((endHubKey, seg3) in hubSegmentsByStart[midHubKey].orEmpty()) {
                        val p3 = validPatterns[seg3.first]
                        val l3 = TitsaBusLineFilter.normalizeLineKey(p3.shortName)
                        if (l3 == l2 || l3 == l1) continue
                        val leg4Info = lastLegBestFromHub[endHubKey] ?: continue
                        val p4 = validPatterns[leg4Info.first]
                        val l4 = TitsaBusLineFilter.normalizeLineKey(p4.shortName)
                        if (l4 == l3 || l4 == l2 || l4 == l1) continue

                        val s1 = p1.stops.subList(leg1Info.second, leg1Info.third + 1)
                        val s2 = p2.stops.subList(seg2.second, seg2.third + 1)
                        val s3 = p3.stops.subList(seg3.second, seg3.third + 1)
                        val s4 = p4.stops.subList(leg4Info.second, leg4Info.third + 1)
                        candidates.add(
                            CandidateJourney(
                                legs = listOf(toLeg(p1, s1), toLeg(p2, s2), toLeg(p3, s3), toLeg(p4, s4)),
                                transferStopNames = listOf(
                                    p1.stops[leg1Info.third].name,
                                    p2.stops[seg2.third].name,
                                    p4.stops[leg4Info.second].name
                                ),
                                nonHubTransferCount = 0,
                                totalStops = s1.size + s2.size + s3.size + s4.size - 3
                            )
                        )
                    }
                }
            }
        }

        return deduplicateAndRank(candidates, fromGtfs).take(maxResults)
    }

    fun planFromFallback(
        originNodeId: String,
        destinationNodeId: String,
        maxResults: Int = 6
    ): List<PlannedJourney> {
        val nodeById = TitsaIslandNetworkData.nodes.associateBy { it.id }
        val originNode = nodeById[originNodeId] ?: return emptyList()
        val destNode = nodeById[destinationNodeId] ?: return emptyList()
        val routeByKey = TitsaIslandNetworkData.fallbackBusRoutes.associateBy {
            TitsaBusLineFilter.normalizeLineKey(it.shortName)
        }

        val patterns = ArrayList<GtfsRoutePattern>()
        for ((lineKey, nodeIds) in TitsaIslandNetworkData.fallbackRouteNodeIds) {
            if (nodeIds.size < 2) continue
            val route = routeByKey[lineKey] ?: continue
            val forwardStops = nodeIds.mapIndexedNotNull { index, nodeId ->
                val node = nodeById[nodeId] ?: return@mapIndexedNotNull null
                RouteDiagramStop(
                    stopId = node.id,
                    stopCode = node.id.uppercase(),
                    name = node.name,
                    isTransferHub = node.isTransferHub,
                    platformCode = null,
                    sequence = index + 1,
                    x = node.x,
                    y = node.y
                )
            }
            if (forwardStops.size < 2) continue
            patterns.add(
                GtfsRoutePattern(
                    routeId = route.routeId,
                    shortName = route.shortName,
                    longName = route.longName,
                    colorHex = route.colorHex,
                    directionId = 0,
                    stops = forwardStops
                )
            )
            val reverseStops = forwardStops.reversed().mapIndexed { index, stop ->
                stop.copy(sequence = index + 1)
            }
            patterns.add(
                GtfsRoutePattern(
                    routeId = route.routeId,
                    shortName = route.shortName,
                    longName = route.longName,
                    colorHex = route.colorHex,
                    directionId = 1,
                    stops = reverseStops
                )
            )
        }

        val originPlace = PlannerPlace(
            id = "node_${originNode.id}",
            name = originNode.name,
            subtitle = originNode.region,
            stopIds = listOf(originNode.id),
            nodeId = originNode.id,
            x = originNode.x,
            y = originNode.y
        )
        val destPlace = PlannerPlace(
            id = "node_${destNode.id}",
            name = destNode.name,
            subtitle = destNode.region,
            stopIds = listOf(destNode.id),
            nodeId = destNode.id,
            x = destNode.x,
            y = destNode.y
        )
        return planFromGtfs(
            origin = originPlace,
            destination = destPlace,
            patterns = patterns,
            maxResults = maxResults,
            fromGtfs = false
        )
    }

    private fun bestForwardPair(
        boardIndices: List<Int>,
        alightIndices: List<Int>
    ): Pair<Int, Int>? {
        var bestPair: Pair<Int, Int>? = null
        var bestSpan = Int.MAX_VALUE
        for (b in boardIndices) {
            for (a in alightIndices) {
                if (a > b && (a - b) < bestSpan) {
                    bestSpan = a - b
                    bestPair = b to a
                }
            }
        }
        return bestPair
    }

    private fun collectCompatibleStops(
        anchor: RouteDiagramStop,
        anchorNameKey: String,
        byStopId: Map<String, List<PatternIndexedStop>>,
        byNameKey: Map<String, List<PatternIndexedStop>>
    ): List<PatternIndexedStop> {
        val result = ArrayList<PatternIndexedStop>()
        val seenKeys = HashSet<Long>()

        byStopId[anchor.stopId].orEmpty().forEach { ref ->
            val unique = (ref.patternIndex.toLong() shl 20) or ref.stopIndex.toLong()
            if (seenKeys.add(unique)) result.add(ref)
        }

        if (anchorNameKey.isNotEmpty()) {
            byNameKey[anchorNameKey].orEmpty().forEach { ref ->
                val unique = (ref.patternIndex.toLong() shl 20) or ref.stopIndex.toLong()
                if (seenKeys.add(unique)) {
                    val compatible = areCompatibleTransferStops(anchor, ref.stop)
                    if (compatible) result.add(ref)
                }
            }
        }
        return result
    }

    private fun areCompatibleTransferStops(a: RouteDiagramStop, b: RouteDiagramStop): Boolean {
        if (a.stopId == b.stopId) return true
        val aLat = a.lat
        val aLon = a.lon
        val bLat = b.lat
        val bLon = b.lon
        if (aLat != null && aLon != null && bLat != null && bLon != null) {
            return StopGroupingHelper.distanceMeters(aLat, aLon, bLat, bLon) <= 500.0
        }
        val ax = a.x
        val ay = a.y
        val bx = b.x
        val by = b.y
        if (ax != null && ay != null && bx != null && by != null) {
            return abs(ax - bx) <= 0.02f && abs(ay - by) <= 0.02f
        }
        return StopGroupingHelper.normalizeForSiblingMatch(a.name) ==
            StopGroupingHelper.normalizeForSiblingMatch(b.name)
    }

    private fun preferTransferDisplayName(a: RouteDiagramStop, b: RouteDiagramStop): String {
        return when {
            a.isTransferHub -> a.name
            b.isTransferHub -> b.name
            a.name.length >= b.name.length -> a.name
            else -> b.name
        }
    }

    private fun toLeg(
        pattern: GtfsRoutePattern,
        stopsSlice: List<RouteDiagramStop>
    ): JourneyLeg {
        val normalizedStops = stopsSlice.toList()
        return JourneyLeg(
            routeId = pattern.routeId,
            lineNumber = pattern.shortName,
            routeLongName = pattern.longName,
            colorHex = pattern.colorHex,
            boardStopName = normalizedStops.first().name,
            alightStopName = normalizedStops.last().name,
            stops = normalizedStops,
            directionId = pattern.directionId
        )
    }

    private fun deduplicateAndRank(
        candidates: List<CandidateJourney>,
        fromGtfs: Boolean
    ): List<PlannedJourney> {
        val sorted = candidates.sortedWith(
            compareBy<CandidateJourney>(
                { it.legs.size },
                { it.nonHubTransferCount },
                { it.totalStops },
                { it.legs.joinToString("-") { leg -> leg.lineNumber } }
            )
        )
        val seenSignatures = HashSet<String>()
        val result = ArrayList<PlannedJourney>()
        for (item in sorted) {
            val lineSig = item.legs.joinToString(">") {
                TitsaBusLineFilter.normalizeLineKey(it.lineNumber)
            }
            val transferSig = item.transferStopNames.joinToString("|") {
                StopGroupingHelper.normalizeForSiblingMatch(it)
            }
            val signature = "$lineSig@$transferSig"
            if (!seenSignatures.add(signature)) continue
            result.add(
                PlannedJourney(
                    id = "j_${result.size}_$lineSig",
                    legs = item.legs,
                    transferStopNames = item.transferStopNames,
                    totalStops = item.totalStops,
                    fromGtfs = fromGtfs
                )
            )
        }
        return result
    }
}
