package cz.tenerife.guide

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.guide.core.di.TransitNavigationBridge
import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.navigation.AppNavHost
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalSelectLanguage
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var navigationBridge: TransitNavigationBridge

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeState by mainViewModel.themeState.collectAsStateWithLifecycle()
            val isDarkTheme = when (themeState.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            TenerifeGuideTheme(
                darkTheme = isDarkTheme,
                highContrast = themeState.highContrastEnabled
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides themeState.language,
                    LocalSelectLanguage provides mainViewModel::onSelectLanguage
                ) {
                    AppNavHost(
                        navigationBridge = navigationBridge,
                        favoriteCount = themeState.totalFavoritesCount,
                        language = themeState.language,
                        onToggleLanguage = mainViewModel::onToggleLanguage,
                        demoModeEnabled = themeState.demoModeEnabled,
                        onToggleDemoMode = mainViewModel::onToggleDemoMode,
                        onExitApp = { finishAffinity() }
                    )
                }
            }
        }
    }
}
