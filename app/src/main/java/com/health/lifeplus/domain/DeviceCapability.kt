package com.health.lifeplus.domain

/**
 * How much glass and motion the app draws (Settings › Appearance).
 *
 * - LOW: flat tinted panels (no blur, no backdrop capture), no animations.
 * - MEDIUM: frosted blur without lens refraction, one-shot transitions only
 *   (no living background, no looping shine or pulse).
 * - HIGH: everything (lens refraction, living background, looping effects).
 */
enum class EffectsLevel {
    LOW,
    MEDIUM,
    HIGH,
    ;

    companion object {
        fun fromStored(value: String?): EffectsLevel? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/** What the device reports about itself. Null fields could not be read. */
data class DeviceSpec(
    val sdk: Int,
    val androidRelease: String,
    val totalRamMb: Long?,
    val lowRamDevice: Boolean,
    val cpuCores: Int,
    /** Fastest core's top clock in MHz. */
    val maxCpuMhz: Int?,
    val cpuName: String?,
    /** GL_RENDERER, e.g. "Adreno (TM) 730". */
    val gpuName: String?,
    /** e.g. "3.2". */
    val glEsVersion: String?,
) {
    val ramGb: Double? get() = totalRamMb?.let { it / 1024.0 }
}

/** Why a level was recommended; each has a sentence in the text database (ui.effects_reason_*). */
enum class EffectsReason(val key: String) {
    LOW_RAM_DEVICE("low_ram_device"),
    OLD_ANDROID("old_android"),
    RAM_LOW("ram_low"),
    RAM_MID("ram_mid"),
    CORES_LOW("cores_low"),
    CORES_MID("cores_mid"),
    CPU_SLOW("cpu_slow"),
    CPU_MID("cpu_mid"),
    GPU_SOFTWARE("gpu_software"),
    GPU_WEAK("gpu_weak"),
    GLES_OLD("gles_old"),
    STRONG("strong"),
}

data class EffectsRecommendation(val level: EffectsLevel, val reasons: List<EffectsReason>)

/** Blur (RenderEffect) needs Android 12. */
const val BLUR_MIN_SDK = 31

private val SOFTWARE_GPU = listOf("swiftshader", "llvmpipe", "softpipe", "software")

/** Older or entry-level GPU families that struggle with full-screen blur. */
private val WEAK_GPU = listOf(
    "mali-4", "mali-t6", "mali-t7", "mali-g31", "mali-g51", "mali-g52 mc1",
    "adreno (tm) 3", "adreno (tm) 4", "adreno (tm) 50", "adreno (tm) 506", "adreno (tm) 508",
    "powervr sgx", "powervr rogue ge8100", "powervr rogue ge8300", "powervr rogue ge8320",
    "vivante", "videocore",
)

/**
 * A transparent rule from the device's own numbers. Each limit caps the level; the
 * recommendation is the lowest cap. Every cap is listed as a reason.
 */
fun recommendEffects(spec: DeviceSpec): EffectsRecommendation {
    var level = EffectsLevel.HIGH
    val reasons = mutableListOf<EffectsReason>()
    fun cap(to: EffectsLevel, why: EffectsReason) {
        reasons += why
        if (to < level) level = to
    }

    if (spec.lowRamDevice) cap(EffectsLevel.LOW, EffectsReason.LOW_RAM_DEVICE)
    if (spec.sdk < BLUR_MIN_SDK) cap(EffectsLevel.MEDIUM, EffectsReason.OLD_ANDROID)

    spec.ramGb?.let { gb ->
        when {
            gb < 3.0 -> cap(EffectsLevel.LOW, EffectsReason.RAM_LOW)
            gb < 5.5 -> cap(EffectsLevel.MEDIUM, EffectsReason.RAM_MID)
        }
    }
    when {
        spec.cpuCores < 4 -> cap(EffectsLevel.LOW, EffectsReason.CORES_LOW)
        spec.cpuCores < 8 -> cap(EffectsLevel.MEDIUM, EffectsReason.CORES_MID)
    }
    spec.maxCpuMhz?.let { mhz ->
        when {
            mhz < 1600 -> cap(EffectsLevel.LOW, EffectsReason.CPU_SLOW)
            mhz < 2200 -> cap(EffectsLevel.MEDIUM, EffectsReason.CPU_MID)
        }
    }
    spec.glEsVersion?.toDoubleOrNull()?.let { if (it < 3.0) cap(EffectsLevel.LOW, EffectsReason.GLES_OLD) }
    spec.gpuName?.lowercase()?.let { gpu ->
        when {
            SOFTWARE_GPU.any { it in gpu } -> cap(EffectsLevel.MEDIUM, EffectsReason.GPU_SOFTWARE)
            WEAK_GPU.any { gpu.startsWith(it) || " $it" in gpu } -> cap(EffectsLevel.MEDIUM, EffectsReason.GPU_WEAK)
        }
    }
    if (reasons.isEmpty()) reasons += EffectsReason.STRONG
    // Strongest limits first.
    return EffectsRecommendation(level, reasons.sortedBy { if (it == EffectsReason.STRONG) 0 else capOf(it).ordinal })
}

private fun capOf(reason: EffectsReason): EffectsLevel = when (reason) {
    EffectsReason.LOW_RAM_DEVICE, EffectsReason.RAM_LOW, EffectsReason.CORES_LOW,
    EffectsReason.CPU_SLOW, EffectsReason.GLES_OLD,
    -> EffectsLevel.LOW
    EffectsReason.STRONG -> EffectsLevel.HIGH
    else -> EffectsLevel.MEDIUM
}

/**
 * The recommended level is also the highest one this device may use: levels above it
 * are switched off in the picker, and a stored choice above it is lowered to it.
 */
fun EffectsRecommendation.allows(choice: EffectsLevel): Boolean = choice <= level

/** The stored choice capped to what this device can run; the cap itself when nothing is stored. */
fun EffectsRecommendation.clamp(stored: EffectsLevel?): EffectsLevel = stored?.let { minOf(it, level) } ?: level
