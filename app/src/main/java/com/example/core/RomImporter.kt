package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.ArcadeRepository
import com.example.data.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ImportSummary(
    val importedCount: Int = 0,
    val duplicateCount: Int = 0,
    val invalidCount: Int = 0,
    val missingBiosCount: Int = 0,
    val messages: List<String> = emptyList(),
)

/**
 * Storage Access Framework (SAF) ROM importer.
 * Preserves original ZIP/CHD files untouched without unnecessary decompression.
 * Never requests broad storage permissions.
 */
class RomImporter(
    private val context: Context,
    private val repository: ArcadeRepository,
    private val scanner: RomScanner,
) {
    suspend fun importFiles(uris: List<Uri>): ImportSummary = withContext(Dispatchers.IO) {
        var imported = 0
        var duplicates = 0
        var invalid = 0
        var missingBios = 0
        val notes = mutableListOf<String>()

        val knownRomSets = repository.getAllRomSetNames().toMutableSet()
        // Pre-add basenames from this batch so importing neogeo.zip + mslug.zip together detects BIOS cleanly
        val resolvedDocs = uris.mapNotNull { uri ->
            takePersistableReadPermission(uri)
            val meta = queryDisplayNameAndSize(uri) ?: return@mapNotNull null
            Triple(uri, meta.first, meta.second)
        }
        resolvedDocs.forEach { (_, name, _) ->
            val setName = name.substringBeforeLast('.').lowercase().replace(Regex("[^a-z0-9_]"), "")
            if (setName.isNotEmpty()) knownRomSets.add(setName)
        }

        for ((uri, fileName, fileSize) in resolvedDocs) {
            val scanned = scanner.scanDocument(uri, fileName, fileSize, knownRomSets)
            val dupCount = if (scanned.compatibilityStatus != RomCompatibility.INVALID_ARCHIVE) {
                repository.countDuplicates(scanned.contentHash, scanned.uriString)
            } else {
                0
            }
            val isDup = dupCount > 0
            val existingByUri = repository.getGameByUri(scanned.uriString)
            val entity = if (existingByUri != null) {
                scanned.copy(
                    id = existingByUri.id,
                    isFavorite = existingByUri.isFavorite,
                    coverUri = existingByUri.coverUri,
                    lastPlayedAt = existingByUri.lastPlayedAt,
                    playCount = existingByUri.playCount,
                    isDuplicate = isDup,
                )
            } else {
                scanned.copy(isDuplicate = isDup)
            }

            repository.upsertGame(entity)
            imported++
            if (isDup) {
                duplicates++
                notes.add("Duplicado detectado: $fileName")
            }
            if (entity.compatibilityStatus == RomCompatibility.INVALID_ARCHIVE) invalid++
            if (entity.compatibilityStatus == RomCompatibility.MISSING_BIOS) missingBios++
        }

        ImportSummary(
            importedCount = imported,
            duplicateCount = duplicates,
            invalidCount = invalid,
            missingBiosCount = missingBios,
            messages = notes,
        )
    }

    suspend fun importFolder(treeUri: Uri): ImportSummary = withContext(Dispatchers.IO) {
        takePersistableReadPermission(treeUri)
        val childUris = mutableListOf<Uri>()
        collectDocumentsRecursive(treeUri, DocumentsContract.getTreeDocumentId(treeUri), childUris, depth = 0)
        importFiles(childUris)
    }

    suspend fun rescanAll(games: List<GameEntity>): ImportSummary = withContext(Dispatchers.IO) {
        var updated = 0
        var invalid = 0
        var missingBios = 0
        var duplicates = 0
        val allNames = games.map { it.romSetName }.toSet()

        for (game in games) {
            val uri = Uri.parse(game.uriString)
            val info = queryDisplayNameAndSize(uri)
            val scanned = scanner.scanDocument(
                uri = uri,
                fileName = info?.first ?: game.fileName,
                fileSizeBytes = info?.second ?: game.fileSizeBytes,
                existingRomSets = allNames,
            )
            val isDup = scanned.compatibilityStatus != RomCompatibility.INVALID_ARCHIVE &&
                repository.countDuplicates(scanned.contentHash, scanned.uriString) > 0
            val merged = scanned.copy(
                id = game.id,
                isFavorite = game.isFavorite,
                coverUri = game.coverUri,
                lastPlayedAt = game.lastPlayedAt,
                playCount = game.playCount,
                isDuplicate = isDup,
                controlProfile = game.controlProfile,
            )
            repository.updateGame(merged)
            updated++
            if (isDup) duplicates++
            if (merged.compatibilityStatus == RomCompatibility.INVALID_ARCHIVE) invalid++
            if (merged.compatibilityStatus == RomCompatibility.MISSING_BIOS) missingBios++
        }
        ImportSummary(
            importedCount = updated,
            duplicateCount = duplicates,
            invalidCount = invalid,
            missingBiosCount = missingBios,
        )
    }

    private fun collectDocumentsRecursive(
        treeUri: Uri,
        parentDocId: String,
        out: MutableList<Uri>,
        depth: Int,
    ) {
        if (depth > 3 || out.size >= 500) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    collectDocumentsRecursive(treeUri, docId, out, depth + 1)
                } else {
                    val lower = name.lowercase()
                    if (lower.endsWith(".zip") || lower.endsWith(".chd")) {
                        out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    }
                }
            }
        }
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long>? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "rom.zip" else "rom.zip"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    name to size
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun takePersistableReadPermission(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Some SAF providers only grant temporary permissions; handled gracefully.
        }
    }
}
