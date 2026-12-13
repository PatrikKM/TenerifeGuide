package cz.tenerife.guide.core.di

import android.content.Context
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncController
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncManager
import cz.tenerife.guide.core.data.transport.local.GtfsDao
import cz.tenerife.guide.core.data.transport.local.GtfsDatabase
import cz.tenerife.guide.core.data.transport.remote.TitsaLiveDataSource
import cz.tenerife.guide.core.data.transport.remote.TitsaLiveScraper
import cz.tenerife.guide.core.data.transport.repository.AdaptiveDepartureRepository
import cz.tenerife.guide.core.data.transport.repository.GtfsDepartureRepository
import cz.tenerife.guide.core.data.transport.repository.HybridDepartureRepository
import cz.tenerife.guide.core.data.transport.repository.MockDepartureRepository
import cz.tenerife.guide.core.data.transport.weather.TenerifeStationWeatherProvider
import cz.tenerife.guide.core.data.transport.work.GtfsBackgroundScheduler
import cz.tenerife.guide.core.data.transport.work.WorkManagerGtfsScheduler
import cz.tenerife.guide.core.domain.transport.DefaultStationRegistry
import cz.tenerife.guide.core.domain.transport.DepartureRepository
import cz.tenerife.guide.core.domain.transport.DynamicStationRegistry
import cz.tenerife.guide.core.domain.transport.StationRegistry
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.time.CanaryClock
import cz.tenerife.guide.core.time.SystemCanaryClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GtfsHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LiveHttpClient

@Module
@InstallIn(SingletonComponent::class)
object TransportModule {

    @Provides
    @Singleton
    fun provideCanaryClock(): CanaryClock = SystemCanaryClock()

    @Provides
    @Singleton
    fun provideGtfsDatabase(
        @ApplicationContext context: Context
    ): GtfsDatabase = GtfsDatabase.create(context)

    @Provides
    fun provideGtfsDao(database: GtfsDatabase): GtfsDao = database.gtfsDao()

    @Provides
    @Singleton
    @GtfsHttpClient
    fun provideGtfsOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    @LiveHttpClient
    fun provideLiveOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideStationRegistry(
        transportPreferencesRepository: TransportPreferencesRepository
    ): StationRegistry = DynamicStationRegistry(
        builtInRegistry = DefaultStationRegistry(),
        userPreferencesRepository = transportPreferencesRepository
    )

    @Provides
    @Singleton
    fun provideGtfsSyncController(
        @ApplicationContext context: Context,
        database: GtfsDatabase,
        @GtfsHttpClient okHttpClient: OkHttpClient,
        canaryClock: CanaryClock
    ): GtfsSyncController = GtfsSyncManager(
        context = context,
        database = database,
        okHttpClient = okHttpClient,
        canaryClock = canaryClock
    )

    @Provides
    @Singleton
    fun provideTitsaLiveDataSource(
        @LiveHttpClient okHttpClient: OkHttpClient,
        canaryClock: CanaryClock
    ): TitsaLiveDataSource = TitsaLiveScraper(
        okHttpClient = okHttpClient,
        canaryClock = canaryClock
    )

    @Provides
    @Singleton
    fun provideGtfsDepartureRepository(
        gtfsDao: GtfsDao,
        stationRegistry: StationRegistry,
        canaryClock: CanaryClock
    ): GtfsDepartureRepository = GtfsDepartureRepository(
        gtfsDao = gtfsDao,
        stationRegistry = stationRegistry,
        canaryClock = canaryClock
    )

    @Provides
    @Singleton
    fun provideHybridDepartureRepository(
        gtfsRepository: GtfsDepartureRepository,
        liveDataSource: TitsaLiveDataSource,
        stationRegistry: StationRegistry
    ): HybridDepartureRepository = HybridDepartureRepository(
        gtfsRepository = gtfsRepository,
        liveDataSource = liveDataSource,
        stationRegistry = stationRegistry
    )

    @Provides
    @Singleton
    fun provideMockDepartureRepository(
        stationRegistry: StationRegistry,
        canaryClock: CanaryClock
    ): MockDepartureRepository = MockDepartureRepository(
        stationRegistry = stationRegistry,
        canaryClock = canaryClock
    )

    @Provides
    @Singleton
    fun provideAdaptiveDepartureRepository(
        gtfsDao: GtfsDao,
        hybridRepository: HybridDepartureRepository,
        mockRepository: MockDepartureRepository
    ): AdaptiveDepartureRepository = AdaptiveDepartureRepository(
        gtfsDao = gtfsDao,
        hybridRepository = hybridRepository,
        mockRepository = mockRepository
    )

    @Provides
    @Singleton
    fun provideDepartureRepository(
        adaptiveDepartureRepository: AdaptiveDepartureRepository
    ): DepartureRepository = adaptiveDepartureRepository

    @Provides
    @Singleton
    fun provideGtfsBackgroundScheduler(
        @ApplicationContext context: Context
    ): GtfsBackgroundScheduler = WorkManagerGtfsScheduler(context)

    @Provides
    @Singleton
    fun provideStationWeatherProvider(
        @LiveHttpClient okHttpClient: OkHttpClient,
        canaryClock: CanaryClock
    ): TenerifeStationWeatherProvider = TenerifeStationWeatherProvider(
        okHttpClient = okHttpClient,
        canaryClock = canaryClock
    )
}
