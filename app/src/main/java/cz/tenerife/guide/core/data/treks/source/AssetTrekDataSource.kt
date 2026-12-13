package cz.tenerife.guide.core.data.treks.source

import android.content.Context
import cz.tenerife.guide.core.data.treks.dto.TrekCatalogDto
import cz.tenerife.guide.core.data.treks.mapper.toDomain
import cz.tenerife.guide.core.di.IoDispatcher
import cz.tenerife.guide.core.model.treks.Trek
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and caches the offline trek catalog from `assets/treks_tenerife.json`.
 */
@Singleton
class AssetTrekDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val json: Json,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val cacheMutex = Mutex()
    private var cachedTreks: List<Trek>? = null

    suspend fun loadTreks(forceReload: Boolean = false): List<Trek> = cacheMutex.withLock {
        if (!forceReload) {
            cachedTreks?.let { return@withLock it }
        }

        val parsed = withContext(ioDispatcher) {
            val rawJson = context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
            val catalog = json.decodeFromString<TrekCatalogDto>(rawJson)
            require(catalog.schemaVersion >= MINIMUM_SUPPORTED_SCHEMA_VERSION) {
                "Unsupported trek catalog schemaVersion: ${catalog.schemaVersion}"
            }
            catalog.treks.map { it.toDomain() }
        }

        cachedTreks = parsed
        parsed
    }

    companion object {
        const val ASSET_FILE_NAME = "treks_tenerife.json"
        const val MINIMUM_SUPPORTED_SCHEMA_VERSION = 1
    }
}
