package com.example.core

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.GameEntity
import com.example.data.PerformanceMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicIntegerArray

/**
 * Real arcade input bitmask matching native C++ enum afbn::InputBit.
 */
object ArcadeInputBits {
    const val UP = 1 shl 0
    const val DOWN = 1 shl 1
    const val LEFT = 1 shl 2
    const val RIGHT = 1 shl 3
    const val BTN_A = 1 shl 4
    const val BTN_B = 1 shl 5
    const val BTN_C = 1 shl 6
    const val BTN_D = 1 shl 7
    const val BTN_E = 1 shl 8
    const val BTN_F = 1 shl 9
    const val START = 1 shl 10
    const val COIN = 1 shl 11
    const val SELECT = 1 shl 12
    const val SERVICE = 1 shl 13
    const val TILT = 1 shl 14
}

sealed interface EngineState {
    data object Uninitialized : EngineState
    data class CoreMissing(val reason: String) : EngineState
    data object Ready : EngineState
    data class Loading(val gameTitle: String) : EngineState
    data class Running(val game: GameEntity, val fps: Float) : EngineState
    data class Paused(val game: GameEntity) : EngineState
    data class Error(val code: Int, val message: String, val game: GameEntity? = null) : EngineState
}

enum class CoreFunctionalStatus(val label: String) {
    NOT_COMPILED("NO COMPILADO"),
    PARTIAL_LINK("ENLACE PARCIAL"),
    FUNCTIONAL("FUNCIONAL"),
}

data class CoreDiagnostics(
    val sourcePresent: Boolean = BuildConfig.MAME_SOURCE_PRESENT,
    val archivesPresent: Boolean = BuildConfig.MAME_ARCHIVES_PRESENT,
    val ndkPresent: Boolean = BuildConfig.NDK_PRESENT,
    val cmakePresent: Boolean = BuildConfig.CMAKE_PRESENT,
    val targetAbis: String = BuildConfig.MAME_TARGET_ABIS,
    val libraryLoaded: Boolean = MameJNI.isNativeLibraryLoaded,
    val coreFunctional: Boolean = MameJNI.isCoreFunctional,
    val loadedAbi: String = MameJNI.loadedAbi,
    val functionalStatus: CoreFunctionalStatus = when {
        MameJNI.isCoreFunctional -> CoreFunctionalStatus.FUNCTIONAL
        MameJNI.isNativeLibraryLoaded -> CoreFunctionalStatus.PARTIAL_LINK
        else -> CoreFunctionalStatus.NOT_COMPILED
    },
    val versionInfo: String = MameJNI.safeGetCoreInfo(),
    val failureReason: String? = MameJNI.loadFailureReason,
)

/**
 * High-level Kotlin lifecycle controller for the authentic MAME 0.139 native engine.
 * Maintains real input bitmasks for up to 4 players and cleanly reports engine errors
 * without simulating games. Core reports FUNCTIONAL ONLY when libafbn_mame.so loads
 * AND nativeIsCoreFunctional() returns true.
 */
class MameCore(private val context: Context) {
    private val _engineState = MutableStateFlow<EngineState>(EngineState.Uninitialized)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private val _activeInputs = MutableStateFlow(List(4) { 0 })
    val activeInputs: StateFlow<List<Int>> = _activeInputs.asStateFlow()

    private val inputMasks = AtomicIntegerArray(4)

    val diagnostics: CoreDiagnostics
        get() = CoreDiagnostics()

    val isCoreExecutable: Boolean
        get() = MameJNI.isCoreFunctional

    fun initialize(sampleRate: Int, channels: Int, performanceMode: PerformanceMode): Int {
        val romDir = File(context.filesDir, "mame/roms").apply { mkdirs() }
        val nvramDir = File(context.filesDir, "mame/nvram").apply { mkdirs() }
        val stateDir = File(context.filesDir, "mame/sta").apply { mkdirs() }

        val code = MameJNI.safeInit(
            sampleRate = sampleRate,
            channels = channels,
            performanceMode = performanceMode.nativeCode,
            romDir = romDir.absolutePath,
            nvramDir = nvramDir.absolutePath,
            stateDir = stateDir.absolutePath,
        )
        _engineState.value = when (code) {
            MameJNI.STATUS_OK -> {
                if (isCoreExecutable) EngineState.Ready
                else EngineState.CoreMissing("Enlace parcial: libmame0139_core.a no vinculado.")
            }
            MameJNI.STATUS_ERR_CORE_SOURCE_MISSING,
            MameJNI.STATUS_ERR_CORE_NOT_LINKED -> EngineState.CoreMissing(
                MameJNI.loadFailureReason ?: "MAME 0.139 no está compilado ni enlazado en este APK.",
            )
            else -> EngineState.Error(code, statusToSpanishMessage(code))
        }
        return code
    }

    fun loadAndStartGame(
        game: GameEntity,
        auxRomUris: Map<String, String> = emptyMap(),
    ): Int {
        clearAllInputs()
        if (!isCoreExecutable) {
            val msg = MameJNI.loadFailureReason
                ?: "El motor nativo MAME 0.139 no está integrado ni enlazado en esta compilación."
            _engineState.value = EngineState.CoreMissing(msg)
            return if (MameJNI.isNativeLibraryLoaded) {
                MameJNI.STATUS_ERR_CORE_NOT_LINKED
            } else {
                MameJNI.STATUS_ERR_CORE_SOURCE_MISSING
            }
        }

        _engineState.value = EngineState.Loading(game.displayTitle)

        // Register optional BIOS/parent ZIP SAF descriptors without extracting files
        for ((auxSetName, auxUriString) in auxRomUris) {
            val auxPfd = runCatching {
                context.contentResolver.openFileDescriptor(Uri.parse(auxUriString), "r")
            }.getOrNull()
            if (auxPfd != null) {
                MameJNI.safeRegisterAuxRomFd(auxSetName, auxPfd.detachFd())
            }
        }

        val uri = Uri.parse(game.uriString)
        val pfd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (_: SecurityException) {
            _engineState.value = EngineState.Error(
                MameJNI.STATUS_ERR_ROM_OPEN_FAILED,
                "Permiso SAF expirado. Vuelve a importar ${game.fileName}.",
                game,
            )
            return MameJNI.STATUS_ERR_ROM_OPEN_FAILED
        } catch (_: Exception) {
            _engineState.value = EngineState.Error(
                MameJNI.STATUS_ERR_ROM_OPEN_FAILED,
                "No se pudo abrir ${game.fileName} desde el almacenamiento.",
                game,
            )
            return MameJNI.STATUS_ERR_ROM_OPEN_FAILED
        } ?: run {
            _engineState.value = EngineState.Error(
                MameJNI.STATUS_ERR_ROM_OPEN_FAILED,
                "Descriptor SAF nulo para ${game.fileName}.",
                game,
            )
            return MameJNI.STATUS_ERR_ROM_OPEN_FAILED
        }

        val detachedFd = pfd.detachFd()
        val result = MameJNI.safeLoadRom(game.romSetName, game.uriString, detachedFd)
        if (result == MameJNI.STATUS_OK) {
            _engineState.value = EngineState.Running(game, 0f)
        } else {
            _engineState.value = EngineState.Error(result, statusToSpanishMessage(result), game)
        }
        return result
    }

    fun pause() {
        val current = _engineState.value
        if (current is EngineState.Running) {
            MameJNI.safePause()
            clearAllInputs()
            _engineState.value = EngineState.Paused(current.game)
        }
    }

    fun resume() {
        val current = _engineState.value
        if (current is EngineState.Paused) {
            MameJNI.safeResume()
            _engineState.value = EngineState.Running(current.game, 0f)
        }
    }

    fun reset(): Int {
        val current = _engineState.value
        if (current !is EngineState.Running && current !is EngineState.Paused) {
            return MameJNI.STATUS_ERR_INVALID_STATE
        }
        clearAllInputs()
        return MameJNI.safeReset()
    }

    fun closeGame() {
        clearAllInputs()
        MameJNI.safeShutdown()
        _engineState.value = if (isCoreExecutable) {
            EngineState.Ready
        } else {
            EngineState.CoreMissing(
                MameJNI.loadFailureReason ?: "Núcleo nativo MAME 0.139 no compilado.",
            )
        }
    }

    fun setInputBit(playerIndex: Int, bit: Int, pressed: Boolean) {
        if (playerIndex !in 0..3) return
        val prev = inputMasks.get(playerIndex)
        val next = if (pressed) prev or bit else prev and bit.inv()
        if (prev != next) {
            inputMasks.set(playerIndex, next)
            MameJNI.safeSetInputState(playerIndex, next)
            publishInputs()
        }
    }

    fun setDirectionMask(playerIndex: Int, directionMask: Int) {
        if (playerIndex !in 0..3) return
        val dirBits = ArcadeInputBits.UP or ArcadeInputBits.DOWN or
            ArcadeInputBits.LEFT or ArcadeInputBits.RIGHT
        val prev = inputMasks.get(playerIndex)
        val next = (prev and dirBits.inv()) or (directionMask and dirBits)
        if (prev != next) {
            inputMasks.set(playerIndex, next)
            MameJNI.safeSetInputState(playerIndex, next)
            publishInputs()
        }
    }

    fun clearAllInputs() {
        for (i in 0..3) {
            inputMasks.set(i, 0)
            MameJNI.safeSetInputState(i, 0)
        }
        publishInputs()
    }

    private fun publishInputs() {
        _activeInputs.value = List(4) { inputMasks.get(it) }
    }

    fun copyVideoFrame(buffer: ByteBuffer, meta: IntArray): Boolean =
        MameJNI.safeCopyVideoFrame(buffer, meta)

    fun pullAudioSamples(outPcm: ShortArray, maxFrames: Int): Int =
        MameJNI.safePullAudioSamples(outPcm, maxFrames)

    fun isSaveStateSupported(game: GameEntity?): Boolean =
        isCoreExecutable && (game?.supportsSaveState == true)

    fun saveState(slot: Int, targetFile: File): Int {
        if (!isCoreExecutable) return MameJNI.STATUS_ERR_SAVE_STATE_UNSUPPORTED
        return MameJNI.safeSaveState(slot, targetFile.absolutePath)
    }

    fun loadState(slot: Int, sourceFile: File): Int {
        if (!isCoreExecutable) return MameJNI.STATUS_ERR_SAVE_STATE_UNSUPPORTED
        if (!sourceFile.exists()) return MameJNI.STATUS_ERR_ROM_OPEN_FAILED
        return MameJNI.safeLoadState(slot, sourceFile.absolutePath)
    }

    fun statusToSpanishMessage(code: Int): String = when (code) {
        MameJNI.STATUS_OK -> "Operación completada."
        MameJNI.STATUS_ERR_CORE_SOURCE_MISSING ->
            "El código fuente real de MAME 0.139 no está compilado en este APK."
        MameJNI.STATUS_ERR_CORE_NOT_LINKED ->
            "libafbn_mame.so cargó en modo diagnóstico, pero faltan los archivos .a reales de MAME 0.139."
        MameJNI.STATUS_ERR_NOT_INITIALIZED -> "El motor MAME 0.139 no está inicializado."
        MameJNI.STATUS_ERR_INVALID_STATE -> "Estado inválido del motor para esta operación."
        MameJNI.STATUS_ERR_ROM_OPEN_FAILED -> "No se pudo abrir el archivo de ROM desde SAF."
        MameJNI.STATUS_ERR_MISSING_BIOS -> "Falta un archivo BIOS requerido por el sistema arcade."
        MameJNI.STATUS_ERR_ROM_INCOMPLETE -> "El conjunto de ROMs está incompleto o faltan archivos."
        MameJNI.STATUS_ERR_DRIVER_NOT_FOUND -> "El controlador de esta máquina no existe en MAME 0.139."
        MameJNI.STATUS_ERR_SAVE_STATE_UNSUPPORTED ->
            "Guardado de estado no disponible para este controlador o sin núcleo compilado."
        else -> "Error interno del motor ($code)."
    }
}
