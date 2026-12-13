package cz.tenerife.guide.transport

import cz.tenerife.guide.feature.lines.GtfsRoutePattern
import cz.tenerife.guide.feature.lines.PlannerPlace
import cz.tenerife.guide.feature.lines.RouteDiagramStop
import cz.tenerife.guide.feature.lines.TitsaTripPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaTripPlannerTest {

    @Test
    fun fallbackPlannerFindsDirectOneTransferAndTwoTransferRoutesFromPuntaDelHidalgo() {
        val direct = TitsaTripPlanner.planFromFallback(
            originNodeId = "la_laguna",
            destinationNodeId = "punta_del_hidalgo"
        )
        assertTrue(direct.any { it.transferCount == 0 && it.legs.first().lineNumber in setOf("050", "105") })

        val oneTransfer = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "costa_adeje"
        )
        assertTrue(oneTransfer.isNotEmpty())
        assertTrue(oneTransfer.any { it.transferCount == 1 })

        val twoTransfer = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "parador_canadas"
        )
        assertTrue(twoTransfer.isNotEmpty())
        assertTrue(twoTransfer.first().legs.size in 2..3)

        val crossIslandMasca = TitsaTripPlanner.planFromFallback(
            originNodeId = "punta_del_hidalgo",
            destinationNodeId = "masca"
        )
        assertTrue(crossIslandMasca.isNotEmpty())
        assertTrue(crossIslandMasca.first().legs.size in 2..4)
    }

    @Test
    fun gtfsPlannerMatchesSmallStopsAndAbbreviatedNamesForDirectAndTransferTrips() {
        val stopLaLaguna = RouteDiagramStop(
            stopId = "2625",
            stopCode = "2625",
            name = "INTERCAMBIADOR LA LAGUNA",
            isTransferHub = true,
            platformCode = "1",
            sequence = 1,
            lat = 28.4810,
            lon = -16.3175
        )
        val stopTegueste = RouteDiagramStop(
            stopId = "2701",
            stopCode = "2701",
            name = "TEGUESTE",
            isTransferHub = false,
            platformCode = null,
            sequence = 2,
            lat = 28.5230,
            lon = -16.3360
        )
        val stopPunta = RouteDiagramStop(
            stopId = "2841",
            stopCode = "2841",
            name = "PTA. HIDALGO",
            isTransferHub = false,
            platformCode = null,
            sequence = 3,
            lat = 28.5720,
            lon = -16.3280
        )
        val stopSantaCruz = RouteDiagramStop(
            stopId = "9181",
            stopCode = "9181",
            name = "INTERCAMBIADOR STA. CRUZ",
            isTransferHub = true,
            platformCode = "2",
            sequence = 2,
            lat = 28.4590,
            lon = -16.2560
        )

        val patterns = listOf(
            GtfsRoutePattern(
                routeId = "R050",
                shortName = "050",
                longName = "La Laguna - Punta del Hidalgo",
                colorHex = 0xFFF87171,
                directionId = 0,
                stops = listOf(stopLaLaguna, stopTegueste, stopPunta)
            ),
            GtfsRoutePattern(
                routeId = "R014",
                shortName = "014",
                longName = "Santa Cruz - La Laguna",
                colorHex = 0xFF22C55E,
                directionId = 0,
                stops = listOf(stopSantaCruz, stopLaLaguna.copy(sequence = 2))
            )
        )

        val originSc = PlannerPlace(
            id = "sc",
            name = "Santa Cruz",
            subtitle = "Intercambiador Sta. Cruz",
            stopIds = listOf("9181"),
            lat = 28.4590,
            lon = -16.2560
        )
        val destPunta = PlannerPlace(
            id = "punta",
            name = "Punta del Hidalgo",
            subtitle = "Zastávka",
            stopIds = emptyList(),
            lat = 28.5720,
            lon = -16.3280
        )

        val results = TitsaTripPlanner.planFromGtfs(
            origin = originSc,
            destination = destPunta,
            patterns = patterns
        )
        assertTrue(results.isNotEmpty())
        val best = results.first()
        assertEquals(1, best.transferCount)
        assertEquals(listOf("014", "050"), best.legs.map { it.lineNumber })
        assertTrue(best.fromGtfs)
        assertFalse(best.transferStopNames.isEmpty())
    }
}
