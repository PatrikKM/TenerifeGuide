package cz.tenerife.guide.core.domain.transport

import cz.tenerife.guide.core.model.transport.AppSettings
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig
import kotlinx.coroutines.flow.Flow

/**
 * Asynchronous persistence abstraction for transport user preferences, favorite lines,
 * last-selected station, and custom user stations.
 */
interface TransportPreferencesRepository {
    val settingsFlow: Flow<AppSettings>

    suspend fun setSelectedStationId(stationId: String)
    suspend fun toggleFavoriteLine(lineNumber: String)
    suspend fun toggleFavoriteStation(stationId: String)
    suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean)
    suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval)
    suspend fun addCustomStation(
        stopId: String,
        stopCode: String?,
        stopName: String,
        extraStopIds: List<String> = emptyList()
    ): StationConfig
    suspend fun removeCustomStation(stationId: String)
}
