package cz.tenerife.guide.feature.lines

import cz.tenerife.guide.core.data.transport.gtfs.TitsaTextMatcher
import java.text.Normalizer

/**
 * Bus-only trunk corridor on the Tenerife island diagram (strictly excluding trams).
 */
data class BusCorridor(
    val id: String,
    val name: String,
    val colorHex: Long,
    val summaryLines: List<String>
)

/**
 * Schematic geographic node on the Tenerife bus network map.
 */
data class NetworkNode(
    val id: String,
    val name: String,
    val shortLabel: String,
    val x: Float,
    val y: Float,
    val isTransferHub: Boolean,
    val region: String,
    val lines: List<String>
)

/**
 * Small or regional GTFS bus stop projected onto the Tenerife island schematic canvas.
 */
data class MinorMapStop(
    val id: String,
    val stopIds: List<String>,
    val stopCodes: List<String>,
    val name: String,
    val shortLabel: String,
    val x: Float,
    val y: Float,
    val isTransferHub: Boolean
)

/**
 * Schematic connection between two [NetworkNode]s along a [BusCorridor].
 */
data class NetworkEdge(
    val fromId: String,
    val toId: String,
    val corridorId: String
)

/**
 * Bus route item shown in the TITSA lines list and linked to its representative stop sequence.
 */
data class BusRouteSummary(
    val routeId: String,
    val shortName: String,
    val longName: String,
    val colorHex: Long,
    val fromGtfs: Boolean
)

/**
 * Individual stop along a selected bus route diagram, distinguishing transfer hubs (`T`)
 * from intermediate stops and optionally carrying geographic/normalized coordinates.
 */
data class RouteDiagramStop(
    val stopId: String,
    val stopCode: String,
    val name: String,
    val isTransferHub: Boolean,
    val platformCode: String?,
    val sequence: Int,
    val lat: Double? = null,
    val lon: Double? = null,
    val x: Float? = null,
    val y: Float? = null
)

/**
 * Projects real WGS84 coordinates across Tenerife onto the normalized [0..1] schematic diagram space.
 */
object TenerifeGeoProjection {

    fun project(lat: Double, lon: Double): Pair<Float, Float>? {
        if (lat !in 27.90..28.70 || lon !in -17.05..-16.00) return null
        val x = (((lon + 16.95) / 0.87) * 0.90 + 0.05).toFloat().coerceIn(0.04f, 0.96f)
        val y = (((28.62 - lat) / 0.64) * 0.86 + 0.08).toFloat().coerceIn(0.06f, 0.94f)
        return x to y
    }

    fun shortStopLabel(name: String, maxChars: Int = 18): String {
        val cleaned = name.trim()
            .replace("INTERCAMBIADOR ", "Int. ")
            .replace("ESTACIÓN ", "Est. ")
            .replace("ESTACION ", "Est. ")
            .replace("AEROPUERTO ", "Aer. ")
        return if (cleaned.length <= maxChars) {
            cleaned
        } else {
            cleaned.take(maxChars - 1).trimEnd() + "…"
        }
    }
}

/**
 * Filters out trams/light rail so only TITSA bus lines and stops appear in the diagram,
 * and identifies official transfer points (`(T)`, Intercambiadores, Estaciones, Aeropuertos).
 */
object TitsaBusLineFilter {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val TRAM_KEYWORDS = listOf("TRANVIA", "TRAM", "METRO", "METROTENERIFE")
    private val TRAM_CODES = setOf("T1", "T2", "L1", "L2")
    private val LEADING_NUMBER_REGEX = Regex("""^(\d+)""")

    fun isBusRoute(
        routeType: Int,
        shortName: String,
        longName: String
    ): Boolean {
        val isBusType = routeType == 3 || routeType in 700..799
        if (!isBusType) return false
        val cleanShort = normalizeText(shortName)
        val cleanLong = normalizeText(longName)
        if (cleanShort in TRAM_CODES) return false
        val combined = "$cleanShort $cleanLong"
        if (TRAM_KEYWORDS.any { keyword -> combined.contains(keyword) }) return false
        return true
    }

    fun isTransferStopName(stopName: String): Boolean {
        val normalized = normalizeText(stopName)
        if (normalized.isEmpty()) return false
        return normalized.contains("(T)") ||
            normalized.contains("INTERCAMBIADOR") ||
            normalized.contains("ESTACION") ||
            normalized.contains("AEROPUERTO")
    }

    fun matchesRouteQuery(
        shortName: String,
        longName: String,
        query: String
    ): Boolean {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return true
        return TitsaTextMatcher.matches(shortName, cleanQuery) ||
            TitsaTextMatcher.matches(longName, cleanQuery) ||
            TitsaTextMatcher.matches("$shortName $longName", cleanQuery)
    }

    fun naturalRouteSortKey(shortName: String): Pair<Int, String> {
        val trimmed = shortName.trim()
        val num = LEADING_NUMBER_REGEX.find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
            ?: Int.MAX_VALUE
        return num to trimmed.uppercase()
    }

    fun normalizeLineKey(lineNumber: String): String {
        val cleaned = lineNumber.trim().uppercase()
        return cleaned.trimStart('0').ifEmpty { cleaned }
    }

    fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "").uppercase()
    }
}

/**
 * Declarative bus-only network topology across Tenerife, separating major `(T)` transfer hubs
 * from coastal, mountain, and village stops (including Punta del Hidalgo, Bajamar, Masca, etc.).
 * Contains zero trams.
 */
object TitsaIslandNetworkData {

    val islandOutlinePoints: List<Pair<Float, Float>> = listOf(
        0.92f to 0.14f,
        0.96f to 0.22f,
        0.84f to 0.34f,
        0.72f to 0.45f,
        0.70f to 0.57f,
        0.66f to 0.72f,
        0.58f to 0.85f,
        0.44f to 0.94f,
        0.30f to 0.90f,
        0.19f to 0.81f,
        0.12f to 0.67f,
        0.07f to 0.56f,
        0.11f to 0.47f,
        0.24f to 0.43f,
        0.38f to 0.37f,
        0.52f to 0.29f,
        0.63f to 0.20f,
        0.70f to 0.12f,
        0.78f to 0.15f
    )

    val corridors: List<BusCorridor> = listOf(
        BusCorridor(
            id = "metro",
            name = "Metropolitní (autobusy)",
            colorHex = 0xFF22C55E,
            summaryLines = listOf("014", "015", "020", "026", "228", "905", "908", "914", "920", "921", "934", "936")
        ),
        BusCorridor(
            id = "north",
            name = "Sever · TF-5",
            colorHex = 0xFF38BDF8,
            summaryLines = listOf("012", "023", "030", "051", "101", "102", "103", "105", "108", "325", "343", "345", "352", "354", "360", "363")
        ),
        BusCorridor(
            id = "south",
            name = "Jih · TF-1",
            colorHex = 0xFFF59E0B,
            summaryLines = listOf("032", "033", "034", "035", "040", "110", "111", "112", "120", "121", "122", "128", "711")
        ),
        BusCorridor(
            id = "west",
            name = "Západ · Teno",
            colorHex = 0xFF2DD4BF,
            summaryLines = listOf("325", "355", "369", "460", "462", "467", "473", "477")
        ),
        BusCorridor(
            id = "teide",
            name = "Teide · Hory",
            colorHex = 0xFFA78BFA,
            summaryLines = listOf("342", "348", "474", "480", "482")
        ),
        BusCorridor(
            id = "anaga",
            name = "Anaga · Severovýchod",
            colorHex = 0xFFF87171,
            summaryLines = listOf("050", "057", "076", "077", "105", "224", "273", "275", "910", "945", "946", "947")
        ),
        BusCorridor(
            id = "medano",
            name = "Jižní pobřeží",
            colorHex = 0xFFA3E635,
            summaryLines = listOf("408", "410", "411", "415", "416", "418", "470")
        )
    )

    val nodes: List<NetworkNode> = listOf(
        NetworkNode(
            id = "santa_cruz",
            name = "Intercambiador Sta. Cruz",
            shortLabel = "Sta. Cruz",
            x = 0.80f,
            y = 0.30f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "015", "020", "026", "102", "103", "105", "108", "110", "111", "112", "120", "711", "905", "908", "910", "914", "920", "921", "934", "936", "945", "946", "947")
        ),
        NetworkNode(
            id = "la_cuesta",
            name = "La Cuesta (T)",
            shortLabel = "La Cuesta",
            x = 0.75f,
            y = 0.27f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "026", "228")
        ),
        NetworkNode(
            id = "la_laguna",
            name = "Intercambiador La Laguna",
            shortLabel = "La Laguna",
            x = 0.70f,
            y = 0.25f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "015", "020", "050", "051", "057", "076", "077", "101", "102", "103", "105", "108", "224", "273", "275")
        ),
        NetworkNode(
            id = "tfn",
            name = "Aeropuerto Tenerife Norte (TFN)",
            shortLabel = "Letiště TFN",
            x = 0.64f,
            y = 0.24f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("020", "030", "102", "108", "343")
        ),
        NetworkNode(
            id = "tegueste",
            name = "Tegueste",
            shortLabel = "Tegueste",
            x = 0.68f,
            y = 0.20f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("050", "051", "057", "105")
        ),
        NetworkNode(
            id = "bajamar",
            name = "Bajamar",
            shortLabel = "Bajamar",
            x = 0.67f,
            y = 0.16f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("050", "105", "224")
        ),
        NetworkNode(
            id = "punta_del_hidalgo",
            name = "Punta del Hidalgo",
            shortLabel = "Pta. Hidalgo",
            x = 0.71f,
            y = 0.13f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("050", "105")
        ),
        NetworkNode(
            id = "san_andres",
            name = "San Andrés",
            shortLabel = "San Andrés",
            x = 0.85f,
            y = 0.25f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("910", "945", "946", "947")
        ),
        NetworkNode(
            id = "las_teresitas",
            name = "Playa de Las Teresitas",
            shortLabel = "Teresitas",
            x = 0.87f,
            y = 0.23f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("910")
        ),
        NetworkNode(
            id = "cruz_del_carmen",
            name = "Cruz del Carmen",
            shortLabel = "Cruz Carmen",
            x = 0.77f,
            y = 0.20f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("076", "077", "273", "275")
        ),
        NetworkNode(
            id = "taborno",
            name = "Taborno",
            shortLabel = "Taborno",
            x = 0.80f,
            y = 0.16f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("275")
        ),
        NetworkNode(
            id = "afur",
            name = "Afur",
            shortLabel = "Afur",
            x = 0.75f,
            y = 0.15f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("076")
        ),
        NetworkNode(
            id = "el_bailadero",
            name = "El Bailadero",
            shortLabel = "El Bailadero",
            x = 0.83f,
            y = 0.19f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("077", "946")
        ),
        NetworkNode(
            id = "taganana",
            name = "Taganana",
            shortLabel = "Taganana",
            x = 0.84f,
            y = 0.15f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("946")
        ),
        NetworkNode(
            id = "almaciga",
            name = "Almáciga · Benijo",
            shortLabel = "Almáciga",
            x = 0.88f,
            y = 0.14f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("946")
        ),
        NetworkNode(
            id = "igueste",
            name = "Igueste de San Andrés",
            shortLabel = "Igueste",
            x = 0.90f,
            y = 0.21f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("945")
        ),
        NetworkNode(
            id = "chamorga",
            name = "Chamorga",
            shortLabel = "Chamorga",
            x = 0.93f,
            y = 0.16f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("947")
        ),
        NetworkNode(
            id = "tacoronte",
            name = "Tacoronte (T)",
            shortLabel = "Tacoronte",
            x = 0.58f,
            y = 0.27f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("012", "023", "051", "101", "102", "108")
        ),
        NetworkNode(
            id = "el_sauzal",
            name = "El Sauzal (T)",
            shortLabel = "El Sauzal",
            x = 0.54f,
            y = 0.29f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("101", "102", "108")
        ),
        NetworkNode(
            id = "la_matanza",
            name = "La Matanza de Acentejo",
            shortLabel = "La Matanza",
            x = 0.51f,
            y = 0.31f,
            isTransferHub = false,
            region = "Sever · TF-5",
            lines = listOf("101", "102")
        ),
        NetworkNode(
            id = "santa_ursula",
            name = "Santa Úrsula",
            shortLabel = "Sta. Úrsula",
            x = 0.48f,
            y = 0.33f,
            isTransferHub = false,
            region = "Sever · TF-5",
            lines = listOf("101", "102")
        ),
        NetworkNode(
            id = "la_orotava",
            name = "Estación La Orotava (T)",
            shortLabel = "La Orotava",
            x = 0.45f,
            y = 0.37f,
            isTransferHub = true,
            region = "Údolí La Orotava",
            lines = listOf("101", "102", "108", "345", "348", "352")
        ),
        NetworkNode(
            id = "puerto_cruz",
            name = "Estación Puerto de la Cruz",
            shortLabel = "Puerto Cruz",
            x = 0.41f,
            y = 0.32f,
            isTransferHub = true,
            region = "Severní pobřeží",
            lines = listOf("102", "103", "325", "343", "348", "352", "363")
        ),
        NetworkNode(
            id = "los_realejos",
            name = "Los Realejos (T)",
            shortLabel = "Realejos",
            x = 0.36f,
            y = 0.37f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("108", "325", "352", "354", "363")
        ),
        NetworkNode(
            id = "icod",
            name = "Estación Icod de los Vinos (T)",
            shortLabel = "Icod",
            x = 0.26f,
            y = 0.43f,
            isTransferHub = true,
            region = "Severozápad",
            lines = listOf("108", "325", "354", "360", "363", "460")
        ),
        NetworkNode(
            id = "garachico",
            name = "Garachico",
            shortLabel = "Garachico",
            x = 0.20f,
            y = 0.44f,
            isTransferHub = false,
            region = "Severozápad",
            lines = listOf("363")
        ),
        NetworkNode(
            id = "los_silos",
            name = "Los Silos",
            shortLabel = "Los Silos",
            x = 0.15f,
            y = 0.46f,
            isTransferHub = false,
            region = "Severozápad",
            lines = listOf("363")
        ),
        NetworkNode(
            id = "buenavista",
            name = "Buenavista del Norte (T)",
            shortLabel = "Buenavista",
            x = 0.11f,
            y = 0.48f,
            isTransferHub = true,
            region = "Teno · Severozápad",
            lines = listOf("355", "363", "369")
        ),
        NetworkNode(
            id = "punta_de_teno",
            name = "Punta de Teno",
            shortLabel = "Pta. de Teno",
            x = 0.05f,
            y = 0.52f,
            isTransferHub = false,
            region = "Masiv Teno",
            lines = listOf("369")
        ),
        NetworkNode(
            id = "el_portillo",
            name = "El Teide – El Portillo (T)",
            shortLabel = "El Portillo",
            x = 0.45f,
            y = 0.49f,
            isTransferHub = true,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "teleferico_teide",
            name = "Teleférico del Teide",
            shortLabel = "Teleférico",
            x = 0.40f,
            y = 0.56f,
            isTransferHub = false,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "parador_canadas",
            name = "Parador de Las Cañadas",
            shortLabel = "Las Cañadas",
            x = 0.37f,
            y = 0.63f,
            isTransferHub = false,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "vilaflor",
            name = "Vilaflor",
            shortLabel = "Vilaflor",
            x = 0.36f,
            y = 0.74f,
            isTransferHub = false,
            region = "Jižní svahy",
            lines = listOf("342", "474", "482")
        ),
        NetworkNode(
            id = "arona",
            name = "Arona",
            shortLabel = "Arona",
            x = 0.32f,
            y = 0.80f,
            isTransferHub = false,
            region = "Jižní svahy",
            lines = listOf("480", "482")
        ),
        NetworkNode(
            id = "masca",
            name = "Masca",
            shortLabel = "Masca",
            x = 0.14f,
            y = 0.55f,
            isTransferHub = false,
            region = "Masiv Teno",
            lines = listOf("355")
        ),
        NetworkNode(
            id = "santiago_teide",
            name = "Santiago del Teide (T)",
            shortLabel = "Santiago T.",
            x = 0.21f,
            y = 0.59f,
            isTransferHub = true,
            region = "Západ",
            lines = listOf("325", "355", "460", "462")
        ),
        NetworkNode(
            id = "los_gigantes",
            name = "Acantilados de Los Gigantes",
            shortLabel = "Los Gigantes",
            x = 0.13f,
            y = 0.65f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("325", "462", "473", "477")
        ),
        NetworkNode(
            id = "tamaimo",
            name = "Tamaimo (T)",
            shortLabel = "Tamaimo",
            x = 0.21f,
            y = 0.66f,
            isTransferHub = true,
            region = "Západ",
            lines = listOf("325", "460", "462", "473", "477")
        ),
        NetworkNode(
            id = "guia_de_isora",
            name = "Guía de Isora (T)",
            shortLabel = "Guía Isora",
            x = 0.23f,
            y = 0.72f,
            isTransferHub = true,
            region = "Jihozápad",
            lines = listOf("460", "462", "473")
        ),
        NetworkNode(
            id = "alcala",
            name = "Alcalá",
            shortLabel = "Alcalá",
            x = 0.16f,
            y = 0.73f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("473", "477")
        ),
        NetworkNode(
            id = "playa_san_juan",
            name = "Playa de San Juan",
            shortLabel = "P. San Juan",
            x = 0.19f,
            y = 0.78f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("473", "477")
        ),
        NetworkNode(
            id = "candelaria",
            name = "Candelaria (T)",
            shortLabel = "Candelaria",
            x = 0.70f,
            y = 0.45f,
            isTransferHub = true,
            region = "Východ · TF-1",
            lines = listOf("111", "120", "121", "122")
        ),
        NetworkNode(
            id = "guimar",
            name = "Estación Güímar (T)",
            shortLabel = "Güímar",
            x = 0.65f,
            y = 0.53f,
            isTransferHub = true,
            region = "Východ · TF-1",
            lines = listOf("111", "120", "121", "128")
        ),
        NetworkNode(
            id = "fasnia",
            name = "Fasnia",
            shortLabel = "Fasnia",
            x = 0.63f,
            y = 0.64f,
            isTransferHub = false,
            region = "Jihovýchod · TF-1",
            lines = listOf("032", "033", "111")
        ),
        NetworkNode(
            id = "arico",
            name = "Arico",
            shortLabel = "Arico",
            x = 0.59f,
            y = 0.72f,
            isTransferHub = false,
            region = "Jihovýchod · TF-1",
            lines = listOf("034", "035", "111")
        ),
        NetworkNode(
            id = "granadilla",
            name = "Granadilla de Abona (T)",
            shortLabel = "Granadilla",
            x = 0.49f,
            y = 0.74f,
            isTransferHub = true,
            region = "Jih · Vnitrozemí",
            lines = listOf("035", "408", "416", "474")
        ),
        NetworkNode(
            id = "san_isidro",
            name = "San Isidro (T)",
            shortLabel = "San Isidro",
            x = 0.52f,
            y = 0.80f,
            isTransferHub = true,
            region = "Jih · TF-1",
            lines = listOf("110", "111", "408", "410", "411", "416", "470")
        ),
        NetworkNode(
            id = "el_medano",
            name = "El Médano",
            shortLabel = "El Médano",
            x = 0.54f,
            y = 0.88f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("408", "410", "411", "470")
        ),
        NetworkNode(
            id = "tfs",
            name = "Aeropuerto Tenerife Sur (TFS)",
            shortLabel = "Letiště TFS",
            x = 0.46f,
            y = 0.85f,
            isTransferHub = true,
            region = "Jih · Letiště",
            lines = listOf("040", "111", "343", "415", "711")
        ),
        NetworkNode(
            id = "los_abrigos",
            name = "Los Abrigos",
            shortLabel = "Los Abrigos",
            x = 0.46f,
            y = 0.91f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("415", "470")
        ),
        NetworkNode(
            id = "las_galletas",
            name = "Las Galletas",
            shortLabel = "Las Galletas",
            x = 0.39f,
            y = 0.92f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("415", "467", "470")
        ),
        NetworkNode(
            id = "los_cristianos",
            name = "Los Cristianos (T)",
            shortLabel = "Los Cristianos",
            x = 0.31f,
            y = 0.88f,
            isTransferHub = true,
            region = "Jih · Turistické centrum",
            lines = listOf("040", "110", "111", "342", "418", "467", "470", "480", "482", "711")
        ),
        NetworkNode(
            id = "playa_americas",
            name = "Playa de Las Américas",
            shortLabel = "Las Américas",
            x = 0.27f,
            y = 0.86f,
            isTransferHub = false,
            region = "Jih · Pobřeží",
            lines = listOf("040", "110", "111", "418", "467", "473", "711")
        ),
        NetworkNode(
            id = "costa_adeje",
            name = "Estación Costa Adeje",
            shortLabel = "Costa Adeje",
            x = 0.24f,
            y = 0.83f,
            isTransferHub = true,
            region = "Jih · Přestupní terminál",
            lines = listOf("040", "110", "111", "342", "418", "460", "467", "473", "711")
        )
    )

    val edges: List<NetworkEdge> = listOf(
        NetworkEdge("santa_cruz", "la_cuesta", "metro"),
        NetworkEdge("la_cuesta", "la_laguna", "metro"),
        NetworkEdge("la_laguna", "tfn", "metro"),

        NetworkEdge("santa_cruz", "san_andres", "anaga"),
        NetworkEdge("san_andres", "las_teresitas", "anaga"),
        NetworkEdge("san_andres", "el_bailadero", "anaga"),
        NetworkEdge("el_bailadero", "taganana", "anaga"),
        NetworkEdge("taganana", "almaciga", "anaga"),
        NetworkEdge("san_andres", "igueste", "anaga"),
        NetworkEdge("igueste", "chamorga", "anaga"),
        NetworkEdge("la_laguna", "cruz_del_carmen", "anaga"),
        NetworkEdge("cruz_del_carmen", "taborno", "anaga"),
        NetworkEdge("cruz_del_carmen", "afur", "anaga"),
        NetworkEdge("cruz_del_carmen", "el_bailadero", "anaga"),
        NetworkEdge("la_laguna", "tegueste", "anaga"),
        NetworkEdge("tegueste", "bajamar", "anaga"),
        NetworkEdge("bajamar", "punta_del_hidalgo", "anaga"),

        NetworkEdge("santa_cruz", "la_laguna", "north"),
        NetworkEdge("la_laguna", "tfn", "north"),
        NetworkEdge("tfn", "tacoronte", "north"),
        NetworkEdge("tacoronte", "el_sauzal", "north"),
        NetworkEdge("el_sauzal", "la_matanza", "north"),
        NetworkEdge("la_matanza", "santa_ursula", "north"),
        NetworkEdge("santa_ursula", "la_orotava", "north"),
        NetworkEdge("santa_ursula", "puerto_cruz", "north"),
        NetworkEdge("la_orotava", "puerto_cruz", "north"),
        NetworkEdge("puerto_cruz", "los_realejos", "north"),
        NetworkEdge("la_orotava", "los_realejos", "north"),
        NetworkEdge("los_realejos", "icod", "north"),
        NetworkEdge("icod", "garachico", "north"),
        NetworkEdge("garachico", "los_silos", "north"),
        NetworkEdge("los_silos", "buenavista", "north"),

        NetworkEdge("puerto_cruz", "la_orotava", "teide"),
        NetworkEdge("la_orotava", "el_portillo", "teide"),
        NetworkEdge("el_portillo", "teleferico_teide", "teide"),
        NetworkEdge("teleferico_teide", "parador_canadas", "teide"),
        NetworkEdge("parador_canadas", "vilaflor", "teide"),
        NetworkEdge("vilaflor", "arona", "teide"),
        NetworkEdge("arona", "los_cristianos", "teide"),
        NetworkEdge("los_cristianos", "costa_adeje", "teide"),

        NetworkEdge("buenavista", "punta_de_teno", "west"),
        NetworkEdge("icod", "santiago_teide", "west"),
        NetworkEdge("buenavista", "masca", "west"),
        NetworkEdge("masca", "santiago_teide", "west"),
        NetworkEdge("santiago_teide", "tamaimo", "west"),
        NetworkEdge("tamaimo", "los_gigantes", "west"),
        NetworkEdge("tamaimo", "guia_de_isora", "west"),
        NetworkEdge("los_gigantes", "alcala", "west"),
        NetworkEdge("guia_de_isora", "alcala", "west"),
        NetworkEdge("alcala", "playa_san_juan", "west"),
        NetworkEdge("playa_san_juan", "costa_adeje", "west"),
        NetworkEdge("guia_de_isora", "costa_adeje", "west"),

        NetworkEdge("santa_cruz", "candelaria", "south"),
        NetworkEdge("candelaria", "guimar", "south"),
        NetworkEdge("guimar", "fasnia", "south"),
        NetworkEdge("fasnia", "arico", "south"),
        NetworkEdge("arico", "san_isidro", "south"),
        NetworkEdge("san_isidro", "tfs", "south"),
        NetworkEdge("tfs", "los_cristianos", "south"),
        NetworkEdge("los_cristianos", "playa_americas", "south"),
        NetworkEdge("playa_americas", "costa_adeje", "south"),

        NetworkEdge("san_isidro", "granadilla", "medano"),
        NetworkEdge("granadilla", "vilaflor", "medano"),
        NetworkEdge("san_isidro", "el_medano", "medano"),
        NetworkEdge("el_medano", "tfs", "medano"),
        NetworkEdge("el_medano", "los_abrigos", "medano"),
        NetworkEdge("los_abrigos", "las_galletas", "medano"),
        NetworkEdge("las_galletas", "los_cristianos", "medano")
    )

    val fallbackBusRoutes: List<BusRouteSummary> = listOf(
        BusRouteSummary("012", "012", "La Laguna - El Sauzal - Tacoronte", 0xFF38BDF8, false),
        BusRouteSummary("014", "014", "Santa Cruz - La Cuesta - La Laguna", 0xFF22C55E, false),
        BusRouteSummary("015", "015", "Santa Cruz - La Laguna (Express)", 0xFF22C55E, false),
        BusRouteSummary("020", "020", "Santa Cruz - La Laguna - Aeropuerto Norte", 0xFF22C55E, false),
        BusRouteSummary("023", "023", "La Laguna - El Sauzal - Tacoronte", 0xFF38BDF8, false),
        BusRouteSummary("026", "026", "Santa Cruz - La Cuesta - La Laguna (Ofra)", 0xFF22C55E, false),
        BusRouteSummary("030", "030", "Puerto de la Cruz - Aeropuerto Norte (Express)", 0xFF38BDF8, false),
        BusRouteSummary("032", "032", "Güímar - Fasnia - Arico", 0xFFF59E0B, false),
        BusRouteSummary("033", "033", "Güímar - Fasnia - La Cisnera", 0xFFF59E0B, false),
        BusRouteSummary("034", "034", "El Tablado - Arico - Granadilla", 0xFFF59E0B, false),
        BusRouteSummary("035", "035", "Güímar - Arico - Granadilla", 0xFFF59E0B, false),
        BusRouteSummary("040", "040", "Aeropuerto Sur - Los Cristianos - Costa Adeje", 0xFFF59E0B, false),
        BusRouteSummary("050", "050", "La Laguna - Tegueste - Bajamar - Punta del Hidalgo", 0xFFF87171, false),
        BusRouteSummary("051", "051", "La Laguna - Tegueste - Tejina - Tacoronte", 0xFF38BDF8, false),
        BusRouteSummary("057", "057", "La Laguna - Tegueste - Pedro Álvarez", 0xFFF87171, false),
        BusRouteSummary("076", "076", "La Laguna - Cruz del Carmen - Afur", 0xFFF87171, false),
        BusRouteSummary("077", "077", "La Laguna - Cruz del Carmen - El Bailadero", 0xFFF87171, false),
        BusRouteSummary("101", "101", "La Laguna - Tacoronte - La Orotava", 0xFF38BDF8, false),
        BusRouteSummary("102", "102", "Santa Cruz - Aeropuerto Norte - Puerto de la Cruz", 0xFF38BDF8, false),
        BusRouteSummary("103", "103", "Santa Cruz - Puerto de la Cruz (Express)", 0xFF38BDF8, false),
        BusRouteSummary("105", "105", "Santa Cruz - La Laguna - Tegueste - Punta del Hidalgo", 0xFF38BDF8, false),
        BusRouteSummary("108", "108", "Santa Cruz - La Orotava - Icod de los Vinos", 0xFF38BDF8, false),
        BusRouteSummary("110", "110", "Santa Cruz - Costa Adeje (Directo)", 0xFFF59E0B, false),
        BusRouteSummary("111", "111", "Santa Cruz - Aeropuerto Sur - Costa Adeje", 0xFFF59E0B, false),
        BusRouteSummary("112", "112", "Santa Cruz - San Isidro - Los Cristianos (Express)", 0xFFF59E0B, false),
        BusRouteSummary("120", "120", "Santa Cruz - Candelaria - Güímar", 0xFFF59E0B, false),
        BusRouteSummary("121", "121", "Santa Cruz - Candelaria - Güímar (por Puertito)", 0xFFF59E0B, false),
        BusRouteSummary("122", "122", "Santa Cruz - Candelaria", 0xFFF59E0B, false),
        BusRouteSummary("128", "128", "Güímar - Arafo - Candelaria", 0xFFF59E0B, false),
        BusRouteSummary("224", "224", "La Laguna - Bajamar - Valle de Guerra", 0xFFF87171, false),
        BusRouteSummary("228", "228", "Santa Cruz - La Cuesta - Los Campitos", 0xFF22C55E, false),
        BusRouteSummary("273", "273", "La Laguna - Cruz del Carmen", 0xFFF87171, false),
        BusRouteSummary("275", "275", "La Laguna - Cruz del Carmen - Taborno", 0xFFF87171, false),
        BusRouteSummary("325", "325", "Puerto de la Cruz - Icod - Santiago del Teide - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("342", "342", "Costa Adeje - Vilaflor - El Teide", 0xFFA78BFA, false),
        BusRouteSummary("343", "343", "Puerto de la Cruz - Aeropuerto Norte - Aeropuerto Sur - Costa Adeje", 0xFF38BDF8, false),
        BusRouteSummary("345", "345", "Puerto de la Cruz - La Orotava - Aguamansa", 0xFF38BDF8, false),
        BusRouteSummary("348", "348", "Puerto de la Cruz - La Orotava - El Teide", 0xFFA78BFA, false),
        BusRouteSummary("352", "352", "Puerto de la Cruz - La Orotava - Los Realejos", 0xFF38BDF8, false),
        BusRouteSummary("354", "354", "Puerto de la Cruz - Los Realejos - Icod de los Vinos", 0xFF38BDF8, false),
        BusRouteSummary("355", "355", "Buenavista - Masca - Santiago del Teide", 0xFF2DD4BF, false),
        BusRouteSummary("360", "360", "Icod de los Vinos - La Guancha - Los Realejos", 0xFF38BDF8, false),
        BusRouteSummary("363", "363", "Puerto de la Cruz - Icod - Garachico - Buenavista", 0xFF38BDF8, false),
        BusRouteSummary("369", "369", "Buenavista del Norte - Punta de Teno", 0xFF2DD4BF, false),
        BusRouteSummary("408", "408", "Granadilla - San Isidro - El Médano", 0xFFA3E635, false),
        BusRouteSummary("410", "410", "Granadilla - San Isidro - El Médano", 0xFFA3E635, false),
        BusRouteSummary("411", "411", "San Isidro - El Médano - Montaña Roja", 0xFFA3E635, false),
        BusRouteSummary("415", "415", "El Fraile - Las Galletas - Aeropuerto Sur", 0xFFA3E635, false),
        BusRouteSummary("416", "416", "Granadilla - San Isidro - Adeje", 0xFFA3E635, false),
        BusRouteSummary("418", "418", "Los Cristianos - Costa Adeje - Valle San Lorenzo", 0xFFA3E635, false),
        BusRouteSummary("460", "460", "Icod de los Vinos - Santiago del Teide - Costa Adeje", 0xFF2DD4BF, false),
        BusRouteSummary("462", "462", "Guía de Isora - Tamaimo - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("467", "467", "Costa Adeje - Los Cristianos - Las Galletas", 0xFF2DD4BF, false),
        BusRouteSummary("470", "470", "El Médano - Las Galletas - Los Cristianos", 0xFFA3E635, false),
        BusRouteSummary("473", "473", "Los Cristianos - Costa Adeje - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("474", "474", "Granadilla - San Miguel - Vilaflor", 0xFFA78BFA, false),
        BusRouteSummary("477", "477", "Costa Adeje - Playa San Juan - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("480", "480", "Los Cristianos - Arona", 0xFFA78BFA, false),
        BusRouteSummary("482", "482", "Los Cristianos - Arona - Vilaflor", 0xFFA78BFA, false),
        BusRouteSummary("711", "711", "Santa Cruz - Aeropuerto Sur - Costa Adeje (Nocturno)", 0xFFF59E0B, false),
        BusRouteSummary("905", "905", "Santa Cruz - Ofra (Las Retamas)", 0xFF22C55E, false),
        BusRouteSummary("908", "908", "Santa Cruz - Ofra - Barrio Nuevo", 0xFF22C55E, false),
        BusRouteSummary("910", "910", "Santa Cruz - San Andrés - Playa de Las Teresitas", 0xFFF87171, false),
        BusRouteSummary("914", "914", "Santa Cruz - Plaza Weyler - Circular", 0xFF22C55E, false),
        BusRouteSummary("920", "920", "Santa Cruz - Ramblas - Circular", 0xFF22C55E, false),
        BusRouteSummary("921", "921", "Santa Cruz - Somosierra - Circular", 0xFF22C55E, false),
        BusRouteSummary("934", "934", "Santa Cruz - Añaza - Taco - Circular", 0xFF22C55E, false),
        BusRouteSummary("936", "936", "Santa Cruz - Barranco Grande - Circular", 0xFF22C55E, false),
        BusRouteSummary("945", "945", "Santa Cruz - San Andrés - Igueste de San Andrés", 0xFFF87171, false),
        BusRouteSummary("946", "946", "Santa Cruz - San Andrés - Taganana - Almáciga", 0xFFF87171, false),
        BusRouteSummary("947", "947", "Santa Cruz - San Andrés - Igueste - Chamorga", 0xFFF87171, false)
    )

    val fallbackRouteNodeIds: Map<String, List<String>> = mapOf(
        "12" to listOf("la_laguna", "tacoronte", "el_sauzal"),
        "14" to listOf("santa_cruz", "la_cuesta", "la_laguna"),
        "15" to listOf("santa_cruz", "la_laguna"),
        "20" to listOf("santa_cruz", "la_laguna", "tfn"),
        "23" to listOf("la_laguna", "tacoronte", "el_sauzal"),
        "26" to listOf("santa_cruz", "la_cuesta", "la_laguna"),
        "30" to listOf("tfn", "puerto_cruz"),
        "32" to listOf("guimar", "fasnia", "arico"),
        "33" to listOf("guimar", "fasnia"),
        "34" to listOf("arico", "granadilla"),
        "35" to listOf("guimar", "arico", "granadilla"),
        "40" to listOf("tfs", "los_cristianos", "playa_americas", "costa_adeje"),
        "50" to listOf("la_laguna", "tegueste", "bajamar", "punta_del_hidalgo"),
        "51" to listOf("la_laguna", "tegueste", "tacoronte"),
        "57" to listOf("la_laguna", "tegueste"),
        "76" to listOf("la_laguna", "cruz_del_carmen", "afur"),
        "77" to listOf("la_laguna", "cruz_del_carmen", "el_bailadero"),
        "101" to listOf("la_laguna", "tacoronte", "el_sauzal", "la_matanza", "santa_ursula", "la_orotava"),
        "102" to listOf("santa_cruz", "la_laguna", "tfn", "tacoronte", "el_sauzal", "la_matanza", "santa_ursula", "puerto_cruz"),
        "103" to listOf("santa_cruz", "la_laguna", "puerto_cruz"),
        "105" to listOf("santa_cruz", "la_laguna", "tegueste", "bajamar", "punta_del_hidalgo"),
        "108" to listOf("santa_cruz", "la_laguna", "tfn", "tacoronte", "el_sauzal", "la_orotava", "los_realejos", "icod"),
        "110" to listOf("santa_cruz", "san_isidro", "los_cristianos", "playa_americas", "costa_adeje"),
        "111" to listOf("santa_cruz", "candelaria", "guimar", "fasnia", "arico", "san_isidro", "tfs", "los_cristianos", "playa_americas", "costa_adeje"),
        "112" to listOf("santa_cruz", "san_isidro", "los_cristianos"),
        "120" to listOf("santa_cruz", "candelaria", "guimar"),
        "121" to listOf("santa_cruz", "candelaria", "guimar"),
        "122" to listOf("santa_cruz", "candelaria"),
        "128" to listOf("candelaria", "guimar"),
        "224" to listOf("la_laguna", "bajamar"),
        "228" to listOf("santa_cruz", "la_cuesta"),
        "273" to listOf("la_laguna", "cruz_del_carmen"),
        "275" to listOf("la_laguna", "cruz_del_carmen", "taborno"),
        "325" to listOf("puerto_cruz", "los_realejos", "icod", "santiago_teide", "tamaimo", "los_gigantes"),
        "342" to listOf("costa_adeje", "los_cristianos", "vilaflor", "parador_canadas", "teleferico_teide", "el_portillo"),
        "343" to listOf("puerto_cruz", "tfn", "tfs", "los_cristianos", "costa_adeje"),
        "345" to listOf("puerto_cruz", "la_orotava"),
        "348" to listOf("puerto_cruz", "la_orotava", "el_portillo", "teleferico_teide", "parador_canadas"),
        "352" to listOf("puerto_cruz", "la_orotava", "los_realejos"),
        "354" to listOf("puerto_cruz", "los_realejos", "icod"),
        "355" to listOf("buenavista", "masca", "santiago_teide"),
        "360" to listOf("los_realejos", "icod"),
        "363" to listOf("puerto_cruz", "los_realejos", "icod", "garachico", "los_silos", "buenavista"),
        "369" to listOf("buenavista", "punta_de_teno"),
        "408" to listOf("granadilla", "san_isidro", "el_medano"),
        "410" to listOf("granadilla", "san_isidro", "el_medano"),
        "411" to listOf("san_isidro", "el_medano"),
        "415" to listOf("las_galletas", "los_abrigos", "tfs"),
        "416" to listOf("granadilla", "san_isidro", "los_cristianos", "costa_adeje"),
        "418" to listOf("los_cristianos", "playa_americas", "costa_adeje"),
        "460" to listOf("icod", "santiago_teide", "tamaimo", "guia_de_isora", "costa_adeje"),
        "462" to listOf("guia_de_isora", "tamaimo", "santiago_teide", "los_gigantes"),
        "467" to listOf("costa_adeje", "playa_americas", "los_cristianos", "las_galletas"),
        "470" to listOf("el_medano", "los_abrigos", "las_galletas", "los_cristianos"),
        "473" to listOf("los_cristianos", "playa_americas", "costa_adeje", "playa_san_juan", "alcala", "guia_de_isora", "tamaimo", "los_gigantes"),
        "474" to listOf("granadilla", "vilaflor"),
        "477" to listOf("costa_adeje", "playa_san_juan", "alcala", "tamaimo", "los_gigantes"),
        "480" to listOf("los_cristianos", "arona"),
        "482" to listOf("los_cristianos", "arona", "vilaflor"),
        "711" to listOf("santa_cruz", "tfs", "los_cristianos", "playa_americas", "costa_adeje"),
        "905" to listOf("santa_cruz"),
        "908" to listOf("santa_cruz"),
        "910" to listOf("santa_cruz", "san_andres", "las_teresitas"),
        "914" to listOf("santa_cruz"),
        "920" to listOf("santa_cruz"),
        "921" to listOf("santa_cruz"),
        "934" to listOf("santa_cruz"),
        "936" to listOf("santa_cruz"),
        "945" to listOf("santa_cruz", "san_andres", "igueste"),
        "946" to listOf("santa_cruz", "san_andres", "el_bailadero", "taganana", "almaciga"),
        "947" to listOf("santa_cruz", "san_andres", "igueste", "chamorga")
    )

    fun buildFallbackStopsForLine(lineNumber: String): List<RouteDiagramStop> {
        val nodeById = nodes.associateBy { it.id }
        val key = TitsaBusLineFilter.normalizeLineKey(lineNumber)
        val nodeIds = fallbackRouteNodeIds[key].orEmpty()
        return nodeIds.mapIndexedNotNull { index, nodeId ->
            val node = nodeById[nodeId] ?: return@mapIndexedNotNull null
            RouteDiagramStop(
                stopId = node.id,
                stopCode = node.id.uppercase(),
                name = node.name,
                isTransferHub = node.isTransferHub,
                platformCode = null,
                sequence = index + 1,
                x = node.x,
                y = node.y
            )
        }
    }
}
