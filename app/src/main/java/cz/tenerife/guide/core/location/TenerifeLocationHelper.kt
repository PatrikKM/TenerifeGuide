package cz.tenerife.guide.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import cz.tenerife.guide.core.model.treks.GeoPoint
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin and zero-API Android [LocationManager] helpers for computing Tenerife trail
 * origin distances, detecting whether the user is physically on Tenerife, and checking
 * whether Mapy.com is installed locally.
 */
object TenerifeLocationHelper {

    const val MAPY_COM_PACKAGE = "cz.seznam.mapy"
    const val MAPY_COM_PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=cz.seznam.mapy"
    const val TENERIFE_ON_URL = "https://www.tenerifeon.es"
    const val MASCA_PERMIT_URL = "https://www.caminobarrancodemasca.com"

    /**
     * Representative Demo Mode starting position in Santa Cruz de Tenerife (Intercambiador).
     */
    val DEMO_LOCATION_SANTA_CRUZ = GeoPoint(
        latitude = 28.4586,
        longitude = -16.2512
    )

    private const val EARTH_RADIUS_KM = 6371.0

    fun isOnTenerife(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        return lat in 27.95..28.65 && lon in -16.95..-16.05
    }

    fun isOnTenerife(point: GeoPoint): Boolean = isOnTenerife(point.latitude, point.longitude)

    fun distanceKm(from: GeoPoint, to: GeoPoint): Double {
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(from.latitude)) *
            cos(Math.toRadians(to.latitude)) *
            sin(dLon / 2).pow(2)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): GeoPoint? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = runCatching { manager.getProviders(true) }.getOrNull().orEmpty()
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return best?.let { GeoPoint(latitude = it.latitude, longitude = it.longitude) }
    }

    fun isMapyComInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    MAPY_COM_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(MAPY_COM_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Estimates walking time in minutes at ~4.5 km/h.
     */
    fun estimateWalkingMinutes(distanceKm: Double): Int {
        if (!distanceKm.isFinite() || distanceKm <= 0.0) return 1
        return ((distanceKm / 4.5) * 60.0).roundToInt().coerceAtLeast(1)
    }

    /**
     * Builds a zero-API Mapy.com pedestrian walking route URL (`LON,LAT` order).
     */
    fun buildMapyComWalkingRouteUrl(
        origin: GeoPoint,
        destination: GeoPoint,
        navigate: Boolean = true
    ): String {
        validatePoint(origin, "origin")
        validatePoint(destination, "destination")
        return buildString {
            append("https://mapy.com/fnc/v1/route?mapset=outdoor&routeType=foot_fast")
            append("&start=").append(formatLonLat(origin))
            append("&end=").append(formatLonLat(destination))
            if (navigate) {
                append("&navigate=true")
            }
        }
    }

    /**
     * Builds a zero-API Google Maps Universal walking direction URL (`LAT,LON` order).
     */
    fun buildGoogleMapsWalkingRouteUrl(
        origin: GeoPoint,
        destination: GeoPoint
    ): String {
        validatePoint(origin, "origin")
        validatePoint(destination, "destination")
        return buildString {
            append("https://www.google.com/maps/dir/?api=1")
            append("&origin=").append(formatLatLon(origin))
            append("&destination=").append(formatLatLon(destination))
            append("&travelmode=walking")
        }
    }

    private fun validatePoint(point: GeoPoint, label: String) {
        require(point.latitude.isFinite() && point.latitude in -90.0..90.0) {
            "Invalid latitude for $label: ${point.latitude}"
        }
        require(point.longitude.isFinite() && point.longitude in -180.0..180.0) {
            "Invalid longitude for $label: ${point.longitude}"
        }
    }

    private fun formatLonLat(point: GeoPoint): String =
        "${formatCoord(point.longitude)},${formatCoord(point.latitude)}"

    private fun formatLatLon(point: GeoPoint): String =
        "${formatCoord(point.latitude)},${formatCoord(point.longitude)}"

    private fun formatCoord(value: Double): String {
        val normalized = if (value == 0.0) 0.0 else value
        val formatted = String.format(Locale.US, "%.6f", normalized)
            .trimEnd('0')
            .trimEnd('.')
        return if (formatted == "-0") "0" else formatted
    }
}
