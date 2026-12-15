package cz.tenerife.guide.core.data.treks.source

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import cz.tenerife.guide.core.data.treks.dto.TrekDto
import cz.tenerife.guide.core.data.treks.gpx.GpxParser
import cz.tenerife.guide.core.data.treks.mapper.toDomain
import cz.tenerife.guide.core.data.treks.mapper.toDto
import cz.tenerife.guide.core.di.IoDispatcher
import cz.tenerife.guide.core.model.treks.Trek
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline internal-storage persistence for user-imported GPX trails and metadata.
 */
@Singleton
class CustomTrekDataSource internal constructor(
    private val storageDir: File,
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(
        storageDir = File(context.filesDir, CUSTOM_STORAGE_DIR),
        json = json,
        ioDispatcher = ioDispatcher
    )

    private val indexFile: File
        get() = File(storageDir, CUSTOM_INDEX_FILE)

    private val gpxDir: File
        get() = File(storageDir, CUSTOM_GPX_SUBDIR)

    suspend fun loadCustomTreks(): List<Trek> = withContext(ioDispatcher) {
        if (!indexFile.exists()) return@withContext emptyList()
        runCatching {
            val raw = indexFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@runCatching emptyList()
            json.decodeFromString<List<TrekDto>>(raw)
                .map { it.toDomain().copy(isUserCustom = true) }
        }.getOrDefault(emptyList())
    }

    suspend fun saveCustomTrek(trek: Trek, gpxXmlContent: String): Trek = withContext(ioDispatcher) {
        storageDir.mkdirs()
        gpxDir.mkdirs()

        val safeId = trek.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "custom" }
        val gpxFileName = "$safeId.gpx"
        val gpxTargetFile = File(gpxDir, gpxFileName)
        writeAtomicUtf8(gpxTargetFile, gpxXmlContent)

        val storedTrek = trek.copy(
            gpxFile = "$CUSTOM_GPX_SUBDIR/$gpxFileName",
            isUserCustom = true
        )

        val currentDtos = loadExistingDtos().filterNot { it.id == storedTrek.id }
        val updatedDtos = listOf(storedTrek.toDto()) + currentDtos
        writeAtomicUtf8(indexFile, json.encodeToString(updatedDtos))
        storedTrek
    }

    suspend fun deleteCustomTrek(trekId: String): Boolean = withContext(ioDispatcher) {
        val currentDtos = loadExistingDtos()
        val removed = currentDtos.firstOrNull { it.id == trekId } ?: return@withContext false
        val remaining = currentDtos.filterNot { it.id == trekId }

        removed.gpxFile?.let { relPath ->
            val fileName = File(relPath).name
            val candidate = File(gpxDir, fileName)
            val baseCanonical = gpxDir.canonicalFile
            val targetCanonical = candidate.canonicalFile
            if (targetCanonical.parentFile == baseCanonical && targetCanonical.exists()) {
                targetCanonical.delete()
            }
        }

        storageDir.mkdirs()
        writeAtomicUtf8(indexFile, json.encodeToString(remaining))
        true
    }

    private fun loadExistingDtos(): List<TrekDto> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val raw = indexFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<TrekDto>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun writeAtomicUtf8(target: File, content: String) {
        val parent = target.parentFile ?: error("Missing parent directory for ${target.path}")
        parent.mkdirs()
        val tempFile = File(parent, "${target.name}.tmp")
        tempFile.writeText(content, Charsets.UTF_8)
        if (!tempFile.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val CUSTOM_STORAGE_DIR = "custom_treks"
        private const val CUSTOM_GPX_SUBDIR = "gpx"
        private const val CUSTOM_INDEX_FILE = "custom_treks.json"

        /**
         * Safely reads a GPX document from an Android [Uri] within the 15 MB size limit.
         */
        fun readGpxFromUri(
            contentResolver: ContentResolver,
            uri: Uri
        ): Result<Pair<String, String>> = runCatching {
            val displayName = resolveDisplayName(contentResolver, uri) ?: "route.gpx"
            val stream = contentResolver.openInputStream(uri)
                ?: error("Cannot open selected GPX file.")
            val bytes = stream.use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                val out = ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    require(total <= GpxParser.MAX_GPX_BYTES) {
                        "GPX file exceeds the 15 MB size limit."
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            displayName to bytes.toString(Charsets.UTF_8)
        }

        private fun resolveDisplayName(contentResolver: ContentResolver, uri: Uri): String? =
            runCatching {
                contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
            }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
