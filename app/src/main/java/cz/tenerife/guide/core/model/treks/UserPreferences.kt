package cz.tenerife.guide.core.model.treks

import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.ui.i18n.AppLanguage

/**
 * Locally persisted user preferences backed by Jetpack DataStore.
 */
data class UserPreferences(
    val favoriteTrekIds: Set<String> = emptySet(),
    val highContrastEnabled: Boolean = false,
    val autoNavigateDefault: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.CS,
    val demoModeEnabled: Boolean = false
)
