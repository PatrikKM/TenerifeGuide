package cz.tenerife.guide.core.data.transport.weather

import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tenerife microclimate zones driving zero-API offline weather estimation.
 */
enum class TenerifeMicroclimateZone {
    COASTAL_EAST,
    NORTH_TRADE_WIND,
    SOUTH_DRY,
    MOUNTAIN_WEST,
    HIGH_MOUNTAIN
}

/**
 * Coordinate, altitude, and microclimate metadata for a Tenerife `(T)` transfer hub.
 */
data class TenerifeTransferHubProfile(
    val hubKey: String,
    val aliases: Set<String>,
    val keywords: List<String>,
    val lat: Double,
    val lon: Double,
    val altitudeMeters: Int,
    val zone: TenerifeMicroclimateZone
)

/**
 * Zero-API weather provider for Tenerife `(T)` transfer hubs.
 * Computes an instant 0 ms offline microclimate estimate from real altitude, island zone,
 * month, and Canary diurnal cycle, and optionally enriches it via keyless plain-text `wttr.in`
 * HTTP requests with a 30-minute in-memory cache and graceful fallback.
 */
class TenerifeStationWeatherProvider(
    private val okHttpClient: OkHttpClient? = null,
    private val canaryClock: CanaryClock
) {

    private data class CachedLiveEntry(
        val condition: WeatherCondition,
        val temperatureCelsius: Int,
        val fetchedAtMillis: Long
    )

    private val liveCache = ConcurrentHashMap<String, CachedLiveEntry>()

    /**
     * Returns an immediate weather snapshot keyed by every hub ID and registered alias.
     */
    fun getWeatherSnapshot(): Map<String, StationWeatherInfo> {
        val now = canaryClock.now()
        val nowMillis = now.toInstant().toEpochMilli()
        val result = LinkedHashMap<String, StationWeatherInfo>(TRANSFER_HUBS.size * 2)

        for (profile in TRANSFER_HUBS) {
            val cached = liveCache[profile.hubKey]?.takeIf {
                nowMillis - it.fetchedAtMillis < LIVE_CACHE_TTL_MILLIS
            }
            val info = if (cached != null) {
                StationWeatherInfo(
                    hubKey = profile.hubKey,
                    temperatureCelsius = cached.temperatureCelsius,
                    condition = cached.condition,
                    altitudeMeters = profile.altitudeMeters,
                    isLive = true
                )
            } else {
                estimateOffline(profile, now)
            }
            result[profile.hubKey] = info
            for (alias in profile.aliases) {
                result[alias] = info
            }
        }
        return result
    }

    /**
     * Resolves weather for any GTFS `(T)` transfer stop using hub keywords, coordinates,
     * or a direct offline estimate if the stop lies outside the core hub list.
     */
    fun resolveForTransferStop(
        stopName: String,
        lat: Double?,
        lon: Double?
    ): StationWeatherInfo? {
        val snapshot = getWeatherSnapshot()
        for (profile in TRANSFER_HUBS) {
            if (profile.keywords.any { kw -> TitsaTextMatcher.matches(stopName, kw) }) {
                return snapshot[profile.hubKey]
            }
        }
        if (lat != null && lon != null) {
            val nearest = TRANSFER_HUBS.minByOrNull { hub -> hypot(hub.lat - lat, hub.lon - lon) }
            if (nearest != null && hypot(nearest.lat - lat, nearest.lon - lon) < 0.045) {
                return snapshot[nearest.hubKey]
            }
            if (TitsaBusLineFilter.isTransferStopName(stopName)) {
                val inferredZone = if (lat >= 28.36) {
                    TenerifeMicroclimateZone.NORTH_TRADE_WIND
                } else {
                    TenerifeMicroclimateZone.SOUTH_DRY
                }
                return estimateOffline(
                    profile = TenerifeTransferHubProfile(
                        hubKey = stopName,
                        aliases = emptySet(),
                        keywords = emptyList(),
                        lat = lat,
                        lon = lon,
                        altitudeMeters = 220,
                        zone = inferredZone
                    ),
                    now = canaryClock.now()
                )
            }
        }
        return null
    }

    /**
     * Optionally refreshes selected `(T)` hubs via keyless plain-text `wttr.in` and returns the
     * updated snapshot. Never throws and cleanly keeps offline estimates when offline or blocked.
     */
    suspend fun refreshLivePlainText(hubKeys: Collection<String>): Map<String, StationWeatherInfo> {
        val client = okHttpClient ?: return getWeatherSnapshot()
        if (hubKeys.isEmpty()) return getWeatherSnapshot()

        val profilesByKey = LinkedHashMap<String, TenerifeTransferHubProfile>()
        for (hub in TRANSFER_HUBS) {
            profilesByKey[hub.hubKey] = hub
            for (alias in hub.aliases) {
                profilesByKey[alias] = hub
            }
        }

        val nowMillis = canaryClock.now().toInstant().toEpochMilli()
        val uniqueTargets = hubKeys
            .mapNotNull { profilesByKey[it] }
            .distinctBy { it.hubKey }
            .filter { profile ->
                val cached = liveCache[profile.hubKey]
                cached == null || nowMillis - cached.fetchedAtMillis >= LIVE_CACHE_TTL_MILLIS
            }
            .take(MAX_LIVE_FETCHES_PER_REFRESH)

        if (uniqueTargets.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                for (profile in uniqueTargets) {
                    val parsed = fetchPlainTextForHub(client, profile) ?: continue
                    liveCache[profile.hubKey] = CachedLiveEntry(
                        condition = parsed.first,
                        temperatureCelsius = parsed.second,
                        fetchedAtMillis = nowMillis
                    )
                }
            }
        }
        return getWeatherSnapshot()
    }

    private fun fetchPlainTextForHub(
        client: OkHttpClient,
        profile: TenerifeTransferHubProfile
    ): Pair<WeatherCondition, Int>? {
        val url = "https://wttr.in/${profile.lat},${profile.lon}?format=%C|%t&lang=en"
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TenerifePruvodce/1.0 (offline-first)")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseWttrPlainText(body)
            }
        }.getOrNull()
    }

    companion object {
        private const val LIVE_CACHE_TTL_MILLIS = 30L * 60L * 1_000L
        private const val MAX_LIVE_FETCHES_PER_REFRESH = 6

        /**
         * Complete catalog of all 22 `(T)` transfer hubs from `TitsaIslandNetworkData` mapped to
         * real coordinates, altitude in meters, microclimate zone, and `DefaultStationRegistry` IDs.
         */
        val TRANSFER_HUBS: List<TenerifeTransferHubProfile> = listOf(
            TenerifeTransferHubProfile(
                hubKey = "santa_cruz",
                aliases = setOf(DefaultStationRegistry.SANTA_CRUZ_ID),
                keywords = listOf("INTERCAMBIADOR STA. CRUZ", "INTERCAMBIADOR SANTA CRUZ", "SANTA CRUZ"),
                lat = 28.4586,
                lon = -16.2512,
                altitudeMeters = 10,
                zone = TenerifeMicroclimateZone.COASTAL_EAST
            ),
            TenerifeTransferHubProfile(
                hubKey = "la_cuesta",
                aliases = emptySet(),
                keywords = listOf("LA CUESTA"),
                lat = 28.4648,
                lon = -16.2921,
                altitudeMeters = 270,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "la_laguna",
                aliases = setOf(DefaultStationRegistry.LA_LAGUNA_ID),
                keywords = listOf("INTERCAMBIADOR LA LAGUNA", "LA LAGUNA"),
                lat = 28.4810,
                lon = -16.3177,
                altitudeMeters = 550,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "tfn",
                aliases = setOf(DefaultStationRegistry.AEROPUERTO_NORTE_ID),
                keywords = listOf("AEROPUERTO TENERIFE NORTE", "AEROPUERTO NORTE", "LOS RODEOS", "TFN"),
                lat = 28.4827,
                lon = -16.3415,
                altitudeMeters = 633,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "tacoronte",
                aliases = emptySet(),
                keywords = listOf("TACORONTE"),
                lat = 28.4775,
                lon = -16.4106,
                altitudeMeters = 510,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "el_sauzal",
                aliases = emptySet(),
                keywords = listOf("EL SAUZAL", "SAUZAL"),
                lat = 28.4793,
                lon = -16.4357,
                altitudeMeters = 320,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "la_orotava",
                aliases = emptySet(),
                keywords = listOf("LA OROTAVA", "OROTAVA"),
                lat = 28.3905,
                lon = -16.5236,
                altitudeMeters = 360,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "puerto_cruz",
                aliases = setOf(DefaultStationRegistry.PUERTO_DE_LA_CRUZ_ID),
                keywords = listOf("PUERTO DE LA CRUZ", "PUERTO CRUZ"),
                lat = 28.4148,
                lon = -16.5542,
                altitudeMeters = 15,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "los_realejos",
                aliases = emptySet(),
                keywords = listOf("LOS REALEJOS", "REALEJOS"),
                lat = 28.3852,
                lon = -16.5831,
                altitudeMeters = 320,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "icod",
                aliases = emptySet(),
                keywords = listOf("ICOD DE LOS VINOS", "ICOD"),
                lat = 28.3666,
                lon = -16.7204,
                altitudeMeters = 235,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "buenavista",
                aliases = emptySet(),
                keywords = listOf("BUENAVISTA DEL NORTE", "BUENAVISTA"),
                lat = 28.3718,
                lon = -16.8511,
                altitudeMeters = 120,
                zone = TenerifeMicroclimateZone.NORTH_TRADE_WIND
            ),
            TenerifeTransferHubProfile(
                hubKey = "el_portillo",
                aliases = emptySet(),
                keywords = listOf("EL PORTILLO", "PORTILLO", "EL TEIDE"),
                lat = 28.3055,
                lon = -16.5653,
                altitudeMeters = 2050,
                zone = TenerifeMicroclimateZone.HIGH_MOUNTAIN
            ),
            TenerifeTransferHubProfile(
                hubKey = "santiago_teide",
                aliases = emptySet(),
                keywords = listOf("SANTIAGO DEL TEIDE", "SANTIAGO TEIDE"),
                lat = 28.2961,
                lon = -16.8147,
                altitudeMeters = 930,
                zone = TenerifeMicroclimateZone.MOUNTAIN_WEST
            ),
            TenerifeTransferHubProfile(
                hubKey = "tamaimo",
                aliases = emptySet(),
                keywords = listOf("TAMAIMO"),
                lat = 28.2673,
                lon = -16.8108,
                altitudeMeters = 560,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "guia_de_isora",
                aliases = emptySet(),
                keywords = listOf("GUIA DE ISORA"),
                lat = 28.2116,
                lon = -16.7795,
                altitudeMeters = 580,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "candelaria",
                aliases = emptySet(),
                keywords = listOf("CANDELARIA"),
                lat = 28.3547,
                lon = -16.3717,
                altitudeMeters = 15,
                zone = TenerifeMicroclimateZone.COASTAL_EAST
            ),
            TenerifeTransferHubProfile(
                hubKey = "guimar",
                aliases = emptySet(),
                keywords = listOf("GUIMAR"),
                lat = 28.3144,
                lon = -16.4119,
                altitudeMeters = 290,
                zone = TenerifeMicroclimateZone.COASTAL_EAST
            ),
            TenerifeTransferHubProfile(
                hubKey = "granadilla",
                aliases = emptySet(),
                keywords = listOf("GRANADILLA DE ABONA", "GRANADILLA"),
                lat = 28.1233,
                lon = -16.5764,
                altitudeMeters = 650,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "san_isidro",
                aliases = emptySet(),
                keywords = listOf("SAN ISIDRO"),
                lat = 28.0762,
                lon = -16.5553,
                altitudeMeters = 220,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "tfs",
                aliases = setOf(DefaultStationRegistry.AEROPUERTO_SUR_ID),
                keywords = listOf("AEROPUERTO TENERIFE SUR", "AEROPUERTO SUR", "REINA SOFIA", "TFS"),
                lat = 28.0445,
                lon = -16.5725,
                altitudeMeters = 64,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "los_cristianos",
                aliases = setOf(DefaultStationRegistry.LOS_CRISTIANOS_ID),
                keywords = listOf("LOS CRISTIANOS"),
                lat = 28.0533,
                lon = -16.7145,
                altitudeMeters = 20,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            ),
            TenerifeTransferHubProfile(
                hubKey = "costa_adeje",
                aliases = setOf(DefaultStationRegistry.COSTA_ADEJE_ID),
                keywords = listOf("COSTA ADEJE", "ESTACION COSTA ADEJE"),
                lat = 28.0725,
                lon = -16.7285,
                altitudeMeters = 40,
                zone = TenerifeMicroclimateZone.SOUTH_DRY
            )
        )

        /**
         * Computes a realistic zero-API offline weather estimate using Tenerife's elevation
         * lapse rate (`-0.65 °C / 100 m`), Canary seasonal temperature curve, diurnal hour
         * cycle, and trade-wind vs leeward microclimate zones.
         */
        fun estimateOffline(
            profile: TenerifeTransferHubProfile,
            now: ZonedDateTime
        ): StationWeatherInfo {
            val month = now.monthValue
            val dayOfYear = now.dayOfYear
            val hour = now.hour + (now.minute / 60.0)

            // Peak Atlantic sea-level temperature in late August (day ~235), mildest late Jan (day ~45).
            val seasonalWave = cos(((dayOfYear - 235.0) / 365.0) * 2.0 * PI)
            val baseSeaLevelCelsius = 23.2 + 3.6 * seasonalWave

            // Diurnal swing: larger at high altitude & south, gentle near coast.
            val diurnalAmplitude = when (profile.zone) {
                TenerifeMicroclimateZone.HIGH_MOUNTAIN -> 4.6
                TenerifeMicroclimateZone.MOUNTAIN_WEST,
                TenerifeMicroclimateZone.SOUTH_DRY -> 3.0
                TenerifeMicroclimateZone.COASTAL_EAST,
                TenerifeMicroclimateZone.NORTH_TRADE_WIND -> 2.3
            }
            val diurnalWave = sin(((hour - 9.0) / 24.0) * 2.0 * PI)

            val altitudeDrop = (profile.altitudeMeters / 100.0) * 0.65
            val zoneOffset = when (profile.zone) {
                TenerifeMicroclimateZone.SOUTH_DRY -> 1.6
                TenerifeMicroclimateZone.COASTAL_EAST -> 0.5
                TenerifeMicroclimateZone.NORTH_TRADE_WIND -> -0.7
                TenerifeMicroclimateZone.MOUNTAIN_WEST -> -0.3
                TenerifeMicroclimateZone.HIGH_MOUNTAIN -> -1.4
            }

            // Slight winter nocturnal inversion cooling in high Teide massif.
            val highMountainWinterCool = if (
                profile.zone == TenerifeMicroclimateZone.HIGH_MOUNTAIN &&
                month in setOf(12, 1, 2, 3) &&
                (hour < 8.0 || hour >= 20.0)
            ) {
                -2.6
            } else {
                0.0
            }

            val rawTemp = baseSeaLevelCelsius - altitudeDrop + zoneOffset +
                diurnalAmplitude * diurnalWave + highMountainWinterCool
            val temperature = rawTemp.roundToInt()

            val condition = estimateCondition(
                profile = profile,
                temperature = temperature,
                month = month,
                dayOfYear = dayOfYear,
                hour = now.hour
            )

            return StationWeatherInfo(
                hubKey = profile.hubKey,
                temperatureCelsius = temperature,
                condition = condition,
                altitudeMeters = profile.altitudeMeters,
                isLive = false
            )
        }

        private fun estimateCondition(
            profile: TenerifeTransferHubProfile,
            temperature: Int,
            month: Int,
            dayOfYear: Int,
            hour: Int
        ): WeatherCondition {
            val isWinterWetSeason = month in setOf(11, 12, 1, 2, 3)
            val stableHash = abs(profile.hubKey.hashCode() + dayOfYear * 31) % 10

            return when (profile.zone) {
                TenerifeMicroclimateZone.HIGH_MOUNTAIN -> {
                    when {
                        temperature <= 2 -> WeatherCondition.SNOW
                        isWinterWetSeason && stableHash == 0 -> WeatherCondition.RAIN
                        else -> WeatherCondition.CLEAR
                    }
                }
                TenerifeMicroclimateZone.NORTH_TRADE_WIND -> {
                    when {
                        profile.altitudeMeters >= 450 && hour in 6..10 -> WeatherCondition.FOG
                        isWinterWetSeason && profile.altitudeMeters >= 450 && stableHash <= 2 -> WeatherCondition.RAIN
                        isWinterWetSeason && stableHash == 1 -> WeatherCondition.RAIN
                        profile.altitudeMeters >= 300 -> WeatherCondition.CLOUDY
                        hour in 12..17 && !isWinterWetSeason -> WeatherCondition.PARTLY_CLOUDY
                        else -> WeatherCondition.CLOUDY
                    }
                }
                TenerifeMicroclimateZone.MOUNTAIN_WEST -> {
                    when {
                        isWinterWetSeason && stableHash <= 1 -> WeatherCondition.RAIN
                        hour in 7..10 -> WeatherCondition.PARTLY_CLOUDY
                        else -> WeatherCondition.CLEAR
                    }
                }
                TenerifeMicroclimateZone.COASTAL_EAST -> {
                    when {
                        isWinterWetSeason && stableHash == 0 -> WeatherCondition.RAIN
                        hour in 11..18 -> WeatherCondition.CLEAR
                        else -> WeatherCondition.PARTLY_CLOUDY
                    }
                }
                TenerifeMicroclimateZone.SOUTH_DRY -> {
                    when {
                        isWinterWetSeason && stableHash == 0 && profile.altitudeMeters >= 500 ->
                            WeatherCondition.PARTLY_CLOUDY
                        hour in 9..19 -> WeatherCondition.CLEAR
                        else -> WeatherCondition.PARTLY_CLOUDY
                    }
                }
            }
        }

        /**
         * Parses plain-text weather response from `wttr.in/?format=%C|%t` (zero JSON APIs/keys).
         */
        fun parseWttrPlainText(raw: String): Pair<WeatherCondition, Int>? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || !trimmed.contains('|')) return null
            val parts = trimmed.split('|', limit = 2)
            if (parts.size < 2) return null

            val conditionText = parts[0].trim().lowercase()
            val tempText = parts[1].trim()
            val tempMatch = Regex("""([+-]?\d+)""").find(tempText) ?: return null
            val temp = tempMatch.groupValues[1].toIntOrNull() ?: return null

            val condition = when {
                conditionText.contains("thunder") ||
                    conditionText.contains("storm") -> WeatherCondition.STORM
                conditionText.contains("snow") ||
                    conditionText.contains("sleet") ||
                    conditionText.contains("blizzard") ||
                    conditionText.contains("ice") -> WeatherCondition.SNOW
                conditionText.contains("rain") ||
                    conditionText.contains("drizzle") ||
                    conditionText.contains("shower") -> WeatherCondition.RAIN
                conditionText.contains("fog") ||
                    conditionText.contains("mist") ||
                    conditionText.contains("haze") -> WeatherCondition.FOG
                conditionText.contains("partly") -> WeatherCondition.PARTLY_CLOUDY
                conditionText.contains("cloud") ||
                    conditionText.contains("overcast") -> WeatherCondition.CLOUDY
                conditionText.contains("sun") ||
                    conditionText.contains("clear") -> WeatherCondition.CLEAR
                else -> WeatherCondition.PARTLY_CLOUDY
            }
            return condition to temp
        }
    }
}
