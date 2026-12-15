package cz.tenerife.guide.core.model.treks

import cz.tenerife.guide.core.data.treks.gpx.ParsedGpxTrack
import kotlinx.coroutines.flow.Flow

/**
 * Input payload used to create and persist a user-imported custom GPX trek.
 */
data class NewCustomTrekInput(
    val name: String,
    val description: String,
    val startPointName: String,
    val endPointName: String,
    val region: TrekRegion,
    val routeType: RouteType,
    val difficulty: TrekDifficulty,
    val titsaBusLines: List<String> = emptyList(),
    val titsaAccessNotes: String = "",
    val gpxXmlContent: String,
    val parsedGpx: ParsedGpxTrack
)

/**
 * Single source of truth for offline Tenerife trek data.
 */
interface TrekRepository {
    fun observeTreks(): Flow<List<Trek>>
    fun observeTrekById(trekId: String): Flow<Trek?>
    suspend fun refresh(): Result<Unit>
    suspend fun addCustomTrek(input: NewCustomTrekInput): Result<Trek>
    suspend fun deleteCustomTrek(trekId: String): Result<Unit>
}
