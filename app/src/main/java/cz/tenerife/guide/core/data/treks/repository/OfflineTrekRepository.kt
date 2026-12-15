package cz.tenerife.guide.core.data.treks.repository

import cz.tenerife.guide.core.data.treks.source.AssetTrekDataSource
import cz.tenerife.guide.core.data.treks.source.CustomTrekDataSource
import cz.tenerife.guide.core.model.treks.NewCustomTrekInput
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek
import cz.tenerife.guide.core.model.treks.TrekRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first [TrekRepository] combining bundled JSON catalog trails and user-added GPX trails.
 */
@Singleton
class OfflineTrekRepository @Inject constructor(
    private val assetTrekDataSource: AssetTrekDataSource,
    private val customTrekDataSource: CustomTrekDataSource
) : TrekRepository {

    private val loadMutex = Mutex()
    private val cachedTreks = MutableStateFlow<List<Trek>?>(null)

    override fun observeTreks(): Flow<List<Trek>> = flow {
        val current = cachedTreks.value ?: loadMutex.withLock {
            cachedTreks.value ?: loadMergedTreks(forceAssetReload = false).also {
                cachedTreks.value = it
            }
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
        loadMutex.withLock {
            cachedTreks.value = loadMergedTreks(forceAssetReload = true)
        }
    }

    override suspend fun addCustomTrek(input: NewCustomTrekInput): Result<Trek> = runCatching {
        val trimmedName = input.name.trim()
        require(trimmedName.isNotEmpty()) { "Trail name cannot be blank." }
        val trimmedDesc = input.description.trim()
        val resolvedDescCs = trimmedDesc.ifBlank {
            "Vlastní turistická trasa importovaná ze souboru GPX."
        }
        val resolvedDescEn = trimmedDesc.ifBlank {
            "Custom hiking trail imported from a GPX file."
        }
        val startCs = input.startPointName.trim().ifBlank { "Start: $trimmedName" }
        val startEn = input.startPointName.trim().ifBlank { "Start: $trimmedName" }
        val endCs = input.endPointName.trim().ifBlank {
            if (input.routeType == RouteType.LOOP) startCs else "Cíl: $trimmedName"
        }
        val endEn = input.endPointName.trim().ifBlank {
            if (input.routeType == RouteType.LOOP) startEn else "Finish: $trimmedName"
        }

        val cleanedLines = input.titsaBusLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val notesRaw = input.titsaAccessNotes.trim()
        val notesCs = notesRaw.ifBlank {
            if (cleanedLines.isNotEmpty()) {
                "Přístup autobusy TITSA: linky ${cleanedLines.joinToString(", ")}."
            } else {
                "Vlastní GPX trasa bez přiřazených linek TITSA."
            }
        }
        val notesEn = notesRaw.ifBlank {
            if (cleanedLines.isNotEmpty()) {
                "TITSA bus access: lines ${cleanedLines.joinToString(", ")}."
            } else {
                "Custom GPX trail without assigned TITSA bus lines."
            }
        }

        val newTrek = Trek(
            id = "custom-${UUID.randomUUID().toString().take(8)}",
            name = trimmedName,
            nameEn = trimmedName,
            trailCode = "GPX",
            region = input.region,
            routeType = input.routeType,
            distanceKm = input.parsedGpx.distanceKm,
            elevationGainM = input.parsedGpx.elevationGainM,
            estimatedDurationMinutes = input.parsedGpx.estimatedDurationMinutes,
            difficulty = input.difficulty,
            startPointName = startCs,
            startPointNameEn = startEn,
            endPointName = endCs,
            endPointNameEn = endEn,
            titsaBusLines = cleanedLines,
            titsaAccessible = cleanedLines.isNotEmpty(),
            titsaAccessNotes = notesCs,
            titsaAccessNotesEn = notesEn,
            description = resolvedDescCs,
            descriptionEn = resolvedDescEn,
            fieldWarnings = emptyList(),
            fieldWarningsEn = emptyList(),
            permitFree = true,
            permitNote = null,
            permitNoteEn = null,
            coordinates = input.parsedGpx.coordinates,
            gpxSource = "GPX",
            gpxFile = null,
            isUserCustom = true
        )

        val savedTrek = customTrekDataSource.saveCustomTrek(newTrek, input.gpxXmlContent)
        loadMutex.withLock {
            val base = cachedTreks.value ?: loadMergedTreks(forceAssetReload = false)
            cachedTreks.value = listOf(savedTrek) + base.filterNot { it.id == savedTrek.id }
        }
        savedTrek
    }

    override suspend fun deleteCustomTrek(trekId: String): Result<Unit> = runCatching {
        val deleted = customTrekDataSource.deleteCustomTrek(trekId)
        require(deleted) { "Custom trek not found: $trekId" }
        loadMutex.withLock {
            val current = cachedTreks.value
            if (current != null) {
                cachedTreks.value = current.filterNot { it.id == trekId }
            } else {
                cachedTreks.value = loadMergedTreks(forceAssetReload = false)
            }
        }
    }

    private suspend fun loadMergedTreks(forceAssetReload: Boolean): List<Trek> {
        val customTreks = customTrekDataSource.loadCustomTreks()
        val assetTreks = assetTrekDataSource.loadTreks(forceReload = forceAssetReload)
        return customTreks + assetTreks
    }
}
