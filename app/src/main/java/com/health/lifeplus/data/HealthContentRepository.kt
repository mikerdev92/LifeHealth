package com.health.lifeplus.data

import com.health.lifeplus.data.text.AppText
import com.health.lifeplus.data.text.TextRepository
import com.health.lifeplus.domain.HealthContent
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
 * Advice text and health-reference values, read from the text database
 * (`insights.*`, `habitPage.*`, `healthReference.*` rows of `app_text`) in the chosen
 * language. Editing a row updates Insights, the habit pages and the recommended targets.
 */
@Singleton
class HealthContentRepository @Inject constructor(
    private val texts: TextRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val content: StateFlow<HealthContent> = AppText.state
        .distinctUntilChangedBy { it.version }
        .map { HealthContent.fromFlat(it.values) }
        .stateIn(scope, SharingStarted.Eagerly, HealthContent.fromFlat(AppText.current.values))

    fun refresh() = texts.refresh()
}
