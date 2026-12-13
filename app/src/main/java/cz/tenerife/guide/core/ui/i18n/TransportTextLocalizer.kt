package cz.tenerife.guide.core.ui.i18n

import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.DelayStatus
import cz.tenerife.guide.core.model.transport.LineType
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.time.SystemCanaryClock

fun AppThemeMode.localizedLabel(language: AppLanguage): String = when (this) {
    AppThemeMode.SYSTEM -> tr(language, "Podle systému", "System default")
    AppThemeMode.LIGHT -> tr(language, "Světlý", "Light")
    AppThemeMode.DARK -> tr(language, "Tmavý", "Dark")
}

fun DataSourceMode.localizedLabel(language: AppLanguage): String = when (this) {
    DataSourceMode.SIMULATION -> tr(language, "Simulace", "Demo")
    DataSourceMode.OFFLINE_GTFS -> "Offline GTFS"
    DataSourceMode.LIVE_TITSA, DataSourceMode.HYBRID -> tr(language, "Živě", "Live")
}

fun DelayStatus.localizedLabel(delayMinutes: Int, language: AppLanguage): String = when (this) {
    DelayStatus.ON_TIME -> tr(language, "Včas", "On time")
    DelayStatus.SLIGHT_DELAY, DelayStatus.MAJOR_DELAY -> "+$delayMinutes min"
}

fun LineType.localizedLabel(language: AppLanguage): String = when (this) {
    LineType.URBAN -> tr(language, "Městská", "Urban")
    LineType.METROPOLITAN -> tr(language, "Metropolitní", "Metropolitan")
    LineType.INTERURBAN -> tr(language, "Meziměstská", "Interurban")
    LineType.EXPRESS -> "Express"
    LineType.AIRPORT -> tr(language, "Letištní", "Airport")
}

fun LiveRefreshInterval.localizedLabel(language: AppLanguage): String = when (this) {
    LiveRefreshInterval.OFF -> tr(language, "Vypnuto", "Off")
    else -> label
}

fun SystemCanaryClock.Companion.formatCountdownLocalized(
    minutesUntil: Long,
    language: AppLanguage
): String {
    if (language == AppLanguage.CS) return formatCountdown(minutesUntil)
    return when {
        minutesUntil <= 0L -> "Now"
        minutesUntil < 60L -> "in $minutesUntil min"
        else -> {
            val hours = minutesUntil / 60L
            val mins = minutesUntil % 60L
            if (mins == 0L) "in ${hours}h" else "in ${hours}h ${mins}m"
        }
    }
}

private val EXACT_TRANSLATIONS: Map<String, String> = mapOf(
    // App & GTFS stage labels
    "Ukládání do databáze…" to "Saving to database…",
    "Ukládání zastávek do databáze…" to "Saving stops to database…",
    "Ukládání linek do databáze…" to "Saving routes to database…",
    "Ukládání kalendářů do databáze…" to "Saving calendars to database…",
    "Ukládání výjimek kalendáře…" to "Saving calendar exceptions…",
    "Ukládání spojů do databáze…" to "Saving trips to database…",
    "Ukládání průjezdů do databáze…" to "Saving stop times to database…",
    "Nepodařilo se stáhnout jízdní řády TITSA." to "Failed to download TITSA timetables.",
    "Prázdná odpověď serveru TITSA." to "Empty response from TITSA server.",
    "Zařízení je offline nebo se nepodařilo kontaktovat servery TITSA." to
        "Device is offline or TITSA servers could not be reached.",
    "Server TITSA neodpovídá (mimo Tenerife může být přístup omezen — použijte VPN Španělsko nebo ukázkový Demo režim)." to
        "TITSA server is not responding (access may be restricted outside Tenerife — use a Spain VPN or enable Demo Mode).",
    "Chyba sítě při stahování TITSA (mimo Tenerife zkuste VPN Španělsko nebo Demo režim)." to
        "Network error downloading TITSA data (outside Tenerife, try a Spain VPN or Demo Mode).",
    "Stažený GTFS archiv má neplatnou strukturu." to "Downloaded GTFS archive has an invalid structure.",
    "Nepodařilo se aktualizovat jízdní řády TITSA." to "Failed to update TITSA timetables.",
    "Neočekávaná chyba při načítání odjezdů." to "Unexpected error while loading departures.",
    "V lokální databázi zatím nejsou staženy oficiální jízdní řády TITSA (GTFS). Stáhněte je jedním kliknutím pro plně offline odjezdy." to
        "Official TITSA timetables (GTFS) are not downloaded yet. Download them in one tap for full offline departures.",
    "Vybraný spoj už není v aktuální nabídce odjezdů." to
        "The selected departure is no longer in the active schedule.",
    "Chyba při načítání detailu spoje." to "Error loading departure details.",
    "Nepodařilo se načíst offline databázi tras." to "Failed to load the offline hiking trails database.",
    "Nepodařilo se načíst detail trasy." to "Failed to load trail details.",
    "Web TITSA nevrátil žádná živá data." to "TITSA web returned no live departures.",
    "Směr dle jízdního řádu" to "As scheduled",
    "Zítra" to "Tomorrow",
    "Dnes" to "Today",
    "Orientační řád" to "Estimated timetable",

    // Station subtitles, custom stations, platforms & zones
    "Vlastní zastávka" to "Custom stop",
    "TITSA 9181 · Hlavní přestupní uzel" to "TITSA 9181 · Main interchange hub",
    "TITSA 5090 · Severní pobřeží" to "TITSA 5090 · North Coast",
    "TITSA 2625 · Severní a univerzitní uzel" to "TITSA 2625 · North & University Hub",
    "TITSA 7164 · Jižní přestupní terminál" to "TITSA 7164 · South Interchange Terminal",
    "Jižní pobřeží · automatické GTFS párování" to "South Coast · automatic GTFS matching",
    "TITSA 7571 · Jižní letiště" to "TITSA 7571 · South Airport",
    "Severní letiště · Los Rodeos" to "North Airport · Los Rodeos",
    "Přílety" to "Arrivals",
    "Terminál" to "Terminal",
    "Patro 0" to "Level 0",
    "Patro 1" to "Level 1",
    "Metropolitní linky" to "Metropolitan routes",
    "Směr La Laguna (metropolitní)" to "To La Laguna (metropolitan)",
    "Směr La Laguna / Tacoronte" to "To La Laguna / Tacoronte",
    "Směr La Laguna – Express" to "To La Laguna – Express",
    "Severní a letištní linky" to "Northern & airport routes",
    "Severní linky (TF-5)" to "Northern routes (TF-5)",
    "Směr Candelaria / Güímar" to "To Candelaria / Güímar",
    "Jižní expresní linky (TF-1)" to "Southern express routes (TF-1)",
    "Jižní linky a letiště (TF-1)" to "Southern routes & airport (TF-1)",
    "Městské linky – Centrum" to "Urban routes – Center",
    "Městské linky – Ofra / Hospital" to "Urban routes – Ofra / Hospital",
    "Městské linky – Añaza / Barranco Grande" to "Urban routes – Añaza / Barranco Grande",
    "Pobřežní linky – San Andrés / Teresitas" to "Coastal routes – San Andrés / Teresitas",
    "Městské linky – Ramblas / Somosierra" to "Urban routes – Ramblas / Somosierra",
    "Směr Santa Cruz / TF-5" to "To Santa Cruz / TF-5",
    "Směr La Orotava / Icod" to "To La Orotava / Icod",
    "Směr Santa Cruz" to "To Santa Cruz",
    "Směr Santa Cruz – Express" to "To Santa Cruz – Express",
    "Směr Tacoronte / Icod" to "To Tacoronte / Icod",
    "Směr Letiště TFN / Anaga" to "To TFN Airport / Anaga",
    "Směr Los Cristianos / TF-1" to "To Los Cristianos / TF-1",
    "Směr Playa de Las Américas" to "To Playa de Las Américas",
    "Směr Costa Adeje / Las Américas" to "To Costa Adeje / Las Américas",
    "Směr Letiště TFS / Santa Cruz" to "To TFS Airport / Santa Cruz",
    "Směr Santa Cruz / Costa Adeje" to "To Santa Cruz / Costa Adeje",
    "Směr Santa Cruz / Puerto de la Cruz" to "To Santa Cruz / Puerto de la Cruz",

    // Mock departures & tags
    "Zóna Metropolitana" to "Metropolitan Zone",
    "Zóna Santa Cruz" to "Santa Cruz Zone",
    "Severní Tenerife" to "North Tenerife",
    "Jižní Tenerife" to "South Tenerife",
    "Metropolitní" to "Metropolitan",
    "Nízkopodlažní" to "Low-floor",
    "Pobřežní trasa" to "Coastal route",
    "Bezbariérový" to "Wheelchair accessible",
    "Přes TF-5" to "Via TF-5",
    "Přímý spoj po dálnici TF-5 bez mezizastávek" to "Direct TF-5 motorway service without intermediate stops",
    "Městská" to "Urban",
    "Wi-Fi na palubě" to "Onboard Wi-Fi",
    "Dálnice TF-1" to "TF-1 Motorway",
    "Zahuštěný provoz na dálnici TF-1 u Güímaru" to "Heavy traffic on TF-1 motorway near Güímar",
    "Expres" to "Express",

    // Network corridors, regions & short labels
    "Metropolitní (autobusy)" to "Metropolitan (buses)",
    "Sever · TF-5" to "North · TF-5",
    "Jih · TF-1" to "South · TF-1",
    "Západ · Teno" to "West · Teno",
    "Teide · Hory" to "Teide · Mountains",
    "Anaga · Severovýchod" to "Anaga · Northeast",
    "Jižní pobřeží" to "South Coast",
    "Metropolitní oblast" to "Metropolitan Area",
    "Jih · Letiště" to "South · Airport",
    "Jih · Pobřeží" to "South · Coast",
    "Jih · Přestupní terminál" to "South · Interchange Terminal",
    "Jih · Turistické centrum" to "South · Resort Hub",
    "Jih · Vnitrozemí" to "South · Inland",
    "Jihovýchod · TF-1" to "Southeast · TF-1",
    "Jihozápad" to "Southwest",
    "Jižní svahy" to "Southern Slopes",
    "Masiv Teno" to "Teno Massif",
    "Národní park Teide" to "Teide National Park",
    "Severní pobřeží" to "North Coast",
    "Severozápad" to "Northwest",
    "Teno · Severozápad" to "Teno · Northwest",
    "Údolí La Orotava" to "La Orotava Valley",
    "Východ · TF-1" to "East · TF-1",
    "Západ" to "West",
    "Západní pobřeží" to "West Coast",
    "Letiště TFN" to "TFN Airport",
    "Letiště TFS" to "TFS Airport"
)

private val PATTERN_TRANSLATIONS: List<Pair<Regex, (MatchResult) -> String>> = listOf(
    Regex("^Stažený archiv GTFS neobsahuje povinné soubory: (.+)$") to { m ->
        "Downloaded GTFS archive is missing required files: ${m.groupValues[1]}"
    },
    Regex("^Server TITSA vrátil chybu HTTP (\\d+)\\. Mimo Tenerife použijte VPN \\(Španělsko\\) nebo ukázkový Demo režim\\.$") to { m ->
        "TITSA server returned HTTP ${m.groupValues[1]}. Outside Tenerife, use a Spain VPN or enable Demo Mode."
    },
    Regex("^Stanice (.+) nemá přiřazené TITSA stop ID\\.$") to { m ->
        "Station ${m.groupValues[1]} has no assigned TITSA stop ID."
    },
    Regex("^Pro stanici (.+) \\((.+)\\) nyní nejsou k dispozici žádné další odjezdy\\.$") to { m ->
        "No further departures are currently scheduled for ${m.groupValues[1]} (${m.groupValues[2]})."
    },
    Regex("^Zastávka (.+)$") to { m -> "Stop ${m.groupValues[1]}" },
    Regex("^Dársena (.+)$") to { m -> "Bay ${m.groupValues[1]}" },
    Regex("^Přestupní uzel \\(T\\) · (.+)$") to { m ->
        "Transfer Hub (T) · ${localizeTransportText(m.groupValues[1], AppLanguage.EN)}"
    },
    Regex("^TITSA ([^·]+) · Oba směry$") to { m -> "TITSA ${m.groupValues[1]} · Both directions" },
    Regex("^TITSA ([^·]+) · Přidaná zastávka$") to { m -> "TITSA ${m.groupValues[1]} · Added stop" },
    Regex("^Oba směry \\((\\d+) zastáv(?:ek|ky)\\) · TITSA (.+)$") to { m ->
        "Both directions (${m.groupValues[1]} stops) · TITSA ${m.groupValues[2]}"
    },
    Regex("^Zastávka GTFS · TITSA (.+)$") to { m -> "GTFS Stop · TITSA ${m.groupValues[1]}" },
    Regex("^GTFS zastávka \\((\\d+) směry\\) · (.+)$") to { m ->
        "GTFS stop (${m.groupValues[1]} directions) · ${m.groupValues[2]}"
    },
    Regex("^GTFS zastávka · TITSA (.+)$") to { m -> "GTFS stop · TITSA ${m.groupValues[1]}" }
)

/**
 * Translates backend/model Czech status, station, GTFS, and corridor strings into English
 * when [language] is [AppLanguage.EN], while leaving [AppLanguage.CS] untouched.
 */
fun localizeTransportText(text: String, language: AppLanguage): String {
    if (language == AppLanguage.CS || text.isBlank()) return text
    EXACT_TRANSLATIONS[text]?.let { return it }
    PATTERN_TRANSLATIONS.forEach { (regex, transform) ->
        regex.matchEntire(text)?.let { match -> return transform(match) }
    }
    return text
        .replace("Dársena ", "Bay ")
        .replace("Zóna ", "Zone ")
        .replace("Směr ", "To ")
        .replace("(Výjezd TF-1)", "(TF-1 Exit)")
}
