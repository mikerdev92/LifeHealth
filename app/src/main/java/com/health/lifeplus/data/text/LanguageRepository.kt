package com.health.lifeplus.data.text

import android.app.LocaleManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.LocaleList
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import androidx.core.os.ConfigurationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers the chosen language and publishes it to [AppText].
 *
 * Android 13+ stores the choice itself (it also shows in the phone's App languages settings);
 * older versions keep it in a small preferences file. With no choice made, the phone's
 * language is used when the app has it, else English.
 */
@Singleton
class LanguageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val preferences by lazy { context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE) }

    /** Called from Application.onCreate: the language must be known before anything draws. */
    @Synchronized
    fun start() {
        importFromTextDatabase()
        if (Build.VERSION.SDK_INT >= 33) {
            // Also covers a phone upgraded to Android 13 after the choice was made.
            AppLanguage.of(preferences.getString(KEY_LANGUAGE, null))?.let {
                setSystemChoice(it)
                preferences.edit { remove(KEY_LANGUAGE) }
            }
        }
        refresh()
    }

    /** Re-reads the choice; it can change outside the app, in the phone's settings. */
    @Synchronized
    fun refresh() = apply(chosen() ?: systemLanguage() ?: AppLanguage.English)

    @Synchronized
    fun setLanguage(language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= 33) {
            setSystemChoice(language)
        } else {
            preferences.edit { putString(KEY_LANGUAGE, language.code) }
        }
        apply(language)
    }

    private fun apply(language: AppLanguage) {
        // Android resets the default locale when the phone's configuration changes.
        if (Locale.getDefault() != language.locale) Locale.setDefault(language.locale)
        val current = AppText.current
        if (current.resources != null && current.language == language) return
        val resources = context.createConfigurationContext(languageOverride(language.locale)).resources
        AppText.publish(AppText.Snapshot(language, resources))
    }

    private fun chosen(): AppLanguage? =
        if (Build.VERSION.SDK_INT >= 33) {
            localeManager().applicationLocales.get(0)?.let { AppLanguage.of(it.language) }
        } else {
            AppLanguage.of(preferences.getString(KEY_LANGUAGE, null))
        }

    private fun systemLanguage(): AppLanguage? =
        AppLanguage.of(ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language)

    @RequiresApi(33)
    private fun setSystemChoice(language: AppLanguage) {
        localeManager().applicationLocales = LocaleList.forLanguageTags(language.localeTag)
    }

    @RequiresApi(33)
    private fun localeManager() = context.getSystemService(LocaleManager::class.java)

    /**
     * Earlier versions kept all text, and the language choice, in a database. Takes over the
     * choice once, then deletes that file.
     */
    private fun importFromTextDatabase() {
        val file = context.getDatabasePath(OLD_DATABASE)
        if (!file.exists()) return
        runCatching {
            // Read-write, so changes still in the write-ahead log are seen.
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.rawQuery("SELECT value FROM text_meta WHERE `key` = 'language'", null).use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }
        }.onSuccess { code ->
            if (AppLanguage.of(code) != null) preferences.edit { putString(KEY_LANGUAGE, code) }
        }.onFailure { Log.w(TAG, "Could not read the old language choice", it) }
        context.deleteDatabase(OLD_DATABASE)
    }

    companion object {
        internal const val PREFERENCES = "app_language"
        internal const val KEY_LANGUAGE = "language"
        internal const val OLD_DATABASE = "lifeplus_text.db"
        private const val TAG = "AppLanguage"
    }
}
