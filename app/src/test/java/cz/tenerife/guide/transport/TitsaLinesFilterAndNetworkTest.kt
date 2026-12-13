package cz.tenerife.guide.transport

import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import cz.tenerife.guide.feature.lines.TitsaBusLineFilter
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaLinesFilterAndNetworkTest {

    @Test
    fun filtersOutTramsAndAcceptsStandardAndExtendedBusTypes() {
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T1", longName = "Intercambiador - Trinidad"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T2", longName = "La Cuesta - Tíncer"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "L1", longName = "Tranvía de Tenerife"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "99", longName = "Servicio Metrotenerife"))

        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "014", longName = "Santa Cruz - La Laguna"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "110", longName = "Santa Cruz - Costa Adeje"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 700, shortName = "050", longName = "La Laguna - Punta del Hidalgo"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 704, shortName = "105", longName = "Santa Cruz - Punta del Hidalgo"))
    }

    @Test
    fun identifiesTransferPointsAndRegularStopsAccurately() {
        assertTrue(TitsaBusLineFilter.isTransferStopName("SAN ISIDRO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("EL TEIDE - EL PORTILLO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("INTERCAMBIADOR STA. CRUZ"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("ESTACIÓN ICOD (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("AEROPUERTO TENERIFE NORTE"))

        assertFalse(TitsaBusLineFilter.isTransferStopName("SAN ANDRÉS"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("MERIDIANO"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("TAGANANA"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("PUNTA DEL HIDALGO"))
    }

    @Test
    fun islandNetworkTopologyIncludesPuntaDelHidalgoAndAllNodeAndCorridorLines() {
        val nodeIds = TitsaIslandNetworkData.nodes.map { it.id }.toSet()
        val corridorIds = TitsaIslandNetworkData.corridors.map { it.id }.toSet()
        val fallbackKeys = TitsaIslandNetworkData.fallbackBusRoutes
            .map { TitsaBusLineFilter.normalizeLineKey(it.shortName) }
            .toSet()

        assertTrue("punta_del_hidalgo" in nodeIds)
        assertTrue(TitsaIslandNetworkData.nodes.any { it.isTransferHub })
        assertTrue(TitsaIslandNetworkData.nodes.any { !it.isTransferHub })

        for (edge in TitsaIslandNetworkData.edges) {
            assertTrue("Missing fromId: ${edge.fromId}", edge.fromId in nodeIds)
            assertTrue("Missing toId: ${edge.toId}", edge.toId in nodeIds)
            assertTrue("Missing corridorId: ${edge.corridorId}", edge.corridorId in corridorIds)
        }

        for (node in TitsaIslandNetworkData.nodes) {
            for (line in node.lines) {
                assertTrue(
                    "Line '$line' on node '${node.id}' missing in fallbackBusRoutes",
                    TitsaBusLineFilter.normalizeLineKey(line) in fallbackKeys
                )
            }
        }

        for (corridor in TitsaIslandNetworkData.corridors) {
            for (line in corridor.summaryLines) {
                assertTrue(
                    "Line '$line' on corridor '${corridor.id}' missing in fallbackBusRoutes",
                    TitsaBusLineFilter.normalizeLineKey(line) in fallbackKeys
                )
            }
        }

        val allLabels = TitsaIslandNetworkData.corridors.map { it.name } +
            TitsaIslandNetworkData.nodes.map { it.name } +
            TitsaIslandNetworkData.fallbackBusRoutes.map { "${it.shortName} ${it.longName}" }
        assertTrue(
            allLabels.none { label ->
                val norm = TitsaBusLineFilter.normalizeText(label)
                norm.contains("TRANVIA") || norm.contains("TRAM")
            }
        )
    }

    @Test
    fun textMatcherHandlesAbbreviationsArticlesAndAccents() {
        assertTrue(TitsaTextMatcher.matches("PUNTA HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("PUNTA HIDALGO (T)", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("PTA. HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("LA LAGUNA - TEGUESTE - PTA. HIDALGO", "Punta del Hidalgo"))
        assertTrue(TitsaTextMatcher.matches("INTERCAMBIADOR STA. CRUZ", "Santa Cruz"))
        assertTrue(TitsaTextMatcher.matches("S. ANDRES", "San Andrés"))
        assertFalse(TitsaTextMatcher.matches("COSTA ADEJE", "Punta del Hidalgo"))
    }
}
