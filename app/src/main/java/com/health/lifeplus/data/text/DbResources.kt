package com.health.lifeplus.data.text

import androidx.compose.runtime.staticCompositionLocalOf
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources

/**
 * Resources whose strings come from the text database ([AppText]); everything else
 * (drawables, dimensions, fonts) is the normal app resources. strings.xml stays only as
 * the last fallback when a key is missing from the database.
 */
@Suppress("DEPRECATION")
class DbResources(base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
    override fun getText(id: Int): CharSequence = AppText.resString(this, id) ?: super.getText(id)

    override fun getText(id: Int, def: CharSequence?): CharSequence? =
        AppText.resString(this, id) ?: super.getText(id, def)

    override fun getString(id: Int): String = AppText.resString(this, id) ?: super.getString(id)

    override fun getQuantityText(id: Int, quantity: Int): CharSequence =
        AppText.resPlural(this, id, quantity) ?: super.getQuantityText(id, quantity)

    override fun getQuantityString(id: Int, quantity: Int): String =
        AppText.resPlural(this, id, quantity) ?: super.getQuantityString(id, quantity)

    override fun getQuantityString(id: Int, quantity: Int, vararg formatArgs: Any?): String {
        val raw = AppText.resPlural(this, id, quantity) ?: return super.getQuantityString(id, quantity, *formatArgs)
        return String.format(AppText.current.locale, raw, *formatArgs)
    }

    override fun getString(id: Int, vararg formatArgs: Any?): String {
        val raw = AppText.resString(this, id) ?: return super.getString(id, *formatArgs)
        return String.format(AppText.current.locale, raw, *formatArgs)
    }
}

/** The app's chosen language as a locale; reading it recomposes when the language changes. */
val LocalAppLocale = staticCompositionLocalOf { java.util.Locale.getDefault() }

/**
 * Makes every `stringResource(...)` below read the text database, and re-renders the
 * text when a row is edited.
 */
@Composable
fun ProvideAppText(content: @Composable () -> Unit) {
    val snapshot by AppText.state.collectAsState()
    val base = LocalResources.current
    val configuration = LocalConfiguration.current
    val resources = remember(base, configuration, snapshot.version) { DbResources(base) }
    CompositionLocalProvider(
        LocalResources provides resources,
        LocalAppLocale provides snapshot.locale,
        content = content,
    )
}
