package com.health.lifeplus.ui.me

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.R
import com.health.lifeplus.data.text.AppText
import com.health.lifeplus.data.text.LanguageEntity
import com.health.lifeplus.data.text.TextRepository
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.PartTints
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.partTint
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val texts: TextRepository,
) : ViewModel() {
    /** Languages listed in the `languages` table of the text database. */
    val languages: StateFlow<List<LanguageEntity>> = texts.languages

    fun choose(code: String) {
        viewModelScope.launch { texts.setLanguage(code) }
    }
}

/** Settings card: pick the language of every text (English / 中文 …). */
@Composable
fun LanguageRow(index: Int, showHeader: Boolean = true, viewModel: LanguageViewModel = hiltViewModel()) {
    val languages by viewModel.languages.collectAsStateWithLifecycle()
    val current by AppText.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .partTint(PartTints.Language, RoundedCornerShape(22.dp))
            .padding(14.dp)
            .riseIn(index),
    ) {
        if (showHeader) Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon("note", Modifier.size(28.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                LifeText(stringResource(R.string.settings_language), LifePlusType.section)
                LifeText(
                    stringResource(R.string.settings_language_body),
                    LifePlusType.caption,
                    muted = true,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = if (showHeader) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            languages.forEach { language ->
                val selected = language.code == current.lang
                val background by animateColorAsState(
                    if (selected) colors.positive.copy(alpha = 0.85f) else colors.ink.copy(alpha = 0.06f),
                    label = "languageChip",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(background)
                        .clickable(enabled = !selected) { viewModel.choose(language.code) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LifeText(
                        language.name,
                        LifePlusType.label,
                        color = if (selected) androidx.compose.ui.graphics.Color.White else colors.ink,
                    )
                }
            }
        }
    }
}
