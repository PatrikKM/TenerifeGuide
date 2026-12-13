package cz.tenerife.guide.core.domain.treks

import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.treks.UserPreferences
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow

/**
 * Contract for reading and mutating local trek, appearance, language, and demo preferences.
 */
interface TrekPreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun toggleFavorite(trekId: String)
    suspend fun setHighContrast(enabled: Boolean)
    suspend fun setAutoNavigateDefault(enabled: Boolean)
    suspend fun setThemeMode(themeMode: AppThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setDemoModeEnabled(enabled: Boolean)
}
