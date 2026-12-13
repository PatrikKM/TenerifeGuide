package cz.tenerife.guide.core.data.transport.gtfs

import java.text.Normalizer

/**
 * Accent-, punctuation-, stop-word-, and TITSA-abbreviation-insensitive text matcher.
 * Implemented without [Regex] allocations so large GTFS stop scans never allocate native ICU matchers.
 */
object TitsaTextMatcher {

    private val STOP_WORDS = setOf(
        "DE", "DEL", "LA", "LAS", "LOS", "EL", "AL", "Y"
    )

    private val ABBREVIATIONS = mapOf(
        "PTA" to "PUNTA",
        "STA" to "SANTA",
        "PTO" to "PUERTO",
        "STO" to "SANTO",
        "AEROP" to "AEROPUERTO",
        "AERO" to "AEROPUERTO",
        "INTERC" to "INTERCAMBIADOR",
        "INTERCAMB" to "INTERCAMBIADOR",
        "EST" to "ESTACION",
        "AVDA" to "AVENIDA",
        "AV" to "AVENIDA",
        "CTRA" to "CARRETERA",
        "BCO" to "BARRANCO",
        "PZA" to "PLAZA",
        "PLZA" to "PLAZA",
        "CTRO" to "CENTRO",
        "NTE" to "NORTE",
        "TFE" to "TENERIFE"
    )

    fun normalize(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val source = if (containsNonAscii(trimmed)) {
            Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        } else {
            trimmed
        }

        val sb = StringBuilder(source.length)
        var lastWasSpace = true
        for (i in 0 until source.length) {
            val ch = source[i]
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            ) {
                continue
            }
            if (Character.isLetterOrDigit(ch)) {
                sb.append(ch.uppercaseChar())
                lastWasSpace = false
            } else if (!lastWasSpace) {
                sb.append(' ')
                lastWasSpace = true
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    fun expandTokens(input: String): List<String> {
        val norm = normalize(input)
        if (norm.isEmpty()) return emptyList()

        val rawTokens = norm.split(' ')
        return List(rawTokens.size) { index ->
            val token = rawTokens[index]
            when {
                token == "S" && index < rawTokens.lastIndex -> "SAN"
                else -> ABBREVIATIONS[token] ?: token
            }
        }
    }

    fun significantTokens(input: String): List<String> {
        val expanded = expandTokens(input)
        if (expanded.isEmpty()) return emptyList()
        val nonStopWords = expanded.filterNot { it in STOP_WORDS }
        return nonStopWords.ifEmpty { expanded }
    }

    fun expandedString(input: String): String = expandTokens(input).joinToString(" ")

    fun matches(candidateText: String, query: String): Boolean {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return true

        val expandedCandidate = expandedString(candidateText)
        if (expandedCandidate.isEmpty()) return false

        val expandedQuery = expandedString(cleanQuery)
        if (expandedQuery.isNotEmpty() && expandedCandidate.contains(expandedQuery)) {
            return true
        }

        val candidateTokens = significantTokens(candidateText)
        val queryTokens = significantTokens(cleanQuery)
        if (queryTokens.isEmpty()) return true

        return queryTokens.all { qToken ->
            candidateTokens.any { cToken -> cToken.contains(qToken) }
        }
    }

    /**
     * Fast matching against precomputed candidate fields for instant in-memory filtering.
     */
    fun matchesPrecomputed(
        expandedCandidate: String,
        candidateSignificantTokens: List<String>,
        expandedQuery: String,
        querySignificantTokens: List<String>
    ): Boolean {
        if (expandedQuery.isEmpty()) return true
        if (expandedCandidate.isEmpty()) return false
        if (expandedCandidate.contains(expandedQuery)) return true
        if (querySignificantTokens.isEmpty()) return true
        return querySignificantTokens.all { qToken ->
            candidateSignificantTokens.any { cToken -> cToken.contains(qToken) }
        }
    }

    private fun containsNonAscii(value: String): Boolean {
        for (i in 0 until value.length) {
            if (value[i].code > 127) return true
        }
        return false
    }
}
