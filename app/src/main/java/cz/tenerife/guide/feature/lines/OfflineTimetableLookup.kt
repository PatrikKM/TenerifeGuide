package cz.tenerife.guide.feature.lines

import cz.tenerife.guide.core.data.transport.gtfs.GtfsCalendarEvaluator
import cz.tenerife.guide.core.data.transport.gtfs.GtfsTimeParser
import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.RawGtfsDepartureRow
import cz.tenerife.guide.core.data.transport.local.RawTripStopRow
import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.core.model.transport.DepartureTag
import cz.tenerife.guide.core.model.transport.LineType
import cz.tenerife.guide.core.model.transport.RouteStop
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.model.transport.StopRole
import cz.tenerife.guide.core.model.transport.TagCategory
import cz.tenerife.guide.core.model.transport.UpcomingTrip
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Scheduled or offline-estimated departure entry for a directed bus leg or route stop.
 */
data class LegDepartureTime(
    val departureTimeText: String,
    val arrivalTimeText: String? = null,
    val durationMinutes: Int? = null,
    val minutesUntil: Long? = null,
    val dayNote: String? = null,
    val isEstimated: Boolean = false
)

/**
 * Offline timetable and directional departure resolver operating on local GTFS SQLite data
 * with clean directional estimates before GTFS download or in Demo mode.
 */
object OfflineTimetableLookup {

    private val DAY_NOTE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.")

    suspend fun findUpcomingDeparturesForLeg(
        gtfsDao: GtfsDao,
        canaryClock: CanaryClock,
        routeId: String,
        lineNumber: String,
        directionId: Int?,
        boardStopIds: List<String>,
        boardStopName: String,
        alightStopIds: List<String> = emptyList(),
        alightStopName: String = "",
        stopsCount: Int = 6,
        afterTime: ZonedDateTime? = null,
        limit: Int = 5
    ): List<LegDepartureTime> {
        val zoneId = canaryClock.zoneId
        val realNow = canaryClock.now().withZoneSameInstant(zoneId)
        val anchor = (afterTime ?: realNow).withZoneSameInstant(zoneId)

        val hasMetadata = runCatching { gtfsDao.getMetadata() != null }.getOrDefault(false)
        if (hasMetadata && routeId.isNotBlank()) {
            val gtfsTimes = queryGtfsTimesForDirection(
                gtfsDao = gtfsDao,
                routeId = routeId,
                directionId = directionId,
                boardStopIds = boardStopIds,
                boardStopName = boardStopName,
                alightStopIds = alightStopIds,
                alightStopName = alightStopName,
                anchor = anchor,
                realNow = realNow,
                zoneId = zoneId,
                limit = limit
            )
            if (gtfsTimes.isNotEmpty()) {
                return gtfsTimes
            }
        }

        return buildEstimatedDepartures(
            lineNumber = lineNumber,
            directionId = directionId,
            boardStopName = boardStopName,
            alightStopName = alightStopName,
            stopsCount = stopsCount,
            anchorTime = anchor,
            realNow = realNow,
            limit = limit
        )
    }

    private suspend fun queryGtfsTimesForDirection(
        gtfsDao: GtfsDao,
        routeId: String,
        directionId: Int?,
        boardStopIds: List<String>,
        boardStopName: String,
        alightStopIds: List<String>,
        alightStopName: String,
        anchor: ZonedDateTime,
        realNow: ZonedDateTime,
        zoneId: ZoneId,
        limit: Int
    ): List<LegDepartureTime> {
        val resolvedBoardIds = resolveCandidateStopIds(gtfsDao, boardStopIds, boardStopName)
        if (resolvedBoardIds.isEmpty()) return emptyList()

        val resolvedAlightIds = if (alightStopName.isNotBlank() || alightStopIds.isNotEmpty()) {
            resolveCandidateStopIds(gtfsDao, alightStopIds, alightStopName).toSet()
        } else {
            emptySet()
        }
        val alightNormKey = StopGroupingHelper.normalizeForSiblingMatch(alightStopName)

        val anchorDate = anchor.toLocalDate()
        val anchorSec = anchor.toLocalTime().toSecondOfDay()
        val collected = ArrayList<Pair<ZonedDateTime, LegDepartureTime>>()
        val seenTrips = HashSet<String>()

        for (dayOffset in 0L..1L) {
            val date = anchorDate.plusDays(dayOffset)
            val serviceIds = getActiveServices(gtfsDao, date)
            if (serviceIds.isEmpty()) continue
            val minSec = if (dayOffset == 0L) (anchorSec - 60).coerceAtLeast(0) else 0

            var rows = queryDeparturesChunked(
                gtfsDao = gtfsDao,
                stopIds = resolvedBoardIds,
                routeId = routeId,
                directionId = directionId,
                serviceIds = serviceIds,
                minDepartureSeconds = minSec,
                limit = 30
            )
            if (rows.isEmpty() && directionId != null) {
                rows = queryDeparturesChunked(
                    gtfsDao = gtfsDao,
                    stopIds = resolvedBoardIds,
                    routeId = routeId,
                    directionId = null,
                    serviceIds = serviceIds,
                    minDepartureSeconds = minSec,
                    limit = 30
                )
            }

            for (row in rows) {
                val uniqueKey = "${GtfsTimeParser.formatGtfsDate(date)}:${row.tripId}:${row.stopSequence}"
                if (!seenTrips.add(uniqueKey)) continue

                val depZdt = GtfsTimeParser.toZonedDateTime(date, row.departureSeconds, zoneId)
                if (depZdt.isBefore(anchor.minusMinutes(1))) continue

                val matchedAlightRow = findFollowingAlightStop(
                    gtfsDao = gtfsDao,
                    row = row,
                    alightStopIds = resolvedAlightIds,
                    alightNormKey = alightNormKey,
                    alightStopName = alightStopName
                ) ?: continue

                val arrSec = if (matchedAlightRow.arrivalSeconds > 0) {
                    matchedAlightRow.arrivalSeconds
                } else {
                    matchedAlightRow.departureSeconds
                }
                val arrZdt = GtfsTimeParser.toZonedDateTime(date, arrSec, zoneId)
                val durationMin = ChronoUnit.MINUTES.between(depZdt, arrZdt).toInt().coerceAtLeast(1)
                val minsUntil = ChronoUnit.MINUTES.between(realNow, depZdt)
                val dayNote = if (date.isAfter(realNow.toLocalDate())) {
                    if (ChronoUnit.DAYS.between(realNow.toLocalDate(), date) == 1L) {
                        "Zítra"
                    } else {
                        date.format(DAY_NOTE_FORMATTER)
                    }
                } else {
                    null
                }

                collected.add(
                    depZdt to LegDepartureTime(
                        departureTimeText = depZdt.format(SystemCanaryClock.TIME_FORMATTER),
                        arrivalTimeText = arrZdt.format(SystemCanaryClock.TIME_FORMATTER),
                        durationMinutes = durationMin,
                        minutesUntil = minsUntil,
                        dayNote = dayNote,
                        isEstimated = false
                    )
                )
                if (collected.size >= limit * 2) break
            }
            if (collected.size >= limit) break
        }

        return collected
            .sortedBy { it.first }
            .distinctBy { "${it.second.dayNote ?: ""}_${it.second.departureTimeText}" }
            .take(limit)
            .map { it.second }
    }

    private suspend fun findFollowingAlightStop(
        gtfsDao: GtfsDao,
        row: RawGtfsDepartureRow,
        alightStopIds: Set<String>,
        alightNormKey: String,
        alightStopName: String
    ): RawTripStopRow? {
        val tripStops = runCatching {
            gtfsDao.getTripStopsFromSequence(row.tripId, row.stopSequence)
        }.getOrDefault(emptyList())
        if (tripStops.size < 2) return null

        val afterBoard = tripStops.drop(1)
        if (alightStopName.isBlank() && alightStopIds.isEmpty()) {
            return afterBoard.lastOrNull()
        }

        val exact = afterBoard.firstOrNull { stop ->
            stop.stopId in alightStopIds ||
                (stop.stopCode != null && stop.stopCode in alightStopIds) ||
                (alightNormKey.isNotEmpty() &&
                    StopGroupingHelper.normalizeForSiblingMatch(stop.stopName) == alightNormKey) ||
                (alightStopName.isNotBlank() && TitsaTextMatcher.matches(stop.stopName, alightStopName))
        }
        return exact
    }

    private suspend fun resolveCandidateStopIds(
        gtfsDao: GtfsDao,
        explicitIds: List<String>,
        stopName: String
    ): List<String> {
        val ids = LinkedHashSet<String>()
        val cleanExplicit = explicitIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanExplicit.isNotEmpty()) {
            ids.addAll(cleanExplicit)
            val found = runCatching { gtfsDao.findStopsByIdsOrCodesOrParent(cleanExplicit) }
                .getOrDefault(emptyList())
            found.forEach { stop ->
                ids.add(stop.stopId)
                stop.stopCode?.takeIf { it.isNotBlank() }?.let { ids.add(it) }
            }
        }
        if (stopName.isNotBlank()) {
            val byName = runCatching { gtfsDao.findStopsByNameKeyword(stopName) }
                .getOrDefault(emptyList())
            val normTarget = StopGroupingHelper.normalizeForSiblingMatch(stopName)
            byName.filter { stop ->
                val normCandidate = StopGroupingHelper.normalizeForSiblingMatch(stop.stopName)
                normCandidate == normTarget || TitsaTextMatcher.matches(stop.stopName, stopName)
            }.forEach { stop ->
                ids.add(stop.stopId)
                stop.stopCode?.takeIf { it.isNotBlank() }?.let { ids.add(it) }
            }
        }
        return ids.take(40)
    }

    private suspend fun getActiveServices(
        gtfsDao: GtfsDao,
        date: LocalDate
    ): List<String> {
        val dateStr = GtfsTimeParser.formatGtfsDate(date)
        val calendars = gtfsDao.getCalendarsForDate(dateStr)
        val calendarDates = gtfsDao.getCalendarDatesForDate(dateStr)
        return GtfsCalendarEvaluator.activeServiceIds(
            date = date,
            calendars = calendars,
            calendarDates = calendarDates
        ).toList()
    }

    private suspend fun queryDeparturesChunked(
        gtfsDao: GtfsDao,
        stopIds: List<String>,
        routeId: String,
        directionId: Int?,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        limit: Int
    ): List<RawGtfsDepartureRow> {
        val result = ArrayList<RawGtfsDepartureRow>()
        for (stopChunk in stopIds.chunked(400)) {
            for (serviceChunk in serviceIds.chunked(400)) {
                result += gtfsDao.getDeparturesForRouteAndDirection(
                    stopIds = stopChunk,
                    routeId = routeId,
                    directionId = directionId,
                    tripHeadsign = null,
                    serviceIds = serviceChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    limit = limit
                )
            }
        }
        return result.sortedBy { it.departureSeconds }.take(limit)
    }

    fun buildEstimatedDepartures(
        lineNumber: String,
        directionId: Int?,
        boardStopName: String,
        alightStopName: String,
        stopsCount: Int,
        anchorTime: ZonedDateTime,
        realNow: ZonedDateTime = anchorTime,
        limit: Int = 5
    ): List<LegDepartureTime> {
        val headway = estimateHeadwayMinutes(lineNumber)
        val duration = ((stopsCount.coerceAtLeast(2) - 1) * 3).coerceIn(6, 95)
        val dirSeed = abs((lineNumber + boardStopName + alightStopName).hashCode())
        val baseOffset = when (directionId) {
            1 -> (headway / 2).coerceAtLeast(3)
            0 -> 3
            else -> (dirSeed % headway).coerceAtLeast(2)
        }
        val firstLead = (baseOffset % headway).coerceAtLeast(2).toLong()
        val base = anchorTime.truncatedTo(ChronoUnit.MINUTES).plusMinutes(firstLead)

        return (0 until limit).map { index ->
            val depZdt = base.plusMinutes((index * headway).toLong())
            val arrZdt = depZdt.plusMinutes(duration.toLong())
            val dayNote = if (depZdt.toLocalDate().isAfter(realNow.toLocalDate())) {
                "Zítra"
            } else {
                null
            }
            LegDepartureTime(
                departureTimeText = depZdt.format(SystemCanaryClock.TIME_FORMATTER),
                arrivalTimeText = arrZdt.format(SystemCanaryClock.TIME_FORMATTER),
                durationMinutes = duration,
                minutesUntil = ChronoUnit.MINUTES.between(realNow, depZdt),
                dayNote = dayNote,
                isEstimated = true
            )
        }
    }

    /**
     * Builds realistic directional fallback [Departure] items for any stop & destination when
     * GTFS has not been downloaded yet or in Demo mode, ensuring reverse journeys (e.g.
     * `San Andrés -> Santa Cruz`) always display exact boarding stop and times.
     */
    fun buildContextualFallbackDepartures(
        station: StationConfig,
        lineNumber: String,
        targetDestinationName: String,
        routeStops: List<RouteDiagramStop>,
        directionId: Int?,
        canaryClock: CanaryClock
    ): List<Departure> {
        val now = canaryClock.now().truncatedTo(ChronoUnit.MINUTES)
        val cleanLine = lineNumber.trim()
        val key = TitsaBusLineFilter.normalizeLineKey(cleanLine)
        val fallbackRoute = TitsaIslandNetworkData.fallbackBusRoutes.firstOrNull {
            TitsaBusLineFilter.normalizeLineKey(it.shortName) == key
        }
        val colorHex = fallbackRoute?.colorHex ?: 0xFFF59E0B
        val resolvedDestination = targetDestinationName.trim().ifBlank {
            routeStops.lastOrNull()?.name
                ?: fallbackRoute?.longName
                ?: "Tenerife"
        }

        val orderedStops = if (routeStops.size >= 2) {
            routeStops
        } else {
            val defaultStops = TitsaIslandNetworkData.buildFallbackStopsForLine(cleanLine)
            orientStopsForContext(
                stops = defaultStops,
                boardStopName = station.stationName,
                destinationName = resolvedDestination
            )
        }

        val times = buildEstimatedDepartures(
            lineNumber = cleanLine,
            directionId = directionId,
            boardStopName = station.stationName,
            alightStopName = resolvedDestination,
            stopsCount = orderedStops.size.coerceAtLeast(4),
            anchorTime = now,
            realNow = now,
            limit = 6
        )
        if (times.isEmpty()) return emptyList()

        val headway = estimateHeadwayMinutes(cleanLine)
        val durationMinutes = times.first().durationMinutes ?: 24
        val stepMinutes = (durationMinutes.toDouble() / (orderedStops.size - 1).coerceAtLeast(1))
            .coerceAtLeast(1.0)

        fun buildRouteStops(departureTime: ZonedDateTime): List<RouteStop> {
            return orderedStops.mapIndexed { idx, stop ->
                val offset = (idx * stepMinutes).toLong()
                val stopTime = if (idx == orderedStops.lastIndex) {
                    departureTime.plusMinutes(durationMinutes.toLong())
                } else {
                    departureTime.plusMinutes(offset)
                }
                val role = when (idx) {
                    0 -> StopRole.ORIGIN
                    orderedStops.lastIndex -> StopRole.DESTINATION
                    else -> StopRole.INTERMEDIATE
                }
                RouteStop(
                    stopId = stop.stopId,
                    titsaStopCode = stop.stopCode,
                    name = stop.name,
                    scheduledTime = stopTime,
                    estimatedTime = stopTime,
                    role = role,
                    platform = stop.platformCode?.let { "Dársena $it" }
                )
            }
        }

        val firstOffset = (times.first().minutesUntil ?: 5L).coerceAtLeast(1L)
        val firstDepZdt = now.plusMinutes(firstOffset)
        val upcomingTrips = times.drop(1).mapIndexed { index, legTime ->
            val tripDepZdt = now.plusMinutes((legTime.minutesUntil ?: ((index + 1) * headway).toLong()))
            UpcomingTrip(
                tripId = "ctx_${cleanLine}_${station.id}_${directionId ?: 0}_${index + 1}",
                scheduledDeparture = tripDepZdt,
                delayMinutes = 0,
                stops = buildRouteStops(tripDepZdt),
                dayNote = legTime.dayNote,
                travelDurationMinutes = durationMinutes,
                platformLabel = station.resolvePlatformForLine(null, cleanLine, station.titsaStopIds.firstOrNull() ?: "—").second,
                destination = resolvedDestination
            )
        }

        val (platformValue, platformLabel) = station.resolvePlatformForLine(
            gtfsPlatformCode = null,
            lineNumber = cleanLine,
            fallbackStopCode = station.titsaStopIds.firstOrNull() ?: "—"
        )

        return listOf(
            Departure(
                id = "ctx_${cleanLine}_${station.id}_${directionId ?: 0}",
                stationId = station.id,
                lineNumber = cleanLine,
                lineColorHex = colorHex,
                originStationName = station.stationName,
                destination = resolvedDestination,
                platform = platformValue,
                platformLabel = platformLabel,
                scheduledDeparture = firstDepZdt,
                delayMinutes = 0,
                travelDurationMinutes = durationMinutes,
                tags = listOf(
                    DepartureTag("ctx_dir", "Orientační řád", TagCategory.CUSTOM)
                ),
                operatorNote = null,
                lineType = LineType.INTERURBAN,
                tariffZone = null,
                isWheelchairAccessible = true,
                stops = buildRouteStops(firstDepZdt),
                upcomingTrips = upcomingTrips
            )
        )
    }

    private fun orientStopsForContext(
        stops: List<RouteDiagramStop>,
        boardStopName: String,
        destinationName: String
    ): List<RouteDiagramStop> {
        if (stops.size < 2) {
            return listOf(
                RouteDiagramStop("start", "—", boardStopName, false, null, 1),
                RouteDiagramStop("end", "—", destinationName, false, null, 2)
            )
        }
        val forwardBoardIdx = stops.indexOfFirst { TitsaTextMatcher.matches(it.name, boardStopName) }
        val forwardDestIdx = stops.indexOfFirst { TitsaTextMatcher.matches(it.name, destinationName) }

        val oriented = when {
            forwardBoardIdx >= 0 && forwardDestIdx >= 0 && forwardBoardIdx > forwardDestIdx -> {
                stops.subList(forwardDestIdx, forwardBoardIdx + 1).reversed()
            }
            forwardBoardIdx >= 0 && forwardDestIdx > forwardBoardIdx -> {
                stops.subList(forwardBoardIdx, forwardDestIdx + 1)
            }
            forwardBoardIdx >= stops.size / 2 && forwardDestIdx == -1 -> {
                stops.subList(0, forwardBoardIdx + 1).reversed()
            }
            forwardDestIdx == 0 && forwardBoardIdx == -1 -> {
                stops.reversed()
            }
            else -> stops
        }
        return oriented.mapIndexed { idx, s -> s.copy(sequence = idx + 1) }
    }

    private fun estimateHeadwayMinutes(lineNumber: String): Int {
        return when (TitsaBusLineFilter.normalizeLineKey(lineNumber)) {
            "14", "15", "20", "905", "910", "934", "935", "936" -> 15
            "50", "51", "102", "103", "104", "108", "110", "111", "467", "473" -> 25
            else -> 45
        }
    }
}
