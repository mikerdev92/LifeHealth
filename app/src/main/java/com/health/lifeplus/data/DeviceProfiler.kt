package com.health.lifeplus.data

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import com.health.lifeplus.domain.clamp
import com.health.lifeplus.domain.DeviceSpec
import com.health.lifeplus.domain.EffectsRecommendation
import com.health.lifeplus.domain.recommendEffects
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Reads this device's hardware (Android version, memory, CPU, GPU) for the
 * effects recommendation. Nothing leaves the device.
 */
@Singleton
class DeviceProfiler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Mutex()
    @Volatile private var full: DeviceSpec? = null

    /** Instant read without the GPU name (no GL context): used before the user has chosen. */
    val quickSpec: DeviceSpec by lazy { readBasic() }

    fun quickRecommendation(): EffectsRecommendation = recommendEffects(full ?: quickSpec)

    /** The level to draw with: the stored choice, never above what this device can run. */
    fun effectiveLevel(stored: com.health.lifeplus.domain.EffectsLevel?): com.health.lifeplus.domain.EffectsLevel =
        quickRecommendation().clamp(stored)

    /** Full read including the GPU (a tiny off-screen GL context); cached after the first call. */
    suspend fun spec(): DeviceSpec = full ?: lock.withLock {
        full ?: withContext(Dispatchers.IO) {
            quickSpec.copy(gpuName = readGpuName()).also { full = it }
        }
    }

    private fun readBasic(): DeviceSpec {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return DeviceSpec(
            sdk = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString(),
            totalRamMb = mem.totalMem.takeIf { it > 0 }?.let { it / (1024 * 1024) },
            lowRamDevice = am.isLowRamDevice,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            maxCpuMhz = readMaxCpuMhz(),
            cpuName = cpuName(),
            gpuName = null,
            glEsVersion = am.deviceConfigurationInfo?.glEsVersion,
        )
    }

    private fun cpuName(): String? {
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                .filter { !it.isNullOrBlank() && it != Build.UNKNOWN }
                .joinToString(" ")
        } else {
            ""
        }
        return soc.ifBlank { Build.HARDWARE?.takeIf { it.isNotBlank() } }
    }

    /** Top clock of the fastest core (kHz in sysfs). */
    private fun readMaxCpuMhz(): Int? = runCatching {
        File("/sys/devices/system/cpu").listFiles { f -> f.name.matches(Regex("cpu\\d+")) }
            ?.mapNotNull { dir ->
                File(dir, "cpufreq/cpuinfo_max_freq").takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
            }
            ?.maxOrNull()
            ?.let { it / 1000 }
    }.getOrNull()

    /**
     * GL_RENDERER from a 1×1 off-screen context. The default display is shared with the UI's
     * renderer, so it is never terminated; only our own surface and context are released.
     */
    private fun readGpuName(): String? = runCatching {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return@runCatching null
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(
            display,
            intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            ),
            0, configs, 0, 1, count, 0,
        )
        val config = configs[0] ?: return@runCatching null
        val ctx = EGL14.eglCreateContext(
            display, config, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        try {
            if (!EGL14.eglMakeCurrent(display, surface, surface, ctx)) return@runCatching null
            GLES20.glGetString(GLES20.GL_RENDERER)?.trim()?.takeIf { it.isNotEmpty() }
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, ctx)
        }
    }.getOrNull()
}
