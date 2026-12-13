package cz.tenerife.guide.core.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Supported UI display languages for the bilingual Tenerife Guide app.
 */
enum class AppLanguage(
    val storageValue: String,
    val flag: String,
    val label: String
) {
    CS(storageValue = "cs", flag = "🇨🇿", label = "Čeština"),
    EN(storageValue = "en", flag = "🇬🇧", label = "English");

    fun toggled(): AppLanguage = if (this == CS) EN else CS

    companion object {
        fun fromStorageValue(raw: String?): AppLanguage {
            return entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: CS
        }
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.CS }

val LocalSelectLanguage = staticCompositionLocalOf<((AppLanguage) -> Unit)?> { null }

/**
 * Returns the localized Czech or English string matching the current [LocalAppLanguage].
 */
@Composable
@ReadOnlyComposable
fun tr(cs: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.EN) en else cs

/**
 * Non-composable helper returning Czech or English text for [language].
 */
fun tr(language: AppLanguage, cs: String, en: String): String =
    if (language == AppLanguage.EN) en else cs
