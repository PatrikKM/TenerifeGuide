package cz.tenerife.guide

import android.app.Application
import cz.tenerife.guide.core.data.transport.work.GtfsBackgroundScheduler
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TenerifeGuideApp : Application() {

    @Inject
    lateinit var transportPreferencesRepository: TransportPreferencesRepository

    @Inject
    lateinit var gtfsBackgroundScheduler: GtfsBackgroundScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            val settings = transportPreferencesRepository.settingsFlow.first()
            gtfsBackgroundScheduler.syncSchedule(settings.autoGtfsWifiSyncEnabled)
        }
    }
}
