package com.health.lifeplus.data

import android.content.Context
import android.content.res.Resources
import com.health.lifeplus.data.text.AppText
import com.health.lifeplus.domain.HealthContent
import com.health.lifeplus.domain.healthContentStrings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Advice text and health-reference values, read from
 * strings.xml in the chosen language.
 */
@Singleton
class HealthContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val content: StateFlow<HealthContent> = AppText.state
        .distinctUntilChangedBy { it.lang }
        .map { load(it.resources) }
        .stateIn(scope, SharingStarted.Eagerly, load(AppText.current.resources))

    /** Anything the chosen language leaves out (the numbers, for example) comes from English. */
    private fun load(resources: Resources?): HealthContent {
        val source = resources ?: context.resources
        return HealthContent.fromFlat(healthContentStrings.mapValues { source.getString(it.value) })
    }
}
