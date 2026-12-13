package cz.tenerife.guide.core.model.treks

import kotlinx.coroutines.flow.Flow

/**
 * Contract for reading the offline trek catalog.
 */
interface TrekRepository {
    fun observeTreks(): Flow<List<Trek>>
    fun observeTrekById(trekId: String): Flow<Trek?>
    suspend fun refresh(): Result<Unit>
}
