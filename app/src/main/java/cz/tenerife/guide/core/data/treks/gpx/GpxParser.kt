package cz.tenerife.guide.core.data.treks.gpx

import cz.tenerife.guide.core.model.treks.GeoPoint
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.TrekCoordinates
import cz.tenerife.guide.core.model.treks.TrekDifficulty
import cz.tenerife.guide.core.model.treks.TrekRegion
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Offline summary extracted from a user-provided GPX file.
 */
data class ParsedGpxTrack(
    val suggestedName: String?,
    val suggestedDescription: String?,
    val coordinates: TrekCoordinates,
    val distanceKm: Double,
    val elevationGainM: Int,
    val estimatedDurationMinutes: Int,
    val routeType: RouteType,
    val difficulty: TrekDifficulty,
    val suggestedRegion: TrekRegion,
    val pointCount: Int
)

/**
 * Parses GPX 1.0 / 1.1 XML tracks safely without network access or DTD expansion.
 */
object GpxParser {

    const val MAX_GPX_BYTES: Int = 15 * 1024 * 1024
    const val MAX_SAMPLED_WAYPOINTS: Int = 12
    private const val EARTH_RADIUS_KM = 6371.0
    private const val ELEVATION_HYSTERESIS_M = 3.0
    private val DOCTYPE_OR_ENTITY_REGEX = Regex("<!\\s*(DOCTYPE|ENTITY)\\b", RegexOption.IGNORE_CASE)

    private data class RawTrackPoint(
        val lat: Double,
        val lon: Double,
        val ele: Double?
    )

    fun parse(xmlContent: String): Result<ParsedGpxTrack> = runCatching {
        val trimmed = xmlContent.trim().removePrefix("\uFEFF")
        require(trimmed.isNotEmpty()) { "GPX file is empty." }
        require(trimmed.toByteArray(Charsets.UTF_8).size <= MAX_GPX_BYTES) {
            "GPX file exceeds the 15 MB size limit."
        }
        require(!DOCTYPE_OR_ENTITY_REGEX.containsMatchIn(trimmed)) {
            "GPX contains disallowed XML DOCTYPE or ENTITY declarations."
        }

        val doc = newSecureDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        val root = doc.documentElement ?: error("Missing XML root element.")
        require(localNameOf(root).equals("gpx", ignoreCase = true)) {
            "Root XML element must be <gpx>."
        }

        val metadataEl = firstDirectChild(root, "metadata")
        val firstTrkEl = firstDirectChild(root, "trk")
        val firstRteEl = firstDirectChild(root, "rte")

        val suggestedName = listOfNotNull(
            firstTrkEl?.let { directChildText(it, "name") },
            metadataEl?.let { directChildText(it, "name") },
            firstRteEl?.let { directChildText(it, "name") },
            directChildText(root, "name")
        ).firstOrNull { it.isNotBlank() }

        val suggestedDescription = listOfNotNull(
            firstTrkEl?.let { directChildText(it, "desc") },
            metadataEl?.let { directChildText(it, "desc") },
            firstRteEl?.let { directChildText(it, "desc") },
            directChildText(root, "desc"),
            firstTrkEl?.let { directChildText(it, "cmt") },
            firstRteEl?.let { directChildText(it, "cmt") }
        ).firstOrNull { it.isNotBlank() }

        val points = extractTrackPoints(root)
            .ifEmpty { extractRoutePoints(root) }
            .ifEmpty { extractWaypointPoints(root) }

        require(points.size >= 2) {
            "GPX file must contain at least 2 valid track, route, or waypoint coordinates."
        }

        val distanceKmRaw = computeTotalDistanceKm(points)
        val distanceKm = ((distanceKmRaw * 10.0).roundToInt() / 10.0).coerceAtLeast(
            if (distanceKmRaw > 0.0) 0.1 else 0.0
        )
        val elevationGainM = computeElevationGain(points)
        val durationMinutes = computeNaismithMinutes(distanceKmRaw, elevationGainM)

        val first = points.first()
        val last = points.last()
        val startEndDistanceKm = haversineKm(first.lat, first.lon, last.lat, last.lon)
        val routeType = if (distanceKmRaw > 1.0 && startEndDistanceKm < 0.35) {
            RouteType.LOOP
        } else {
            RouteType.ONE_WAY
        }

        val difficulty = when {
            distanceKm >= 14.0 || elevationGainM >= 750 -> TrekDifficulty.HARD
            distanceKm <= 6.5 && elevationGainM <= 250 -> TrekDifficulty.EASY
            else -> TrekDifficulty.MODERATE
        }

        val avgLat = points.sumOf { it.lat } / points.size
        val avgLon = points.sumOf { it.lon } / points.size
        val region = detectRegion(avgLat, avgLon)

        val sampledWaypoints = sampleIntermediateWaypoints(points, MAX_SAMPLED_WAYPOINTS)
        val coordinates = TrekCoordinates(
            start = GeoPoint(first.lat, first.lon),
            end = GeoPoint(last.lat, last.lon),
            waypoints = sampledWaypoints
        )

        ParsedGpxTrack(
            suggestedName = suggestedName,
            suggestedDescription = suggestedDescription,
            coordinates = coordinates,
            distanceKm = distanceKm,
            elevationGainM = elevationGainM,
            estimatedDurationMinutes = durationMinutes,
            routeType = routeType,
            difficulty = difficulty,
            suggestedRegion = region,
            pointCount = points.size
        )
    }

    private fun newSecureDocumentBuilder(): DocumentBuilder {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isXIncludeAware = false
            isExpandEntityReferences = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        return factory.newDocumentBuilder().apply {
            setEntityResolver { _, _ -> InputSource(StringReader("")) }
        }
    }

    private fun extractTrackPoints(root: Element): List<RawTrackPoint> {
        val out = mutableListOf<RawTrackPoint>()
        for (trk in directChildren(root, "trk")) {
            for (seg in directChildren(trk, "trkseg")) {
                for (pt in directChildren(seg, "trkpt")) {
                    parsePoint(pt)?.let(out::add)
                }
            }
        }
        return out
    }

    private fun extractRoutePoints(root: Element): List<RawTrackPoint> {
        val out = mutableListOf<RawTrackPoint>()
        for (rte in directChildren(root, "rte")) {
            for (pt in directChildren(rte, "rtept")) {
                parsePoint(pt)?.let(out::add)
            }
        }
        return out
    }

    private fun extractWaypointPoints(root: Element): List<RawTrackPoint> =
        directChildren(root, "wpt").mapNotNull(::parsePoint)

    private fun parsePoint(element: Element): RawTrackPoint? {
        val lat = element.getAttribute("lat").trim().replace(',', '.').toDoubleOrNull() ?: return null
        val lon = element.getAttribute("lon").trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            return null
        }
        val ele = directChildText(element, "ele")
            ?.replace(',', '.')
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it in -500.0..9000.0 }
        return RawTrackPoint(lat = lat, lon = lon, ele = ele)
    }

    private fun computeTotalDistanceKm(points: List<RawTrackPoint>): Double {
        var total = 0.0
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            total += haversineKm(prev.lat, prev.lon, curr.lat, curr.lon)
        }
        return total
    }

    private fun computeElevationGain(points: List<RawTrackPoint>): Int {
        val elevations = points.mapNotNull { it.ele }
        if (elevations.size < 2) return 0
        var refEle = elevations.first()
        var totalGain = 0.0
        for (i in 1 until elevations.size) {
            val ele = elevations[i]
            val diff = ele - refEle
            if (diff >= ELEVATION_HYSTERESIS_M) {
                totalGain += diff
                refEle = ele
            } else if (-diff >= ELEVATION_HYSTERESIS_M) {
                refEle = ele
            }
        }
        return totalGain.roundToInt().coerceAtLeast(0)
    }

    private fun computeNaismithMinutes(distanceKm: Double, elevationGainM: Int): Int {
        val hours = (distanceKm / 4.0) + (elevationGainM / 600.0)
        return (hours * 60.0).roundToInt().coerceAtLeast(15)
    }

    private fun detectRegion(lat: Double, lon: Double): TrekRegion = when {
        lat >= 28.48 && lon >= -16.40 -> TrekRegion.ANAGA
        lat >= 28.28 && lon <= -16.75 -> TrekRegion.TENO
        lat < 28.28 && lon <= -16.75 -> TrekRegion.LOS_GIGANTES
        lat < 28.18 -> TrekRegion.SOUTH_MEDANO
        lat >= 28.29 && lon > -16.75 -> TrekRegion.SANTA_CRUZ_NORTH
        else -> TrekRegion.TEIDE
    }

    private fun sampleIntermediateWaypoints(
        points: List<RawTrackPoint>,
        maxCount: Int
    ): List<GeoPoint> {
        if (points.size <= 2 || maxCount <= 0) return emptyList()
        val interior = points.subList(1, points.size - 1)
        if (interior.size <= maxCount) {
            return interior.map { GeoPoint(it.lat, it.lon) }
        }
        val sampled = ArrayList<GeoPoint>(maxCount)
        val step = (interior.size - 1).toDouble() / (maxCount - 1).coerceAtLeast(1)
        for (i in 0 until maxCount) {
            val idx = if (maxCount == 1) 0 else (i * step).roundToInt().coerceIn(0, interior.lastIndex)
            val pt = interior[idx]
            sampled.add(GeoPoint(pt.lat, pt.lon))
        }
        return sampled
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    private fun localNameOf(node: Node): String =
        node.localName ?: node.nodeName.substringAfter(':')

    private fun directChildren(parent: Element, localName: String): List<Element> {
        val result = mutableListOf<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child is Element && localNameOf(child).equals(localName, ignoreCase = true)) {
                result.add(child)
            }
        }
        return result
    }

    private fun firstDirectChild(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child is Element && localNameOf(child).equals(localName, ignoreCase = true)) {
                return child
            }
        }
        return null
    }

    private fun directChildText(parent: Element, localName: String): String? =
        firstDirectChild(parent, localName)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
}
