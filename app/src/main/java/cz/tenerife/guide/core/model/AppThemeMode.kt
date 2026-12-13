package cz.tenerife.guide.core.model

/**
 * User-selectable theme mode across the entire application.
 */
enum class AppThemeMode(
    val storageValue: String,
    val czechLabel: String
) {
    SYSTEM("system", "Podle systému"),
    LIGHT("light", "Světlý"),
    DARK("dark", "Tmavý");

    companion object {
        fun fromStorageValue(raw: String?): AppThemeMode {
            return entries.firstOrNull { it.storageValue == raw } ?: SYSTEM
        }
    }
}
