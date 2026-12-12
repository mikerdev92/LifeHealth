package com.health.lifeplus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilityTest {
    private fun spec(
        sdk: Int = 34,
        ramMb: Long? = 8 * 1024L,
        lowRam: Boolean = false,
        cores: Int = 8,
        mhz: Int? = 2800,
        gpu: String? = "Adreno (TM) 730",
        gles: String? = "3.2",
    ) = DeviceSpec(sdk, "14", ramMb, lowRam, cores, mhz, "SM8450", gpu, gles)

    @Test
    fun flagshipGetsHigh() {
        val r = recommendEffects(spec())
        assertEquals(EffectsLevel.HIGH, r.level)
        assertEquals(listOf(EffectsReason.STRONG), r.reasons)
    }

    @Test
    fun midRangeGetsMedium() {
        val r = recommendEffects(spec(ramMb = 4 * 1024L, mhz = 2000))
        assertEquals(EffectsLevel.MEDIUM, r.level)
        assertEquals(setOf(EffectsReason.RAM_MID, EffectsReason.CPU_MID), r.reasons.toSet())
    }

    @Test
    fun oldAndroidCannotBlurSoAtMostMedium() {
        assertEquals(EffectsLevel.MEDIUM, recommendEffects(spec(sdk = 29)).level)
    }

    @Test
    fun anyLowLimitWinsAndIsListedFirst() {
        val r = recommendEffects(spec(ramMb = 2 * 1024L, cores = 6, gpu = "Mali-G52 MC2"))
        assertEquals(EffectsLevel.LOW, r.level)
        assertEquals(EffectsReason.RAM_LOW, r.reasons.first())
        assertTrue(EffectsReason.CORES_MID in r.reasons)
    }

    @Test
    fun lowRamDeviceFlagSoftwareAndWeakGpus() {
        assertEquals(EffectsLevel.LOW, recommendEffects(spec(lowRam = true)).level)
        assertEquals(EffectsLevel.MEDIUM, recommendEffects(spec(gpu = "Google SwiftShader")).level)
        assertEquals(EffectsLevel.MEDIUM, recommendEffects(spec(gpu = "PowerVR Rogue GE8320")).level)
        assertEquals(EffectsLevel.LOW, recommendEffects(spec(gles = "2.0")).level)
    }

    @Test
    fun unknownValuesDoNotLowerTheLevel() {
        assertEquals(EffectsLevel.HIGH, recommendEffects(spec(ramMb = null, mhz = null, gpu = null, gles = null)).level)
    }
}
