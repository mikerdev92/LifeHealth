package com.health.lifeplus.data

import android.content.Context
import android.os.FileObserver
import android.util.Log
import com.health.lifeplus.domain.HealthContent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Serves the advice text and health-reference values.
 *
 * - The default copy ships in `assets/health_content.json`.
 * - An editable copy lives on the device at
 *   `Android/data/com.health.lifeplus/files/health_content.json` (created on first run).
 *   Its values override the default key by key, so a partial file works too.
 * - The editable copy is watched: saving it updates Insights, the habit pages and the
 *   recommended targets right away. A file with broken JSON is ignored (the last good
 *   content stays) until it is fixed.
 */
@Singleton
class HealthContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val defaults: Map<String, Any?> by lazy {
        runCatching {
            HealthContentJson.parse(context.assets.open(ASSET).bufferedReader().use { it.readText() })
        }.onFailure { Log.e(TAG, "Bundled $ASSET could not be read", it) }.getOrDefault(emptyMap())
    }
    private val _content = MutableStateFlow(HealthContent.Empty)
    val content: StateFlow<HealthContent> = _content.asStateFlow()

    /** The file the user edits. */
    val editableFile: File by lazy { File(context.getExternalFilesDir(null) ?: context.filesDir, FILE) }

    private var lastStamp = Long.MIN_VALUE
    private var observer: FileObserver? = null

    init {
        // Synchronous first load so screens never see empty text.
        _content.value = HealthContent(defaults)
        scope.launch {
            ensureEditableCopy()
            reload(force = true)
            watch()
        }
    }

    /** Re-read the editable file if it changed (also called when the app comes to the front). */
    fun refresh() {
        scope.launch { reload(force = false) }
    }

    private fun ensureEditableCopy() {
        runCatching {
            if (!editableFile.exists()) {
                editableFile.parentFile?.mkdirs()
                context.assets.open(ASSET).use { input -> editableFile.outputStream().use { input.copyTo(it) } }
            }
        }.onFailure { Log.w(TAG, "Could not create ${editableFile.path}", it) }
    }

    @Synchronized
    private fun reload(force: Boolean) {
        val file = editableFile
        val stamp = if (file.exists()) file.lastModified() * 31 + file.length() else -1L
        if (!force && stamp == lastStamp) return
        lastStamp = stamp
        val override = if (file.exists()) {
            runCatching { HealthContentJson.parse(file.readText()) }
                .onFailure { Log.w(TAG, "${file.name} has invalid JSON; keeping previous content", it) }
                .getOrNull() ?: return
        } else {
            emptyMap()
        }
        _content.value = HealthContent(HealthContent.merge(defaults, override))
    }

    private fun watch() {
        val dir = editableFile.parentFile ?: return
        val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO or FileObserver.CREATE or FileObserver.DELETE
        // String constructor: works on every supported Android version (minSdk 24).
        @Suppress("DEPRECATION")
        observer = object : FileObserver(dir.path, mask) {
            override fun onEvent(event: Int, path: String?) {
                if (path == FILE) refresh()
            }
        }.also { it.startWatching() }
    }

    companion object {
        const val ASSET = "health_content.json"
        const val FILE = "health_content.json"
        private const val TAG = "HealthContent"
    }
}
