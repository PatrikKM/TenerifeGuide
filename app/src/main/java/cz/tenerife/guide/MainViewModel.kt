package cz.tenerife.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.tenerife.guide.core.data.transport.repository.AdaptiveDepartureRepository
import cz.tenerife.guide.core.domain.transport.TransportPreferencesRepository
import cz.tenerife.guide.core.domain.treks.TrekPreferencesRepository
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainThemeState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val highContrastEnabled: Boolean = false,
    val totalFavoritesCount: Int = 0,
    val language: AppLanguage = AppLanguage.CS,
    val demoModeEnabled: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val trekPreferencesRepository: TrekPreferencesRepository,
    transportPreferencesRepository: TransportPreferencesRepository,
    private val adaptiveDepartureRepository: AdaptiveDepartureRepository
) : ViewModel() {

    val themeState: StateFlow<MainThemeState> = combine(
        trekPreferencesRepository.observePreferences().onEach { prefs ->
            adaptiveDepartureRepository.enableSimulationPreview(prefs.demoModeEnabled)
        },
        transportPreferencesRepository.settingsFlow
    ) { trekPrefs, transportSettings ->
        MainThemeState(
            themeMode = trekPrefs.themeMode,
            highContrastEnabled = trekPrefs.highContrastEnabled,
            totalFavoritesCount = transportSettings.favoriteLines.size +
                transportSettings.favoriteStationIds.size +
                trekPrefs.favoriteTrekIds.size,
            language = trekPrefs.language,
            demoModeEnabled = trekPrefs.demoModeEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainThemeState()
    )

    fun onToggleLanguage() {
        val next = themeState.value.language.toggled()
        viewModelScope.launch {
            trekPreferencesRepository.setLanguage(next)
        }
    }

    fun onSelectLanguage(language: AppLanguage) {
        if (themeState.value.language == language) return
        viewModelScope.launch {
            trekPreferencesRepository.setLanguage(language)
        }
    }

    fun onToggleDemoMode(enabled: Boolean) {
        adaptiveDepartureRepository.enableSimulationPreview(enabled)
        viewModelScope.launch {
            trekPreferencesRepository.setDemoModeEnabled(enabled)
        }
    }
}
