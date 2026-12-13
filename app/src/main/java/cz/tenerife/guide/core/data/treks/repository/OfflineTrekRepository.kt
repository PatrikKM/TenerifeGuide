package cz.tenerife.guide.core.data.treks.repository

import cz.tenerife.guide.core.data.treks.source.AssetTrekDataSource
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first [TrekRepository] backed by bundled JSON assets.
 */
@Singleton
class OfflineTrekRepository @Inject constructor(
    private val assetTrekDataSource: AssetTrekDataSource
) : TrekRepository {

    private val cachedTreks = MutableStateFlow<List<Trek>?>(null)

    override fun observeTreks(): Flow<List<Trek>> = flow {
        val current = cachedTreks.value ?: assetTrekDataSource.loadTreks().also {
            cachedTreks.value = it
        }
        emit(current)
        cachedTreks.collect { updated ->
            if (updated != null && updated !== current) {
                emit(updated)
            }
        }
    }

    override fun observeTrekById(trekId: String): Flow<Trek?> =
        observeTreks().map { treks -> treks.firstOrNull { it.id == trekId } }

    override suspend fun refresh(): Result<Unit> = runCatching {
        cachedTreks.value = assetTrekDataSource.loadTreks(forceReload = true)
    }
}
