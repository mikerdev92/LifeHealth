package com.health.lifeplus.data.text

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the text database (`databases/lifeplus_text.db`).
 *
 * - The bundled copy is `assets/database/lifeplus_text.db`. After each install/update its
 *   rows are merged in: new keys are added, and texts you have not changed on the device
 *   take the bundled value. Texts you edited on the device are kept.
 * - Any change to the table (e.g. from Android Studio's Database Inspector) reloads the
 *   text, so the screens show it right away.
 * - The chosen language is stored in `text_meta` (key `language`).
 */
@Singleton
class TextRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    val database: TextDatabase by lazy {
        Room.databaseBuilder(context, TextDatabase::class.java, TextDatabase.NAME)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
    private val dao get() = database.texts()

    private val _languages = MutableStateFlow<List<LanguageEntity>>(emptyList())
    val languages: StateFlow<List<LanguageEntity>> = _languages.asStateFlow()

    val language: String get() = AppText.current.lang

    private var started = false

    /** Called once from Application.onCreate: text must be ready before any screen or widget draws. */
    fun startBlocking() {
        if (started) return
        started = true
        runBlocking(Dispatchers.IO) {
            runCatching { importBundledIfUpdated() }.onFailure { Log.e(TAG, "Text import failed", it) }
            runCatching { reload() }.onFailure { Log.e(TAG, "Text load failed", it) }
        }
        scope.launch {
            // Room re-emits on every write to the text tables, whoever made it.
            dao.observeChanges().drop(1).collect { runCatching { reload() } }
        }
    }

    /** Re-read the tables (also called when the app comes to the front). */
    fun refresh() {
        scope.launch { runCatching { reload() } }
    }

    suspend fun setLanguage(code: String) {
        dao.putMeta(TextMetaEntity(KEY_LANGUAGE, code))
        reload()
    }

    private suspend fun reload() = mutex.withLock {
        val languages = dao.languages()
        _languages.value = languages
        val chosen = dao.meta(KEY_LANGUAGE)
            ?: languages.firstOrNull { it.code == systemLanguage() }?.code
            ?: FALLBACK
        val values = HashMap<String, String>()
        dao.forLanguage(FALLBACK).forEach { values[it.key] = it.value }
        if (chosen != FALLBACK) dao.forLanguage(chosen).forEach { values[it.key] = it.value }
        val tag = languages.firstOrNull { it.code == chosen }?.localeTag ?: "en-US"
        val locale = Locale.forLanguageTag(tag)
        if (Locale.getDefault() != locale) Locale.setDefault(locale)
        AppText.publish(AppText.Snapshot(chosen, locale, values, 0))
    }

    private fun systemLanguage(): String {
        val sys = context.resources.configuration.locales[0]
        return sys.language
    }

    /** Merges the bundled database into the device copy once per installed app version. */
    private suspend fun importBundledIfUpdated() {
        val stamp = bundleStamp()
        if (dao.meta(KEY_SEED_STAMP) == stamp) return
        val copy = File(context.cacheDir, "seed_text.db")
        context.assets.open(ASSET).use { input -> copy.outputStream().use { input.copyTo(it) } }
        val seedTexts = ArrayList<AppTextEntity>()
        val seedLanguages = ArrayList<LanguageEntity>()
        SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT lang, key, value FROM app_text", null).use { c ->
                while (c.moveToNext()) seedTexts += AppTextEntity(c.getString(0), c.getString(1), c.getString(2))
            }
            db.rawQuery("SELECT code, name, locale_tag, sort_order FROM languages", null).use { c ->
                while (c.moveToNext()) seedLanguages += LanguageEntity(c.getString(0), c.getString(1), c.getString(2), c.getInt(3))
            }
        }
        copy.delete()

        database.withTransaction {
            val local = dao.all().associateBy { it.lang to it.key }
            val changes = seedTexts.mapNotNull { seed ->
                val mine = local[seed.lang to seed.key]
                when {
                    mine == null -> seed.copy(seedValue = seed.value)
                    // Not edited on the device: take the bundled text.
                    mine.value == mine.seedValue && mine.value != seed.value -> seed.copy(seedValue = seed.value)
                    mine.seedValue != seed.value -> mine.copy(seedValue = seed.value)
                    else -> null
                }
            }
            if (changes.isNotEmpty()) dao.upsertTexts(changes)
            val known = dao.languages().map { it.code }.toSet()
            dao.upsertLanguages(seedLanguages.filter { it.code !in known })
            dao.putMeta(TextMetaEntity(KEY_SEED_STAMP, stamp))
        }
        Log.i(TAG, "Merged ${seedTexts.size} bundled texts")
    }

    private fun bundleStamp(): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        return "${info.lastUpdateTime}:$code"
    }

    companion object {
        const val ASSET = "database/lifeplus_text.db"
        const val FALLBACK = "en"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_SEED_STAMP = "seed_stamp"
        private const val TAG = "AppText"
    }
}
