package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncController
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncState
import cz.tenerife.guide.core.data.transport.local.GtfsCalendarDateEntity
import cz.tenerife.guide.core.data.transport.local.GtfsCalendarEntity
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsMetadataEntity
import cz.tenerife.guide.core.data.transport.local.GtfsRouteEntity
import cz.tenerife.guide.core.data.transport.local.GtfsStopEntity
import cz.tenerife.guide.core.data.transport.local.GtfsStopTimeEntity
import cz.tenerife.guide.core.data.transport.local.GtfsTripEntity
import cz.tenerife.guide.core.data.transport.local.RawGtfsDepartureRow
import cz.tenerife.guide.core.data.transport.local.RawRouteTripCountRow
import cz.tenerife.guide.core.data.transport.local.RawTripStopLinkRow
import cz.tenerife.guide.core.data.transport.local.RawTripStopRow
import cz.tenerife.guide.core.data.transport.repository.MockDepartureRepository
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.data.transport.work.GtfsBackgroundScheduler
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.AppSettings
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.model.transport.StationConfig
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.feature.board.DepartureBoardUiState
import cz.tenerife.guide.feature.board.DepartureBoardViewModel
import cz.tenerife.guide.feature.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesAndSettingsViewModelTest {

    private val fixedNow = ZonedDateTime.of(
        2026, 12, 8, 18, 0, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    @Test
    fun favoriteLineFilterHandlesEmptyAndCombinedSearch() = runTest(UnconfinedTestDispatcher()) {
        val prefs = FakeTransportPreferencesRepository()
        val registry = DefaultStationRegistry()
        val repo = MockDepartureRepository(registry, clock)
        val viewModel = DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repo,
            canaryClock = clock,
            userPreferencesRepository = prefs,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )

        val collector = backgroundScope.launch { viewModel.uiState.collect {} }

        viewModel.onToggleFavoritesOnlyFilter()
        val emptyFavState = viewModel.uiState.value as DepartureBoardUiState.Success
        assertTrue(emptyFavState.isFavoritesFilterEmpty)
        assertTrue(emptyFavState.filteredDepartures.isEmpty())

        viewModel.onToggleFavoriteLine("014")
        viewModel.onToggleFavoriteLine("110")
        val twoFavs = viewModel.uiState.value as DepartureBoardUiState.Success
        assertFalse(twoFavs.isFavoritesFilterEmpty)
        assertEquals(setOf("014", "110"), twoFavs.filteredDepartures.map { it.lineNumber }.toSet())

        viewModel.onSearchQueryChange("Costa")
        val combined = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(listOf("110"), combined.filteredDepartures.map { it.lineNumber })

        viewModel.onDisableFavoritesFilter()
        viewModel.onClearSearch()
        val full = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(6, full.filteredDepartures.size)
        assertTrue(full.filteredDepartures.first { it.lineNumber == "014" }.isFavorite)

        collector.cancel()
    }

    @Test
    fun togglingFavoriteStationAndSearchInsertionUpdatesChromeStateAndWeatherMap() = runTest(UnconfinedTestDispatcher()) {
        val prefs = FakeTransportPreferencesRepository()
        val registry = DefaultStationRegistry()
        val repo = MockDepartureRepository(registry, clock)
        val weatherProvider = TenerifeStationWeatherProvider(okHttpClient = null, canaryClock = clock)
        val viewModel = DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repo,
            canaryClock = clock,
            userPreferencesRepository = prefs,
            weatherProvider = weatherProvider,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )

        val collector = backgroundScope.launch { viewModel.chromeState.collect {} }

        assertTrue(viewModel.chromeState.value.favoriteStationIds.isEmpty())
        assertTrue(DefaultStationRegistry.SANTA_CRUZ_ID in viewModel.chromeState.value.stationWeatherMap)

        viewModel.onToggleFavoriteStation(DefaultStationRegistry.LA_LAGUNA_ID)
        assertTrue(DefaultStationRegistry.LA_LAGUNA_ID in viewModel.chromeState.value.favoriteStationIds)

        viewModel.onInsertIntoSearch("110")
        assertEquals("110", viewModel.chromeState.value.searchQuery)

        viewModel.onToggleFavoriteStation(DefaultStationRegistry.LA_LAGUNA_ID)
        assertFalse(DefaultStationRegistry.LA_LAGUNA_ID in viewModel.chromeState.value.favoriteStationIds)

        collector.cancel()
    }

    @Test
    fun settingsViewModelUpdatesWifiScheduleIntervalAppearanceAndCustomStations() = runTest(UnconfinedTestDispatcher()) {
        val transportPrefs = FakeTransportPreferencesRepository()
        val trekPrefs = FakeTrekPreferencesRepository()
        transportPrefs.addCustomStation("4510", "4510", "Candelaria")
        var lastScheduledEnabled: Boolean? = null
        val scheduler = object : GtfsBackgroundScheduler {
            override fun syncSchedule(enabled: Boolean) {
                lastScheduledEnabled = enabled
            }
        }
        val syncController = object : GtfsSyncController {
            override val syncState: StateFlow<GtfsSyncState> = MutableStateFlow(GtfsSyncState.Idle)
            override suspend fun syncGtfs(): Result<Unit> = Result.success(Unit)
            override fun clearError() = Unit
        }

        val viewModel = SettingsViewModel(
            gtfsDao = StubMetadataDao(fixedNow),
            gtfsSyncController = syncController,
            transportPreferencesRepository = transportPrefs,
            trekPreferencesRepository = trekPrefs,
            gtfsBackgroundScheduler = scheduler,
            canaryClock = clock,
            coroutineScopeOverride = backgroundScope
        )
        val collector = backgroundScope.launch { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.hasGtfsData)
        assertEquals(1200, viewModel.uiState.value.stopsCount)
        assertEquals(1, viewModel.uiState.value.customStations.size)

        viewModel.onSelectThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, viewModel.uiState.value.themeMode)

        viewModel.onToggleHighContrast(true)
        assertTrue(viewModel.uiState.value.highContrastEnabled)

        viewModel.onToggleAutoNavigateDefault(true)
        assertTrue(viewModel.uiState.value.autoNavigateDefault)

        viewModel.onToggleAutoGtfsWifiSync(false)
        assertEquals(false, lastScheduledEnabled)
        assertFalse(viewModel.uiState.value.autoGtfsWifiSyncEnabled)

        viewModel.onSelectLiveRefreshInterval(LiveRefreshInterval.SECONDS_30)
        assertEquals(LiveRefreshInterval.SECONDS_30, viewModel.uiState.value.liveRefreshInterval)

        viewModel.onRemoveCustomStation("custom_4510")
        assertTrue(viewModel.uiState.value.customStations.isEmpty())

        collector.cancel()
    }

    private class FakeTransportPreferencesRepository : TransportPreferencesRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state

        override suspend fun setSelectedStationId(stationId: String) {
            state.value = state.value.copy(selectedStationId = stationId)
        }

        override suspend fun toggleFavoriteLine(lineNumber: String) {
            val key = AppSettings.normalizeLineKey(lineNumber)
            val next = state.value.favoriteLines.toMutableSet()
            if (!next.add(key)) next.remove(key)
            state.value = state.value.copy(favoriteLines = next)
        }

        override suspend fun toggleFavoriteStation(stationId: String) {
            val cleanId = stationId.trim()
            if (cleanId.isEmpty()) return
            val next = state.value.favoriteStationIds.toMutableSet()
            if (!next.add(cleanId)) next.remove(cleanId)
            state.value = state.value.copy(favoriteStationIds = next)
        }

        override suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean) {
            state.value = state.value.copy(autoGtfsWifiSyncEnabled = enabled)
        }

        override suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval) {
            state.value = state.value.copy(liveRefreshInterval = interval)
        }

        override suspend fun addCustomStation(
            stopId: String,
            stopCode: String?,
            stopName: String,
            extraStopIds: List<String>
        ): StationConfig {
            val station = StationConfig(
                id = "custom_$stopId",
                city = "Vlastní zastávka",
                stationName = stopName,
                titsaStopIds = (listOfNotNull(stopId, stopCode) + extraStopIds).distinct(),
                isCustom = true
            )
            state.value = state.value.copy(customStations = state.value.customStations + station)
            return station
        }

        override suspend fun removeCustomStation(stationId: String) {
            state.value = state.value.copy(
                customStations = state.value.customStations.filterNot { it.id == stationId }
            )
        }
    }

    private class FakeTrekPreferencesRepository : TrekPreferencesRepository {
        private val state = MutableStateFlow(UserPreferences())
        override fun observePreferences(): Flow<UserPreferences> = state

        override suspend fun toggleFavorite(trekId: String) {
            val current = state.value.favoriteTrekIds
            state.value = state.value.copy(
                favoriteTrekIds = if (trekId in current) current - trekId else current + trekId
            )
        }

        override suspend fun setHighContrast(enabled: Boolean) {
            state.value = state.value.copy(highContrastEnabled = enabled)
        }

        override suspend fun setAutoNavigateDefault(enabled: Boolean) {
            state.value = state.value.copy(autoNavigateDefault = enabled)
        }

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun setLanguage(language: AppLanguage) {
            state.value = state.value.copy(language = language)
        }

        override suspend fun setDemoModeEnabled(enabled: Boolean) {
            state.value = state.value.copy(demoModeEnabled = enabled)
        }
    }

    private class StubMetadataDao(now: ZonedDateTime) : GtfsDao {
        private val metadata = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 1200,
                routesCount = 140,
                tripsCount = 4500,
                stopTimesCount = 85000
            )
        )

        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadata
        override suspend fun getMetadata(): GtfsMetadataEntity? = metadata.value
        override suspend fun upsertMetadata(metadata: GtfsMetadataEntity) { this.metadata.value = metadata }
        override suspend fun insertStops(items: List<GtfsStopEntity>) = Unit
        override suspend fun insertRoutes(items: List<GtfsRouteEntity>) = Unit
        override suspend fun insertTrips(items: List<GtfsTripEntity>) = Unit
        override suspend fun insertStopTimes(items: List<GtfsStopTimeEntity>) = Unit
        override suspend fun insertCalendars(items: List<GtfsCalendarEntity>) = Unit
        override suspend fun insertCalendarDates(items: List<GtfsCalendarDateEntity>) = Unit
        override suspend fun clearStops() = Unit
        override suspend fun clearRoutes() = Unit
        override suspend fun clearTrips() = Unit
        override suspend fun clearStopTimes() = Unit
        override suspend fun clearCalendars() = Unit
        override suspend fun clearCalendarDates() = Unit
        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findChildStopsByParents(parentIds: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findStopsByNameKeyword(keyword: String) = emptyList<GtfsStopEntity>()
        override suspend fun searchStops(query: String, limit: Int) = emptyList<GtfsStopEntity>()
        override suspend fun getAllStops() = emptyList<GtfsStopEntity>()
        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ) = emptyList<GtfsStopEntity>()
        override suspend fun getCalendarsForDate(date: String) = emptyList<GtfsCalendarEntity>()
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
        override suspend fun getRoutesServingStopIds(stopIds: List<String>) = emptyList<GtfsRouteEntity>()
        override suspend fun getBusTripStopCounts() = emptyList<RawRouteTripCountRow>()
        override suspend fun getTripStopCountsForRoute(routeId: String) = emptyList<RawRouteTripCountRow>()
        override suspend fun getTripStopLinksForTrips(tripIds: List<String>) = emptyList<RawTripStopLinkRow>()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarDatesForDate(date: String) = emptyList<GtfsCalendarDateEntity>()
        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()

        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()

        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow? = null
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int) = emptyList<RawTripStopRow>()
        override suspend fun getFullTripStops(tripId: String) = emptyList<RawTripStopRow>()
    }
}
