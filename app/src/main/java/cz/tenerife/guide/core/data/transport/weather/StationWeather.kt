package cz.tenerife.guide.core.data.transport.weather

import cz.tenerife.guide.core.ui.i18n.AppLanguage

/**
 * Weather condition categories displayed for Tenerife `(T)` transfer hubs and stations.
 */
enum class WeatherCondition(
    val czechLabel: String,
    val englishLabel: String,
    val compactGlyph: String
) {
    CLEAR("Jasno", "Clear", "☀"),
    PARTLY_CLOUDY("Polojasno", "Partly cloudy", "⛅"),
    CLOUDY("Oblačno", "Cloudy", "☁"),
    RAIN("Déšť", "Rain", "🌧"),
    SNOW("Sníh", "Snow", "❄"),
    STORM("Bouřka", "Storm", "⛈"),
    FOG("Mlha", "Fog", "🌫");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.EN) englishLabel else czechLabel
}

/**
 * Weather snapshot (temperature in °C + condition icon/label) for a `(T)` transfer hub.
 */
data class StationWeatherInfo(
    val hubKey: String,
    val temperatureCelsius: Int,
    val condition: WeatherCondition,
    val altitudeMeters: Int,
    val isLive: Boolean = false
)
