package com.example.core

import android.content.Context
import com.example.data.ArcadeRepository
import com.example.data.GameEntity
import com.example.data.SaveStateEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

data class SaveStateResult(
    val success: Boolean,
    val message: String,
)

/**
 * Manages authentic per-game save-state slots (.sta + optional .png thumbnail).
 * Never creates fake save files when MAME 0.139 is absent or a driver lacks save support.
 */
class SaveStateManager(
    private val context: Context,
    private val repository: ArcadeRepository,
    private val mameCore: MameCore,
) {
    private val statesRoot: File
        get() = File(context.filesDir, "mame/sta").apply { mkdirs() }

    fun observeSlots(gameId: Long): Flow<List<SaveStateEntity>> =
        repository.observeSaveStates(gameId)

    fun getSlotFile(game: GameEntity, slot: Int): File {
        val dir = File(statesRoot, game.romSetName).apply { mkdirs() }
        return File(dir, "slot_${slot}.sta")
    }

    fun getThumbnailFile(game: GameEntity, slot: Int): File {
        val dir = File(statesRoot, game.romSetName).apply { mkdirs() }
        return File(dir, "slot_${slot}.png")
    }

    suspend fun saveToSlot(game: GameEntity, slot: Int): SaveStateResult {
        if (!mameCore.isCoreExecutable) {
            return SaveStateResult(
                success = false,
                message = "Guardado no disponible: falta el núcleo nativo MAME 0.139 compilado. No se creó ningún archivo falso.",
            )
        }
        if (!game.supportsSaveState) {
            return SaveStateResult(
                success = false,
                message = "El controlador de ${game.displayTitle} aún no confirma compatibilidad GAME_SUPPORTS_SAVE.",
            )
        }

        val target = getSlotFile(game, slot)
        val result = mameCore.saveState(slot, target)
        return if (result == MameJNI.STATUS_OK && target.exists()) {
            val thumb = getThumbnailFile(game, slot)
            repository.upsertSaveState(
                SaveStateEntity(
                    gameId = game.id,
                    romSetName = game.romSetName,
                    slot = slot,
                    stateFilePath = target.absolutePath,
                    thumbnailPath = if (thumb.exists()) thumb.absolutePath else null,
                    savedAt = System.currentTimeMillis(),
                    fileSizeBytes = target.length(),
                ),
            )
            SaveStateResult(true, "Estado guardado en la ranura $slot.")
        } else {
            SaveStateResult(false, mameCore.statusToSpanishMessage(result))
        }
    }

    suspend fun loadFromSlot(game: GameEntity, slot: Int): SaveStateResult {
        if (!mameCore.isCoreExecutable) {
            return SaveStateResult(
                success = false,
                message = "Carga no disponible: el motor MAME 0.139 no está compilado en este APK.",
            )
        }
        val source = getSlotFile(game, slot)
        if (!source.exists()) {
            return SaveStateResult(false, "La ranura $slot está vacía.")
        }
        val result = mameCore.loadState(slot, source)
        return if (result == MameJNI.STATUS_OK) {
            SaveStateResult(true, "Estado cargado desde la ranura $slot.")
        } else {
            SaveStateResult(false, mameCore.statusToSpanishMessage(result))
        }
    }

    suspend fun deleteSlot(game: GameEntity, slot: Int) {
        getSlotFile(game, slot).delete()
        getThumbnailFile(game, slot).delete()
        repository.deleteSaveState(game.id, slot)
    }
}
