package cz.tenerife.guide.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncController
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsMetadataEntity
import cz.tenerife.guide.core.data.transport.work.GtfsBackgroundScheduler
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.AppSettings
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel(
    gtfsDao: GtfsDao,
    private val gtfsSyncController: GtfsSyncController,
    private val transportPreferencesRepository: TransportPreferencesRepository,
    private val trekPreferencesRepository: TrekPreferencesRepository?,
    private val gtfsBackgroundScheduler: GtfsBackgroundScheduler,
    private val canaryClock: CanaryClock,
    coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        gtfsDao: GtfsDao,
        gtfsSyncController: GtfsSyncController,
        transportPreferencesRepository: TransportPreferencesRepository,
        trekPreferencesRepository: TrekPreferencesRepository,
        gtfsBackgroundScheduler: GtfsBackgroundScheduler,
        canaryClock: CanaryClock
    ) : this(
        gtfsDao = gtfsDao,
        gtfsSyncController = gtfsSyncController,
        transportPreferencesRepository = transportPreferencesRepository,
        trekPreferencesRepository = trekPreferencesRepository,
        gtfsBackgroundScheduler = gtfsBackgroundScheduler,
        canaryClock = canaryClock,
        coroutineScopeOverride = null
    )

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    private val trekPrefsFlow =
        trekPreferencesRepository?.observePreferences() ?: flowOf(UserPreferences())

    val uiState: StateFlow<SettingsUiState> = combine(
        gtfsDao.observeMetadata(),
        gtfsSyncController.syncState,
        transportPreferencesRepository.settingsFlow,
        trekPrefsFlow
    ) { metadata: GtfsMetadataEntity?, syncState: GtfsSyncState, settings: AppSettings, trekPrefs: UserPreferences ->
        val updatedAtText = metadata?.lastUpdatedEpochMillis?.let { millis ->
            ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), canaryClock.zoneId)
                .format(SystemCanaryClock.DATE_TIME_FORMATTER)
        }
        SettingsUiState(
            themeMode = trekPrefs.themeMode,
            highContrastEnabled = trekPrefs.highContrastEnabled,
            autoNavigateDefault = trekPrefs.autoNavigateDefault,
            hasGtfsData = metadata != null,
            gtfsLastUpdatedFormatted = updatedAtText,
            stopsCount = metadata?.stopsCount ?: 0,
            routesCount = metadata?.routesCount ?: 0,
            tripsCount = metadata?.tripsCount ?: 0,
            stopTimesCount = metadata?.stopTimesCount ?: 0,
            gtfsSyncState = syncState,
            autoGtfsWifiSyncEnabled = settings.autoGtfsWifiSyncEnabled,
            liveRefreshInterval = settings.liveRefreshInterval,
            customStations = settings.customStations
        )
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun onSelectThemeMode(themeMode: AppThemeMode) {
        val repo = trekPreferencesRepository ?: return
        activeScope.launch {
            repo.setThemeMode(themeMode)
        }
    }

    fun onToggleHighContrast(enabled: Boolean) {
        val repo = trekPreferencesRepository ?: return
        activeScope.launch {
            repo.setHighContrast(enabled)
        }
    }

    fun onToggleAutoNavigateDefault(enabled: Boolean) {
        val repo = trekPreferencesRepository ?: return
        activeScope.launch {
            repo.setAutoNavigateDefault(enabled)
        }
    }

    fun onSyncGtfsNow() {
        val currentSync = uiState.value.gtfsSyncState
        if (currentSync is GtfsSyncState.Downloading || currentSync is GtfsSyncState.Importing) return

        activeScope.launch {
            val result = gtfsSyncController.syncGtfs()
            if (result.isFailure) {
                val syncState = gtfsSyncController.syncState.value
                val message = if (syncState is GtfsSyncState.Error) {
                    syncState.message
                } else {
                    "Nepodařilo se aktualizovat jízdní řády TITSA."
                }
                _errorEvents.emit(message)
            }
        }
    }

    fun onToggleAutoGtfsWifiSync(enabled: Boolean) {
        activeScope.launch {
            transportPreferencesRepository.setAutoGtfsWifiSyncEnabled(enabled)
            gtfsBackgroundScheduler.syncSchedule(enabled)
        }
    }

    fun onSelectLiveRefreshInterval(interval: LiveRefreshInterval) {
        activeScope.launch {
            transportPreferencesRepository.setLiveRefreshInterval(interval)
        }
    }

    fun onRemoveCustomStation(stationId: String) {
        activeScope.launch {
            transportPreferencesRepository.removeCustomStation(stationId)
        }
    }

    fun onDismissSyncError() {
        gtfsSyncController.clearError()
    }
}
