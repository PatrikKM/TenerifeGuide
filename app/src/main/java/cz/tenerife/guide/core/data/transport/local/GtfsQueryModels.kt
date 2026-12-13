package cz.tenerife.guide.core.data.transport.local

/**
 * Joined projection used to map GTFS timetable rows into departure board items.
 */
data class RawGtfsDepartureRow(
    val tripId: String,
    val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val routeType: Int,
    val routeColor: String?,
    val serviceId: String,
    val tripHeadsign: String?,
    val directionId: Int?,
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val platformCode: String?,
    val stopSequence: Int,
    val departureTime: String,
    val departureSeconds: Int,
    val lastStopName: String?,
    val lastStopDepartureSeconds: Int?
)

/**
 * Joined projection for every stop along a GTFS trip's route timeline.
 */
data class RawTripStopRow(
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val platformCode: String?,
    val stopSequence: Int,
    val arrivalTime: String,
    val departureTime: String,
    val arrivalSeconds: Int,
    val departureSeconds: Int,
    val stopLat: Double? = null,
    val stopLon: Double? = null
)

/**
 * Stop count per bus trip for selecting representative longest trips per route and direction.
 */
data class RawRouteTripCountRow(
    val routeId: String,
    val directionId: Int?,
    val tripId: String,
    val stopCount: Int
)

/**
 * Joined route-trip-stop row used to construct offline stop patterns for route diagrams and transfer planning.
 */
data class RawTripStopLinkRow(
    val routeId: String,
    val directionId: Int?,
    val tripId: String,
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val stopLat: Double?,
    val stopLon: Double?,
    val platformCode: String?,
    val stopSequence: Int
)
