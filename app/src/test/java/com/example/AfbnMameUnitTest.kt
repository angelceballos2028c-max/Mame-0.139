package com.example

import com.example.core.ArcadeInputBits
import com.example.core.MameJNI
import com.example.input.compute8WayBitmask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AfbnMameUnitTest {

    @Test
    fun joystick8WayDetectsCardinalsAndDiagonals() {
        assertEquals(ArcadeInputBits.RIGHT, compute8WayBitmask(1f, 0f))
        assertEquals(ArcadeInputBits.LEFT, compute8WayBitmask(-1f, 0f))
        assertEquals(ArcadeInputBits.DOWN, compute8WayBitmask(0f, 1f))
        assertEquals(ArcadeInputBits.UP, compute8WayBitmask(0f, -1f))

        assertEquals(
            ArcadeInputBits.UP or ArcadeInputBits.RIGHT,
            compute8WayBitmask(0.7f, -0.7f),
        )
        assertEquals(
            ArcadeInputBits.UP or ArcadeInputBits.LEFT,
            compute8WayBitmask(-0.7f, -0.7f),
        )
        assertEquals(
            ArcadeInputBits.DOWN or ArcadeInputBits.RIGHT,
            compute8WayBitmask(0.7f, 0.7f),
        )
        assertEquals(
            ArcadeInputBits.DOWN or ArcadeInputBits.LEFT,
            compute8WayBitmask(-0.7f, 0.7f),
        )
        assertEquals(0, compute8WayBitmask(0f, 0f))
    }

    @Test
    fun mameJniReportsCoreMissingHonestyWithoutMockExecution() {
        assertFalse(MameJNI.isNativeLibraryLoaded)
        assertFalse(MameJNI.isCoreFunctional)
        assertEquals(
            MameJNI.STATUS_ERR_CORE_SOURCE_MISSING,
            MameJNI.safeInit(48000, 2, 0, "/tmp", "/tmp", "/tmp"),
        )
        assertEquals(
            MameJNI.STATUS_ERR_CORE_SOURCE_MISSING,
            MameJNI.safeRegisterAuxRomFd("neogeo", 7),
        )
        assertEquals(
            MameJNI.STATUS_ERR_CORE_SOURCE_MISSING,
            MameJNI.safeLoadRom("mslug", "content://test/mslug.zip", -1),
        )
        assertEquals(
            MameJNI.STATUS_ERR_CORE_SOURCE_MISSING,
            MameJNI.safeRunFrame(),
        )
        assertEquals(
            MameJNI.STATUS_ERR_SAVE_STATE_UNSUPPORTED,
            MameJNI.safeSaveState(1, "/tmp/slot_1.sta"),
        )
        assertEquals(0, MameJNI.safePullAudioSamples(ShortArray(64), 32))
    }
}
