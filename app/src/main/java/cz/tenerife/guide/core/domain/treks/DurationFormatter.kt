package cz.tenerife.guide.core.domain.treks

/**
 * Formats duration in minutes into concise Czech time labels (e.g. "3 h 15 min").
 */
object DurationFormatter {
    fun format(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0 min"
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "$minutes min"
            minutes == 0 -> "$hours h"
            else -> "$hours h $minutes min"
        }
    }
}
