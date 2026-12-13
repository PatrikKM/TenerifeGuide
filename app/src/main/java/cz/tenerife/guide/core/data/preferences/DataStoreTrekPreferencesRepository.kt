package cz.tenerife.guide.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import cz.tenerife.guide.core.di.IoDispatcher
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists favorite treks, global theme mode, and outdoor visibility preferences via the shared
 * Jetpack DataStore instance.
 */
@Singleton
class DataStoreTrekPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : TrekPreferencesRepository {

    override fun observePreferences(): Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                favoriteTrekIds = prefs[FAVORITE_TREK_IDS] ?: emptySet(),
                highContrastEnabled = prefs[HIGH_CONTRAST_ENABLED] ?: false,
                autoNavigateDefault = prefs[AUTO_NAVIGATE_DEFAULT] ?: false,
                themeMode = AppThemeMode.fromStorageValue(prefs[THEME_MODE]),
                language = AppLanguage.fromStorageValue(prefs[APP_LANGUAGE]),
                demoModeEnabled = prefs[DEMO_MODE_ENABLED] ?: false
            )
        }
        .flowOn(ioDispatcher)

    override suspend fun toggleFavorite(trekId: String) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val current = prefs[FAVORITE_TREK_IDS] ?: emptySet()
                prefs[FAVORITE_TREK_IDS] = if (trekId in current) {
                    current - trekId
                } else {
                    current + trekId
                }
            }
        }
    }

    override suspend fun setHighContrast(enabled: Boolean) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[HIGH_CONTRAST_ENABLED] = enabled
            }
        }
    }

    override suspend fun setAutoNavigateDefault(enabled: Boolean) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[AUTO_NAVIGATE_DEFAULT] = enabled
            }
        }
    }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[THEME_MODE] = themeMode.storageValue
            }
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[APP_LANGUAGE] = language.storageValue
            }
        }
    }

    override suspend fun setDemoModeEnabled(enabled: Boolean) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                prefs[DEMO_MODE_ENABLED] = enabled
            }
        }
    }

    private companion object {
        val FAVORITE_TREK_IDS = stringSetPreferencesKey("favorite_trek_ids")
        val HIGH_CONTRAST_ENABLED = booleanPreferencesKey("high_contrast_enabled")
        val AUTO_NAVIGATE_DEFAULT = booleanPreferencesKey("auto_navigate_default")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DEMO_MODE_ENABLED = booleanPreferencesKey("demo_mode_enabled")
    }
}
