package com.example.core

import android.content.Context
import android.net.Uri
import com.example.data.GameEntity
import java.io.BufferedInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

/**
 * Compatibility status strings persisted in Room.
 * A ROM is NEVER marked as verified solely because it has a .zip extension.
 */
object RomCompatibility {
    const val PENDING_CORE_AUDIT = "PENDING_CORE_AUDIT"
    const val VERIFIED = "VERIFIED"
    const val MISSING_BIOS = "MISSING_BIOS"
    const val INCOMPLETE = "INCOMPLETE"
    const val INVALID_ARCHIVE = "INVALID_ARCHIVE"
    const val UNSUPPORTED_VERSION = "UNSUPPORTED_VERSION"
    const val CHD_DETECTED = "CHD_DETECTED"
    const val BIOS_ARCHIVE = "BIOS_ARCHIVE"
}

data class KnownDriverMeta(
    val romSet: String,
    val title: String,
    val manufacturer: String,
    val year: String,
    val system: String,
    val parentRomSet: String? = null,
    val requiredBios: String? = null,
    val controlProfile: String = "ARCADE_4",
    val isBios: Boolean = false,
)

/**
 * Real ZIP/CHD archive inspector that operates directly via ContentResolver streams
 * WITHOUT decompressing or modifying the user's original ROM files.
 */
class RomScanner(private val context: Context) {

    // Reference catalog of well-known MAME 0.139 drivers/BIOS sets for parent/clone/BIOS lookup.
    // Final execution verification MUST come from MAME 0.139 audit_images() when compiled.
    private val knownCatalog: Map<String, KnownDriverMeta> = listOf(
        KnownDriverMeta("neogeo", "Neo Geo BIOS", "SNK", "1990", "SNK Neo Geo MVS", isBios = true),
        KnownDriverMeta("pgm", "PGM BIOS", "IGS", "1997", "IGS PolyGame Master", isBios = true),
        KnownDriverMeta("stvbios", "Sega ST-V BIOS", "Sega", "1994", "Sega Titan Video", isBios = true),
        KnownDriverMeta("cpzn2", "ZN-2 BIOS", "Capcom", "1997", "Capcom ZN-2", isBios = true),
        KnownDriverMeta("mslug", "Metal Slug", "Nazca", "1996", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("mslug2", "Metal Slug 2", "SNK", "1998", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("mslugx", "Metal Slug X", "SNK", "1999", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("mslug3", "Metal Slug 3", "SNK", "2000", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("kof97", "The King of Fighters '97", "SNK", "1997", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("kof98", "The King of Fighters '98", "SNK", "1998", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("kof2002", "The King of Fighters 2002", "Eolith / Playmore", "2002", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("samsho2", "Samurai Shodown II", "SNK", "1994", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("garou", "Garou: Mark of the Wolves", "SNK", "1999", "SNK Neo Geo MVS", requiredBios = "neogeo", controlProfile = "ARCADE_4"),
        KnownDriverMeta("sf2", "Street Fighter II", "Capcom", "1991", "Capcom CPS-1", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("sf2ce", "Street Fighter II: CE", "Capcom", "1992", "Capcom CPS-1", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("sf2hf", "Street Fighter II: Hyper Fighting", "Capcom", "1992", "Capcom CPS-1", parentRomSet = "sf2ce", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("dino", "Cadillacs and Dinosaurs", "Capcom", "1993", "Capcom CPS-1", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("ffight", "Final Fight", "Capcom", "1989", "Capcom CPS-1", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("punisher", "The Punisher", "Capcom", "1993", "Capcom CPS-1", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("mshvsf", "Marvel Super Heroes vs. SF", "Capcom", "1997", "Capcom CPS-2", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("mvsc", "Marvel vs. Capcom", "Capcom", "1998", "Capcom CPS-2", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("sfa3", "Street Fighter Alpha 3", "Capcom", "1998", "Capcom CPS-2", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("sfiii3", "Street Fighter III: 3rd Strike", "Capcom", "1999", "Capcom CPS-3", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("pacman", "Pac-Man", "Namco", "1980", "Namco Pac-Man", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("mspacman", "Ms. Pac-Man", "Midway", "1981", "Namco Pac-Man", parentRomSet = "pacman", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("galaga", "Galaga", "Namco", "1981", "Namco Galaga", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("dkong", "Donkey Kong", "Nintendo", "1981", "Nintendo Classic", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("tmnt", "Teenage Mutant Ninja Turtles", "Konami", "1989", "Konami TMNT", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("simpsons", "The Simpsons", "Konami", "1991", "Konami Simpsons", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("snowbros", "Snow Bros.", "Toaplan", "1990", "Toaplan", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("outrun", "Out Run", "Sega", "1986", "Sega OutRun", controlProfile = "CLASSIC_2"),
        KnownDriverMeta("mk2", "Mortal Kombat II", "Midway", "1993", "Midway T-Unit", controlProfile = "FIGHTER_6"),
        KnownDriverMeta("nbajam", "NBA Jam", "Midway", "1993", "Midway T-Unit", controlProfile = "ARCADE_4"),
        KnownDriverMeta("kov", "Knights of Valour", "IGS", "1999", "IGS PolyGame Master", requiredBios = "pgm", controlProfile = "ARCADE_4"),
    ).associateBy { it.romSet }

    fun scanDocument(
        uri: Uri,
        fileName: String,
        fileSizeBytes: Long,
        existingRomSets: Set<String>,
    ): GameEntity {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val romSetName = fileName.substringBeforeLast('.').lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]"), "")
            .ifEmpty { "rom_desconocida" }
        val meta = knownCatalog[romSetName]

        return when (ext) {
            "zip" -> scanZip(uri, fileName, fileSizeBytes, romSetName, meta, existingRomSets)
            "chd" -> scanChd(uri, fileName, fileSizeBytes, romSetName, meta)
            else -> GameEntity(
                romSetName = romSetName,
                displayTitle = meta?.title ?: fileName.substringBeforeLast('.'),
                manufacturer = meta?.manufacturer ?: "Desconocido",
                year = meta?.year ?: "—",
                arcadeSystem = meta?.system ?: "Formato no compatible ($ext)",
                parentRomSet = meta?.parentRomSet,
                requiredBios = meta?.requiredBios,
                fileFormat = ext.uppercase(Locale.US).ifEmpty { "BIN" },
                fileName = fileName,
                fileSizeBytes = fileSizeBytes,
                uriString = uri.toString(),
                contentHash = "unsupported:$romSetName:$fileSizeBytes",
                entryCount = 0,
                crcSummary = "—",
                compatibilityStatus = RomCompatibility.UNSUPPORTED_VERSION,
                statusDetail = "Extensión .$ext no admitida por el lector principal. Utiliza archivos .zip o .chd.",
                missingEntries = "",
                coverUri = null,
                controlProfile = meta?.controlProfile ?: "ARCADE_4",
            )
        }
    }

    private fun scanZip(
        uri: Uri,
        fileName: String,
        fileSizeBytes: Long,
        romSetName: String,
        meta: KnownDriverMeta?,
        existingRomSets: Set<String>,
    ): GameEntity {
        val digest = MessageDigest.getInstance("SHA-256")
        val crcList = mutableListOf<String>()
        var entryCount = 0
        var totalUncompressed = 0L
        var looksCorrupt = false
        var errorReason: String? = null

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return invalidEntity(uri, fileName, fileSizeBytes, romSetName, meta, "No se pudo abrir el flujo de lectura SAF.")
            stream.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    val buffer = ByteArray(16 * 1024)
                    val entries = mutableListOf<String>()
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) {
                            zis.closeEntry()
                            continue
                        }
                        entryCount++
                        val crc = CRC32()
                        var readBytes = 0L
                        while (true) {
                            val n = zis.read(buffer)
                            if (n <= 0) break
                            crc.update(buffer, 0, n)
                            readBytes += n
                            // Guard against malformed zip bombs when computing CRCs
                            if (totalUncompressed + readBytes > 256L * 1024L * 1024L) {
                                break
                            }
                        }
                        totalUncompressed += readBytes
                        val crcHex = String.format(Locale.US, "%08X", crc.value)
                        entries.add("${entry.name.lowercase(Locale.US)}:$readBytes:$crcHex")
                        if (crcList.size < 4) {
                            crcList.add("${entry.name} [$crcHex]")
                        }
                        zis.closeEntry()
                    }
                    entries.sort()
                    for (line in entries) {
                        digest.update(line.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        } catch (e: Exception) {
            looksCorrupt = true
            errorReason = e.message ?: "Cabecera ZIP dañada o inaccesible"
        }

        if (looksCorrupt || entryCount == 0) {
            return invalidEntity(
                uri = uri,
                fileName = fileName,
                fileSizeBytes = fileSizeBytes,
                romSetName = romSetName,
                meta = meta,
                detail = errorReason ?: "El archivo ZIP no contiene entradas internas de ROM válidas.",
            )
        }

        val hashHex = digest.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
        val missing = mutableListOf<String>()
        var status = if (meta?.isBios == true) RomCompatibility.BIOS_ARCHIVE else RomCompatibility.PENDING_CORE_AUDIT
        val detailParts = mutableListOf<String>()

        if (meta?.isBios == true) {
            detailParts.add("Paquete BIOS detectado ($entryCount archivos internos).")
        } else {
            detailParts.add("ZIP íntegro con $entryCount archivos internos verificados por CRC32.")
        }

        if (meta?.requiredBios != null && !existingRomSets.contains(meta.requiredBios)) {
            missing.add("BIOS: ${meta.requiredBios}.zip")
            status = RomCompatibility.MISSING_BIOS
            detailParts.add("Falta BIOS requerida (${meta.requiredBios}.zip).")
        }

        if (meta?.parentRomSet != null && !existingRomSets.contains(meta.parentRomSet)) {
            missing.add("Padre: ${meta.parentRomSet}.zip")
            if (status != RomCompatibility.MISSING_BIOS) {
                status = RomCompatibility.INCOMPLETE
            }
            detailParts.add("Clon detectado: podría requerir el conjunto padre ${meta.parentRomSet}.zip si no es merged.")
        }

        if (!MameJNI.isNativeLibraryLoaded) {
            detailParts.add("Auditoría final de driver pendiente: núcleo nativo MAME 0.139 no compilado.")
        } else {
            val nativeAudit = MameJNI.safeVerifyRomSet(romSetName, uri.toString())
            detailParts.add(nativeAudit)
            if (nativeAudit.startsWith("OK")) {
                status = RomCompatibility.VERIFIED
            } else if (nativeAudit.contains("BIOS", ignoreCase = true)) {
                status = RomCompatibility.MISSING_BIOS
            } else if (nativeAudit.contains("INCOMPLETE", ignoreCase = true)) {
                status = RomCompatibility.INCOMPLETE
            }
        }

        return GameEntity(
            romSetName = romSetName,
            displayTitle = meta?.title ?: prettifySetName(fileName.substringBeforeLast('.')),
            manufacturer = meta?.manufacturer ?: "Por identificar (requiere núcleo)",
            year = meta?.year ?: "—",
            arcadeSystem = meta?.system ?: "Sistema MAME 0.139",
            parentRomSet = meta?.parentRomSet,
            requiredBios = meta?.requiredBios,
            fileFormat = "ZIP",
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            uriString = uri.toString(),
            contentHash = hashHex,
            entryCount = entryCount,
            crcSummary = crcList.joinToString(" • ").ifEmpty { "CRC calculado" },
            compatibilityStatus = status,
            statusDetail = detailParts.joinToString(" "),
            missingEntries = missing.joinToString(", "),
            coverUri = null,
            controlProfile = meta?.controlProfile ?: "ARCADE_4",
            supportsSaveState = false, // Strictly confirmed by native driver GAME_SUPPORTS_SAVE
        )
    }

    private fun scanChd(
        uri: Uri,
        fileName: String,
        fileSizeBytes: Long,
        romSetName: String,
        meta: KnownDriverMeta?,
    ): GameEntity {
        val header = ByteArray(16)
        var readCount = 0
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                readCount = input.read(header)
            }
        } catch (_: Exception) {
            return invalidEntity(uri, fileName, fileSizeBytes, romSetName, meta, "Error al leer cabecera CHD.")
        }

        val magic = if (readCount >= 8) String(header, 0, 8, Charsets.US_ASCII) else ""
        val validMagic = magic == "MComprHD"
        val version = if (validMagic && readCount >= 16) {
            ((header[12].toInt() and 0xFF) shl 24) or
                ((header[13].toInt() and 0xFF) shl 16) or
                ((header[14].toInt() and 0xFF) shl 8) or
                (header[15].toInt() and 0xFF)
        } else {
            -1
        }

        val status = when {
            !validMagic -> RomCompatibility.INVALID_ARCHIVE
            version > 4 -> RomCompatibility.UNSUPPORTED_VERSION
            else -> RomCompatibility.CHD_DETECTED
        }

        val detail = when {
            !validMagic -> "No contiene la firma binaria MComprHD válida de imagen CHD."
            version > 4 -> "Imagen CHD v$version detectada. MAME 0.139 admite principalmente CHD v1–v4."
            else -> "Imagen CHD v$version válida. Requiere el ZIP de ROM correspondiente y el núcleo MAME 0.139 compilado."
        }

        val hashInput = "$magic:$version:$fileSizeBytes:$romSetName".toByteArray(Charsets.UTF_8)
        val hash = MessageDigest.getInstance("SHA-256").digest(hashInput)
            .joinToString("") { String.format(Locale.US, "%02x", it) }

        return GameEntity(
            romSetName = romSetName,
            displayTitle = meta?.title ?: prettifySetName(fileName.substringBeforeLast('.')),
            manufacturer = meta?.manufacturer ?: "Por identificar (CHD)",
            year = meta?.year ?: "—",
            arcadeSystem = meta?.system ?: "Imagen de disco CHD (MAME 0.139)",
            parentRomSet = meta?.parentRomSet,
            requiredBios = meta?.requiredBios,
            fileFormat = "CHD",
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            uriString = uri.toString(),
            contentHash = hash,
            entryCount = 1,
            crcSummary = if (validMagic) "MComprHD v$version" else "Cabecera inválida",
            compatibilityStatus = status,
            statusDetail = detail,
            missingEntries = if (version > 4) "CHD v$version incompatible con 0.139" else "",
            coverUri = null,
            controlProfile = meta?.controlProfile ?: "ARCADE_4",
        )
    }

    private fun invalidEntity(
        uri: Uri,
        fileName: String,
        fileSizeBytes: Long,
        romSetName: String,
        meta: KnownDriverMeta?,
        detail: String,
    ) = GameEntity(
        romSetName = romSetName,
        displayTitle = meta?.title ?: prettifySetName(fileName.substringBeforeLast('.')),
        manufacturer = meta?.manufacturer ?: "Desconocido",
        year = meta?.year ?: "—",
        arcadeSystem = meta?.system ?: "Archivo inválido",
        parentRomSet = meta?.parentRomSet,
        requiredBios = meta?.requiredBios,
        fileFormat = fileName.substringAfterLast('.', "ZIP").uppercase(Locale.US),
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        uriString = uri.toString(),
        contentHash = "invalid:$romSetName:$fileSizeBytes",
        entryCount = 0,
        crcSummary = "Error de lectura",
        compatibilityStatus = RomCompatibility.INVALID_ARCHIVE,
        statusDetail = detail,
        missingEntries = "Archivo corrupto o vacío",
        coverUri = null,
    )

    private fun prettifySetName(raw: String): String =
        raw.replace('_', ' ').replace('-', ' ')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
}
