package cz.tenerife.guide.feature.settings

import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig

data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val highContrastEnabled: Boolean = false,
    val autoNavigateDefault: Boolean = false,
    val hasGtfsData: Boolean = false,
    val gtfsLastUpdatedFormatted: String? = null,
    val stopsCount: Int = 0,
    val routesCount: Int = 0,
    val tripsCount: Int = 0,
    val stopTimesCount: Int = 0,
    val gtfsSyncState: GtfsSyncState = GtfsSyncState.Idle,
    val autoGtfsWifiSyncEnabled: Boolean = true,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45,
    val customStations: List<StationConfig> = emptyList()
)
