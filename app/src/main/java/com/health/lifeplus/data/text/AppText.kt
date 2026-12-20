package com.health.lifeplus.data.text

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ContextThemeWrapper
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy

/** A language the app has text for: `res/values[-xx]/strings.xml`. */
data class AppLanguage(
    val code: String,
    /** Name shown in the language picker, in that language. */
    val name: String,
    val region: String,
) {
    /** Used for dates, numbers and resources. */
    val locale: Locale = Locale(code, region)

    /** As listed in `res/xml/locales_config.xml`. */
    val localeTag: String get() = "$code-$region"

    companion object {
        val English = AppLanguage("en", "English", "US")
        val all = listOf(English, AppLanguage("zh", "中文", "CN"))

        fun of(code: String?): AppLanguage? = all.firstOrNull { it.code == code }
    }
}

/**
 * The chosen language and its string resources, readable from any thread. Code without an
 * activity (widgets, notifications, [com.health.lifeplus.domain.Labels]) reads text here;
 * screens use plain `stringResource(...)`. [LanguageRepository] fills it.
 */
object AppText {
    data class Snapshot(
        val language: AppLanguage,
        /** Null only before the app has started, e.g. in plain unit tests. */
        val resources: Resources?,
    ) {
        val lang: String get() = language.code
        val locale: Locale get() = language.locale
    }

    private val _state = MutableStateFlow(Snapshot(AppLanguage.English, null))
    val state: StateFlow<Snapshot> = _state.asStateFlow()
    val current: Snapshot get() = _state.value

    internal fun publish(snapshot: Snapshot) {
        _state.value = snapshot
    }

    /** `context.getString(id, args)` in the chosen language, for use outside Compose. */
    fun string(context: Context, @StringRes id: Int, vararg args: Any?): String {
        val resources = current.resources ?: context.resources
        return if (args.isEmpty()) resources.getString(id) else resources.getString(id, *args)
    }
}

/** A configuration that changes only the language. */
internal fun languageOverride(locale: Locale) = Configuration().apply {
    fontScale = 0f // 0 = keep the system's value
    setLocale(locale)
}

/**
 * Makes all resources of this activity use the chosen language. Call from `attachBaseContext`,
 * after `super`.
 */
fun ContextThemeWrapper.applyAppLanguage() = applyOverrideConfiguration(languageOverride(AppText.current.locale))

/** The app's chosen language as a locale; reading it recomposes when the language changes. */
val LocalAppLocale = staticCompositionLocalOf { Locale.getDefault() }

@Composable
fun ProvideAppLocale(content: @Composable () -> Unit) {
    val snapshot by AppText.state.collectAsState()
    CompositionLocalProvider(LocalAppLocale provides snapshot.locale, content = content)
}

/**
 * Re-emits the latest value whenever the language changes, so data that carries translated
 * labels (habit names, units) is rebuilt in the new language.
 */
fun <T> Flow<T>.refreshOnTextChange(): Flow<T> =
    combine(AppText.state.distinctUntilChangedBy { it.lang }) { value, _ -> value }
