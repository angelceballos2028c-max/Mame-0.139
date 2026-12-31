package com.example.core

import com.example.BuildConfig
import java.nio.ByteBuffer

/**
 * Direct JNI bridge to libafbn_mame.so (app/src/main/cpp/mame_jni.cpp).
 *
 * When MAME 0.139 source code and Android NDK/CMake are absent during build,
 * [isNativeLibraryLoaded] returns false and every call fails cleanly with
 * [STATUS_ERR_CORE_SOURCE_MISSING] instead of simulating execution.
 */
object MameJNI {
    const val STATUS_OK = 0
    const val STATUS_ERR_CORE_SOURCE_MISSING = -1001
    const val STATUS_ERR_NOT_INITIALIZED = -1002
    const val STATUS_ERR_INVALID_STATE = -1003
    const val STATUS_ERR_ROM_OPEN_FAILED = -1004
    const val STATUS_ERR_MISSING_BIOS = -1005
    const val STATUS_ERR_ROM_INCOMPLETE = -1006
    const val STATUS_ERR_DRIVER_NOT_FOUND = -1007
    const val STATUS_ERR_SAVE_STATE_UNSUPPORTED = -1008
    const val STATUS_ERR_RUNTIME_FAILURE = -1009
    const val STATUS_ERR_CORE_NOT_LINKED = -1010

    val isNativeLibraryLoaded: Boolean
    val isCoreFunctional: Boolean
    val loadedAbi: String
    val loadFailureReason: String?

    init {
        var loaded = false
        var functional = false
        var abi = "no-compilado"
        var failure: String? = null
        if (BuildConfig.MAME_CORE_COMPILED) {
            try {
                System.loadLibrary("afbn_mame")
                loaded = true
                functional = runCatching { nativeIsCoreFunctional() }.getOrDefault(false)
                abi = runCatching { nativeGetAbi() }.getOrDefault("desconocida")
                if (!functional) {
                    failure = "libafbn_mame.so ($abi) cargó en modo diagnóstico, pero los archivos .a reales de MAME 0.139 (libemu.a + drivers) no están enlazados."
                }
            } catch (e: UnsatisfiedLinkError) {
                failure = e.message ?: "No se pudo cargar libafbn_mame.so"
            }
        } else {
            failure = buildString {
                if (!BuildConfig.MAME_SOURCE_PRESENT) {
                    append("Falta el código fuente oficial de MAME 0.139 (app/src/main/cpp/mame0139/). ")
                }
                if (!BuildConfig.NDK_PRESENT) {
                    append("Android NDK no está instalado en este entorno. ")
                }
                if (!BuildConfig.CMAKE_PRESENT) {
                    append("CMake no está instalado en este entorno.")
                }
            }.trim()
        }
        isNativeLibraryLoaded = loaded
        isCoreFunctional = loaded && functional
        loadedAbi = abi
        loadFailureReason = failure
    }

    external fun nativeIsCoreFunctional(): Boolean

    external fun nativeGetAbi(): String

    external fun nativeInit(
        sampleRate: Int,
        channels: Int,
        performanceMode: Int,
        romDir: String,
        nvramDir: String,
        stateDir: String,
    ): Int

    external fun nativeRegisterAuxRomFd(driverName: String, safFd: Int): Int

    external fun nativeLoadRom(driverName: String, zipPath: String, safFd: Int): Int

    external fun nativeVerifyRomSet(driverName: String, zipPath: String): String

    external fun nativeRunFrame(): Int

    external fun nativePause(): Int

    external fun nativeResume(): Int

    external fun nativeReset(): Int

    external fun nativeShutdown()

    external fun nativeSetInputState(playerIndex: Int, bitmask: Int)

    external fun nativeCopyVideoFrame(directRgbaBuffer: ByteBuffer, outMeta: IntArray): Boolean

    external fun nativePullAudioSamples(outPcm: ShortArray, maxFrames: Int): Int

    external fun nativeSaveState(slot: Int, targetPath: String): Int

    external fun nativeLoadState(slot: Int, sourcePath: String): Int

    external fun nativeGetLastError(): String

    external fun nativeGetCoreInfo(): String

    fun safeInit(
        sampleRate: Int,
        channels: Int,
        performanceMode: Int,
        romDir: String,
        nvramDir: String,
        stateDir: String,
    ): Int = when {
        !isNativeLibraryLoaded -> STATUS_ERR_CORE_SOURCE_MISSING
        else -> nativeInit(sampleRate, channels, performanceMode, romDir, nvramDir, stateDir)
    }

    fun safeRegisterAuxRomFd(driverName: String, safFd: Int): Int =
        if (isNativeLibraryLoaded) nativeRegisterAuxRomFd(driverName, safFd)
        else STATUS_ERR_CORE_SOURCE_MISSING

    fun safeLoadRom(driverName: String, zipPath: String, safFd: Int): Int = when {
        !isNativeLibraryLoaded -> STATUS_ERR_CORE_SOURCE_MISSING
        !isCoreFunctional -> STATUS_ERR_CORE_NOT_LINKED
        else -> nativeLoadRom(driverName, zipPath, safFd)
    }

    fun safeVerifyRomSet(driverName: String, zipPath: String): String =
        if (isNativeLibraryLoaded) nativeVerifyRomSet(driverName, zipPath)
        else "CORE_MISSING: ${loadFailureReason ?: "MAME 0.139 no compilado"}"

    fun safeRunFrame(): Int = when {
        !isNativeLibraryLoaded -> STATUS_ERR_CORE_SOURCE_MISSING
        !isCoreFunctional -> STATUS_ERR_CORE_NOT_LINKED
        else -> nativeRunFrame()
    }

    fun safePause(): Int =
        if (isNativeLibraryLoaded) nativePause() else STATUS_ERR_CORE_SOURCE_MISSING

    fun safeResume(): Int =
        if (isNativeLibraryLoaded) nativeResume() else STATUS_ERR_CORE_SOURCE_MISSING

    fun safeReset(): Int = when {
        !isNativeLibraryLoaded -> STATUS_ERR_CORE_SOURCE_MISSING
        !isCoreFunctional -> STATUS_ERR_CORE_NOT_LINKED
        else -> nativeReset()
    }

    fun safeShutdown() {
        if (isNativeLibraryLoaded) nativeShutdown()
    }

    fun safeSetInputState(playerIndex: Int, bitmask: Int) {
        if (isNativeLibraryLoaded) nativeSetInputState(playerIndex, bitmask)
    }

    fun safeCopyVideoFrame(buffer: ByteBuffer, outMeta: IntArray): Boolean =
        if (isCoreFunctional) nativeCopyVideoFrame(buffer, outMeta) else false

    fun safePullAudioSamples(outPcm: ShortArray, maxFrames: Int): Int =
        if (isCoreFunctional) nativePullAudioSamples(outPcm, maxFrames) else 0

    fun safeSaveState(slot: Int, targetPath: String): Int =
        if (isCoreFunctional) nativeSaveState(slot, targetPath)
        else STATUS_ERR_SAVE_STATE_UNSUPPORTED

    fun safeLoadState(slot: Int, sourcePath: String): Int =
        if (isCoreFunctional) nativeLoadState(slot, sourcePath)
        else STATUS_ERR_SAVE_STATE_UNSUPPORTED

    fun safeGetCoreInfo(): String =
        if (isNativeLibraryLoaded) nativeGetCoreInfo()
        else "MAME 0.139 (pendiente de código fuente y compilación NDK)"
}
