package cz.tenerife.guide.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import cz.tenerife.guide.core.data.preferences.DataStoreTransportPreferencesRepository
import cz.tenerife.guide.core.data.preferences.DataStoreTrekPreferencesRepository
import cz.tenerife.guide.core.data.treks.repository.OfflineTrekRepository
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.treks.TrekRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindTrekRepository(impl: OfflineTrekRepository): TrekRepository

    @Binds
    @Singleton
    abstract fun bindTrekPreferencesRepository(
        impl: DataStoreTrekPreferencesRepository
    ): TrekPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindTransportPreferencesRepository(
        impl: DataStoreTransportPreferencesRepository
    ): TransportPreferencesRepository
}

@Module
@InstallIn(SingletonComponent::class)
object AppDataModule {

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("tenerife_guide_prefs") }
    )
}
