package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.data.transport.weather.WeatherCondition
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TenerifeStationWeatherTest {

    @Test
    fun parsesPlainTextWeatherFormatsAccuratelyAndRejectsMalformedInput() {
        assertEquals(
            WeatherCondition.CLEAR to 25,
            TenerifeStationWeatherProvider.parseWttrPlainText("Sunny|+25°C")
        )
        assertEquals(
            WeatherCondition.PARTLY_CLOUDY to 21,
            TenerifeStationWeatherProvider.parseWttrPlainText("Partly cloudy | +21°C")
        )
        assertEquals(
            WeatherCondition.CLOUDY to 18,
            TenerifeStationWeatherProvider.parseWttrPlainText("Overcast|+18°C")
        )
        assertEquals(
            WeatherCondition.RAIN to 16,
            TenerifeStationWeatherProvider.parseWttrPlainText("Light rain shower|+16°C")
        )
        assertEquals(
            WeatherCondition.SNOW to -1,
            TenerifeStationWeatherProvider.parseWttrPlainText("Light snow|-1°C")
        )
        assertEquals(
            WeatherCondition.STORM to 20,
            TenerifeStationWeatherProvider.parseWttrPlainText("Thundery outbreaks nearby|+20°C")
        )
        assertEquals(
            WeatherCondition.FOG to 14,
            TenerifeStationWeatherProvider.parseWttrPlainText("Mist|+14°C")
        )

        assertNull(TenerifeStationWeatherProvider.parseWttrPlainText(""))
        assertNull(TenerifeStationWeatherProvider.parseWttrPlainText("No separator"))
        assertNull(TenerifeStationWeatherProvider.parseWttrPlainText("Sunny|N/A"))
    }

    @Test
    fun offlineSnapshotCoversAllTransferHubsAndBuiltInStationsWithAltitudeVariation() {
        val winterNight = ZonedDateTime.of(
            2026, 1, 20, 3, 0, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = winterNight
        }
        val provider = TenerifeStationWeatherProvider(okHttpClient = null, canaryClock = clock)
        val snapshot = provider.getWeatherSnapshot()

        val networkTransferHubs = TitsaIslandNetworkData.nodes.filter { it.isTransferHub }
        assertTrue(networkTransferHubs.isNotEmpty())
        for (hub in networkTransferHubs) {
            assertNotNull("Missing weather for network transfer hub '${hub.id}'", snapshot[hub.id])
        }

        val builtInStations = DefaultStationRegistry().getStations()
        for (station in builtInStations) {
            assertNotNull("Missing weather for built-in station '${station.id}'", snapshot[station.id])
        }

        val teideWeather = snapshot.getValue("el_portillo")
        val southCoastWeather = snapshot.getValue("costa_adeje")
        val capitalWeather = snapshot.getValue("santa_cruz")

        assertTrue(
            "High-altitude El Portillo (${teideWeather.temperatureCelsius}°C) should be colder than Costa Adeje (${southCoastWeather.temperatureCelsius}°C)",
            teideWeather.temperatureCelsius < southCoastWeather.temperatureCelsius
        )
        assertTrue(
            "El Portillo should be colder than Santa Cruz (${capitalWeather.temperatureCelsius}°C)",
            teideWeather.temperatureCelsius < capitalWeather.temperatureCelsius
        )
        assertEquals(WeatherCondition.SNOW, teideWeather.condition)
    }
}
