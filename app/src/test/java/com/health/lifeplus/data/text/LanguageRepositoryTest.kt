package com.health.lifeplus.data.text

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.activity.ComponentActivity
import com.health.lifeplus.R
import com.health.lifeplus.data.HealthContentRepository
import com.health.lifeplus.domain.Labels
import com.health.lifeplus.domain.TestContent
import com.health.lifeplus.domain.defaultCatalog
import com.health.lifeplus.domain.healthContentStrings
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Runs on both ways of storing the choice: preferences (30) and the system (34). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 34], application = Application::class)
class LanguageRepositoryTest {
    class LocalizedActivity : ComponentActivity() {
        override fun attachBaseContext(newBase: Context) {
            super.attachBaseContext(newBase)
            applyAppLanguage()
        }
    }

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val chinese = AppLanguage.of("zh")!!
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        AppText.publish(AppText.Snapshot(AppLanguage.English, null))
    }

    @After
    fun tearDown() {
        AppText.publish(AppText.Snapshot(AppLanguage.English, null))
        Locale.setDefault(originalLocale)
    }

    private fun oldDatabase(language: String?) {
        val file = context.getDatabasePath(LanguageRepository.OLD_DATABASE)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE text_meta (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
            language?.let { db.execSQL("INSERT INTO text_meta VALUES ('language', '$it')") }
        }
    }

    @Test
    fun switchingLanguageChangesTextLabelsAndContent() {
        val repository = LanguageRepository(context).apply { start() }
        assertEquals("Settings", AppText.string(context, R.string.open_settings))
        assertEquals("cup", Labels.unit("cups", 1.0))
        assertEquals("cups", Labels.unit("cups", 2.5))
        assertEquals("Water", Labels.habitTitle("water", "Water"))

        repository.setLanguage(chinese)
        assertEquals("生活+", AppText.string(context, R.string.app_name))
        assertEquals("杯", Labels.unit("cups", 1.0))
        assertEquals("饮水", Labels.habitTitle("water", "Water"))
        assertEquals("My water", Labels.habitTitle("water", "My water"))
        assertEquals("2小时5分", Labels.duration(2, 5))
        assertEquals("zh", Locale.getDefault().language)
        val content = HealthContentRepository(context).content.value
        assertEquals("咖啡超出目标", content.text("insights.habits.coffee.overGoal.title"))
        assertEquals(2.5, content.number("healthReference.coffee.teenMgPerKg", 0.0), 0.0)

        repository.setLanguage(AppLanguage.English)
        assertEquals("LifePlus", AppText.string(context, R.string.app_name))
    }

    @Test
    fun androidReadsEveryContentStringExactly() {
        val repository = LanguageRepository(context).apply { start() }
        fun read() = healthContentStrings.mapValues { AppText.string(context, it.value) }
        assertEquals(TestContent.raw, read())
        repository.setLanguage(chinese)
        assertEquals(TestContent.chinese, read())
    }

    @Test
    fun choiceSurvivesRestart() {
        LanguageRepository(context).apply { start(); setLanguage(chinese) }
        AppText.publish(AppText.Snapshot(AppLanguage.English, null))
        LanguageRepository(context).start()
        assertEquals("zh", AppText.current.lang)
    }

    @Test
    fun oldDatabaseChoiceIsTakenOverOnce() {
        oldDatabase("zh")
        LanguageRepository(context).start()
        assertEquals("zh", AppText.current.lang)
        assertFalse(context.getDatabasePath(LanguageRepository.OLD_DATABASE).exists())
    }

    @Test
    @Config(qualifiers = "zh-rCN")
    fun oldEnglishChoiceWinsOverAChinesePhone() {
        oldDatabase("en")
        LanguageRepository(context).start()
        assertEquals("LifePlus", AppText.string(context, R.string.app_name))
    }

    @Test
    @Config(qualifiers = "zh-rCN")
    fun withoutAChoiceThePhoneLanguageIsUsed() {
        oldDatabase(null)
        LanguageRepository(context).start()
        assertEquals("zh", AppText.current.lang)
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun unsupportedPhoneLanguageFallsBackToEnglish() {
        LanguageRepository(context).start()
        assertEquals("en", AppText.current.lang)
    }

    @Test
    fun activitiesUseTheChosenLanguage() {
        LanguageRepository(context).apply { start(); setLanguage(chinese) }
        val activity = Robolectric.buildActivity(LocalizedActivity::class.java).get()
        assertEquals("生活+", activity.getString(R.string.app_name))
    }

    @Test
    fun everyBuiltInHabitHasALabel() {
        defaultCatalog().forEach { assertTrue(it.builtInKey, "habit.${it.builtInKey}" in Labels.strings) }
    }
}
