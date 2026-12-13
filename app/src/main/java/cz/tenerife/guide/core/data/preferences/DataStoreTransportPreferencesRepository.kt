package cz.tenerife.guide.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import cz.tenerife.guide.core.di.IoDispatcher
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.model.transport.AppSettings
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStoreTransportPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : TransportPreferencesRepository {

    override val settingsFlow: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val customStationsRaw = prefs[KEY_CUSTOM_STATIONS]
            val customStations = decodeCustomStations(customStationsRaw)
            val refreshSeconds = if (prefs.contains(KEY_LIVE_REFRESH_SECONDS)) {
                val raw = prefs[KEY_LIVE_REFRESH_SECONDS]
                if (raw != null && raw < 0) null else raw
            } else {
                LiveRefreshInterval.SECONDS_45.seconds
            }

            AppSettings(
                selectedStationId = prefs[KEY_SELECTED_STATION_ID],
                favoriteLines = prefs[KEY_FAVORITE_LINES] ?: emptySet(),
                favoriteStationIds = prefs[KEY_FAVORITE_STATIONS] ?: emptySet(),
                autoGtfsWifiSyncEnabled = prefs[KEY_AUTO_GTFS_WIFI_SYNC] ?: true,
                liveRefreshInterval = LiveRefreshInterval.fromSeconds(refreshSeconds),
                customStations = customStations
            )
        }
        .flowOn(ioDispatcher)

    override suspend fun setSelectedStationId(stationId: String) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[KEY_SELECTED_STATION_ID] = stationId
            }
        }
    }

    override suspend fun toggleFavoriteLine(lineNumber: String) {
        val normalized = AppSettings.normalizeLineKey(lineNumber)
        if (normalized.isEmpty()) return

        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val current = prefs[KEY_FAVORITE_LINES]?.toMutableSet() ?: mutableSetOf()
                if (!current.add(normalized)) {
                    current.remove(normalized)
                }
                prefs[KEY_FAVORITE_LINES] = current
            }
        }
    }

    override suspend fun toggleFavoriteStation(stationId: String) {
        val cleanId = stationId.trim()
        if (cleanId.isEmpty()) return

        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val current = prefs[KEY_FAVORITE_STATIONS]?.toMutableSet() ?: mutableSetOf()
                if (!current.add(cleanId)) {
                    current.remove(cleanId)
                }
                prefs[KEY_FAVORITE_STATIONS] = current
            }
        }
    }

    override suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[KEY_AUTO_GTFS_WIFI_SYNC] = enabled
            }
        }
    }

    override suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[KEY_LIVE_REFRESH_SECONDS] = interval.seconds ?: -1
            }
        }
    }

    override suspend fun addCustomStation(
        stopId: String,
        stopCode: String?,
        stopName: String,
        extraStopIds: List<String>
    ): StationConfig {
        val cleanCode = stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stopId
        val allIds = (listOf(stopId, cleanCode) + extraStopIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val stationId = "custom_$stopId"
        val subtitle = if (allIds.size > 1) {
            "TITSA ${allIds.joinToString()} · Oba směry"
        } else {
            "TITSA $cleanCode · Přidaná zastávka"
        }
        val newStation = StationConfig(
            id = stationId,
            city = "Vlastní zastávka",
            stationName = stopName.trim().ifEmpty { "Zastávka $cleanCode" },
            titsaStopIds = allIds,
            subtitle = subtitle,
            isCustom = true
        )

        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val current = decodeCustomStations(prefs[KEY_CUSTOM_STATIONS]).toMutableList()
                current.removeAll { it.id == stationId }
                current.add(newStation)
                prefs[KEY_CUSTOM_STATIONS] = encodeCustomStations(current)
                prefs[KEY_SELECTED_STATION_ID] = stationId
            }
        }

        return newStation
    }

    override suspend fun removeCustomStation(stationId: String) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val current = decodeCustomStations(prefs[KEY_CUSTOM_STATIONS])
                    .filterNot { it.id == stationId }
                prefs[KEY_CUSTOM_STATIONS] = encodeCustomStations(current)
                if (prefs[KEY_SELECTED_STATION_ID] == stationId) {
                    prefs.remove(KEY_SELECTED_STATION_ID)
                }
            }
        }
    }

    private fun decodeCustomStations(raw: String?): List<StationConfig> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SerializableCustomStation>>(raw).map { item ->
                StationConfig(
                    id = item.id,
                    city = item.city,
                    stationName = item.stationName,
                    titsaStopIds = item.titsaStopIds,
                    subtitle = item.subtitle,
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomStations(stations: List<StationConfig>): String {
        val serializable = stations.map { station ->
            SerializableCustomStation(
                id = station.id,
                city = station.city,
                stationName = station.stationName,
                titsaStopIds = station.titsaStopIds,
                subtitle = station.subtitle
            )
        }
        return json.encodeToString(serializable)
    }

    @Serializable
    private data class SerializableCustomStation(
        val id: String,
        val city: String,
        val stationName: String,
        val titsaStopIds: List<String>,
        val subtitle: String? = null
    )

    private companion object {
        val KEY_SELECTED_STATION_ID = stringPreferencesKey("selected_station_id")
        val KEY_FAVORITE_LINES = stringSetPreferencesKey("favorite_lines")
        val KEY_FAVORITE_STATIONS = stringSetPreferencesKey("favorite_station_ids")
        val KEY_AUTO_GTFS_WIFI_SYNC = booleanPreferencesKey("auto_gtfs_wifi_sync")
        val KEY_LIVE_REFRESH_SECONDS = intPreferencesKey("live_refresh_seconds")
        val KEY_CUSTOM_STATIONS = stringPreferencesKey("custom_stations_json")
    }
}
