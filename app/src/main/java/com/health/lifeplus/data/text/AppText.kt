package com.health.lifeplus.data.text

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.icu.text.PluralRules
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy

/**
 * In-memory view of the text database for the chosen language, readable from any thread.
 * [TextRepository] fills it; everything that shows text reads it.
 */
object AppText {
    data class Snapshot(
        val lang: String,
        val locale: Locale,
        /** Chosen-language rows laid over the English rows. */
        val values: Map<String, String>,
        val version: Int,
    )

    private val _state = MutableStateFlow(Snapshot("en", Locale.US, emptyMap(), 0))
    val state: StateFlow<Snapshot> = _state.asStateFlow()
    val current: Snapshot get() = _state.value

    internal fun publish(snapshot: Snapshot) {
        _state.value = snapshot.copy(version = _state.value.version + 1)
    }

    operator fun get(key: String): String? = _state.value.values[key]

    /** Text for [key], or [fallback] when the database has no such row. */
    fun text(key: String, fallback: String): String = get(key) ?: fallback

    // ------------------------------------------------------------------ Android resources

    private val names = ConcurrentHashMap<Int, String>()

    @SuppressLint("DiscouragedApi")
    internal fun resourceKey(res: Resources, id: Int): String? {
        names[id]?.let { return it }
        val name = runCatching { res.getResourceEntryName(id) }.getOrNull() ?: return null
        val key = "ui.$name"
        names[id] = key
        return key
    }

    internal fun resString(res: Resources, id: Int): String? = resourceKey(res, id)?.let(::get)

    internal fun resPlural(res: Resources, id: Int, quantity: Int): String? {
        val key = resourceKey(res, id) ?: return null
        val values = _state.value.values
        val keyword = runCatching { PluralRules.forLocale(current.locale).select(quantity.toDouble()) }.getOrDefault("other")
        return values["$key#$keyword"] ?: values["$key#other"]
    }

    /** Replacement for `context.getString(id, args)` outside Compose (widgets, notifications…). */
    fun string(context: Context, @StringRes id: Int, vararg args: Any?): String {
        val raw = resString(context.resources, id) ?: return context.getString(id, *args)
        return if (args.isEmpty()) raw else String.format(current.locale, raw, *args)
    }

    fun plural(context: Context, @PluralsRes id: Int, quantity: Int, vararg args: Any?): String {
        val raw = resPlural(context.resources, id, quantity)
            ?: return context.resources.getQuantityString(id, quantity, *args)
        return if (args.isEmpty()) raw else String.format(current.locale, raw, *args)
    }
}

/**
 * Re-emits the latest value whenever the language or any text row changes, so data that
 * carries translated labels (habit names, units) is rebuilt in the new language.
 */
fun <T> kotlinx.coroutines.flow.Flow<T>.refreshOnTextChange(): kotlinx.coroutines.flow.Flow<T> =
    kotlinx.coroutines.flow.combine(
        this,
        AppText.state.distinctUntilChangedBy { it.lang to it.values },
    ) { value, _ -> value }
