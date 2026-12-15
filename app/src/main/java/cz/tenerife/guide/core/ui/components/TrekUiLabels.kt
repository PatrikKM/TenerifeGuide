package cz.tenerife.guide.core.ui.components

import cz.tenerife.guide.core.model.treks.RegionFilter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.TrekDifficulty
import cz.tenerife.guide.core.model.treks.TrekRegion
import cz.tenerife.guide.core.model.treks.TrekSortOption
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import java.util.Locale

fun TrekRegion.localizedLabel(language: AppLanguage): String = when (this) {
    TrekRegion.ANAGA -> "Anaga"
    TrekRegion.LOS_GIGANTES -> "Los Gigantes"
    TrekRegion.TEIDE -> tr(language, "NP Teide", "Teide NP")
    TrekRegion.TENO -> tr(language, "Pohoří Teno", "Teno Mountains")
    TrekRegion.SANTA_CRUZ_NORTH -> tr(language, "Santa Cruz & Sever", "Santa Cruz & North")
    TrekRegion.SOUTH_MEDANO -> tr(language, "Jih & El Médano", "South & El Médano")
}

fun TrekRegion.czechLabel(): String = localizedLabel(AppLanguage.CS)

fun RegionFilter.localizedLabel(language: AppLanguage): String = when (this) {
    RegionFilter.ANAGA -> "Anaga"
    RegionFilter.LOS_GIGANTES -> "Los Gigantes"
    RegionFilter.ALL -> tr(language, "Vše", "All")
    RegionFilter.OTHER -> tr(language, "Ostatní", "Other")
}

fun RegionFilter.czechLabel(): String = localizedLabel(AppLanguage.CS)

fun RouteType.localizedLabel(language: AppLanguage): String = when (this) {
    RouteType.LOOP -> tr(language, "Okruh", "Loop")
    RouteType.ONE_WAY -> tr(language, "Jednosměrná", "One-way")
}

fun RouteType.czechLabel(): String = localizedLabel(AppLanguage.CS)

fun TrekDifficulty.localizedLabel(language: AppLanguage): String = when (this) {
    TrekDifficulty.EASY -> tr(language, "Snadná", "Easy")
    TrekDifficulty.MODERATE -> tr(language, "Střední", "Moderate")
    TrekDifficulty.HARD -> tr(language, "Náročná", "Hard")
}

fun TrekDifficulty.czechLabel(): String = localizedLabel(AppLanguage.CS)

fun TrekSortOption.localizedLabel(language: AppLanguage): String = when (this) {
    TrekSortOption.DEFAULT -> tr(language, "Doporučené pořadí", "Recommended")
    TrekSortOption.DISTANCE_ASC -> tr(language, "Délka: od nejkratší", "Length: shortest")
    TrekSortOption.DISTANCE_DESC -> tr(language, "Délka: od nejdelší", "Length: longest")
    TrekSortOption.ELEVATION_ASC -> tr(language, "Převýšení: od nejmenšího", "Elevation: lowest")
    TrekSortOption.ELEVATION_DESC -> tr(language, "Převýšení: od největšího", "Elevation: highest")
    TrekSortOption.DIFFICULTY_ASC -> tr(language, "Náročnost: od nejsnazší", "Difficulty: easiest")
    TrekSortOption.DIFFICULTY_DESC -> tr(language, "Náročnost: od nejnáročnější", "Difficulty: hardest")
}

fun TrekSortOption.czechLabel(): String = localizedLabel(AppLanguage.CS)

fun formatDistanceKm(distanceKm: Double): String =
    String.format(Locale.forLanguageTag("cs-CZ"), "%.1f km", distanceKm)
