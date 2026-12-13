package cz.tenerife.guide.core.ui.i18n

import cz.tenerife.guide.core.model.AppThemeMode
import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.DelayStatus
import cz.tenerife.guide.core.model.transport.LineType
import cz.tenerife.guide.core.model.transport.LiveRefreshInterval
import cz.tenerife.guide.core.time.SystemCanaryClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportTextLocalizerTest {

    @Test
    fun `core enums localize cleanly in both CS and EN`() {
        assertEquals("Podle systému", AppThemeMode.SYSTEM.localizedLabel(AppLanguage.CS))
        assertEquals("System default", AppThemeMode.SYSTEM.localizedLabel(AppLanguage.EN))
        assertEquals("Simulace", DataSourceMode.SIMULATION.localizedLabel(AppLanguage.CS))
        assertEquals("Demo", DataSourceMode.SIMULATION.localizedLabel(AppLanguage.EN))
        assertEquals("Živě", DataSourceMode.LIVE_TITSA.localizedLabel(AppLanguage.CS))
        assertEquals("Live", DataSourceMode.LIVE_TITSA.localizedLabel(AppLanguage.EN))
        assertEquals("Včas", DelayStatus.ON_TIME.localizedLabel(0, AppLanguage.CS))
        assertEquals("On time", DelayStatus.ON_TIME.localizedLabel(0, AppLanguage.EN))
        assertEquals("+4 min", DelayStatus.SLIGHT_DELAY.localizedLabel(4, AppLanguage.EN))
        assertEquals("Meziměstská", LineType.INTERURBAN.localizedLabel(AppLanguage.CS))
        assertEquals("Interurban", LineType.INTERURBAN.localizedLabel(AppLanguage.EN))
        assertEquals("Vypnuto", LiveRefreshInterval.OFF.localizedLabel(AppLanguage.CS))
        assertEquals("Off", LiveRefreshInterval.OFF.localizedLabel(AppLanguage.EN))
        assertEquals("30 s", LiveRefreshInterval.SECONDS_30.localizedLabel(AppLanguage.EN))
    }

    @Test
    fun `canary countdown formats Czech and English variants`() {
        assertEquals("Nyní", SystemCanaryClock.formatCountdownLocalized(0, AppLanguage.CS))
        assertEquals("Now", SystemCanaryClock.formatCountdownLocalized(0, AppLanguage.EN))
        assertEquals("za 12 min", SystemCanaryClock.formatCountdownLocalized(12, AppLanguage.CS))
        assertEquals("in 12 min", SystemCanaryClock.formatCountdownLocalized(12, AppLanguage.EN))
        assertEquals("in 2h 15m", SystemCanaryClock.formatCountdownLocalized(135, AppLanguage.EN))
    }

    @Test
    fun `localizeTransportText translates GTFS, stations, corridors and platforms in English`() {
        assertEquals(
            "TITSA 9181 · Main interchange hub",
            localizeTransportText("TITSA 9181 · Hlavní přestupní uzel", AppLanguage.EN)
        )
        assertEquals(
            "Saving routes to database…",
            localizeTransportText("Ukládání linek do databáze…", AppLanguage.EN)
        )
        assertEquals(
            "Transfer Hub (T) · Anaga · Northeast",
            localizeTransportText("Přestupní uzel (T) · Anaga · Severovýchod", AppLanguage.EN)
        )
        assertEquals(
            "Both directions (2 stops) · TITSA 9181",
            localizeTransportText("Oba směry (2 zastávky) · TITSA 9181", AppLanguage.EN)
        )
        assertEquals("Bay 22", localizeTransportText("Dársena 22", AppLanguage.EN))
        assertTrue(
            localizeTransportText(
                "Pro stanici Santa Cruz (Centro) nyní nejsou k dispozici žádné další odjezdy.",
                AppLanguage.EN
            ).contains("No further departures")
        )
    }
}
