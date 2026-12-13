package com.health.lifeplus.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.R
import com.health.lifeplus.data.DeviceProfiler
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.DeviceSpec
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.domain.EffectsReason
import com.health.lifeplus.domain.EffectsRecommendation
import com.health.lifeplus.domain.clamp
import com.health.lifeplus.domain.recommendEffects
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.PartTints
import com.health.lifeplus.ui.components.effectsTint
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.partTint
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeviceCheck(val spec: DeviceSpec, val recommendation: EffectsRecommendation)

/** Effects level plus the device check behind its recommendation. */
@HiltViewModel
class EffectsViewModel @Inject constructor(
    private val preferences: PreferencesRepository,
    private val profiler: DeviceProfiler,
) : ViewModel() {
    private val _check = MutableStateFlow<DeviceCheck?>(null)

    /** Null while the GPU is being read (a fraction of a second). */
    val check: StateFlow<DeviceCheck?> = _check.asStateFlow()

    /** The stored choice, or null when the user has not chosen yet. */
    val chosen: StateFlow<EffectsLevel?> = preferences.preferences
        .map { it.effectsLevel }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val spec = profiler.spec()
            _check.value = DeviceCheck(spec, recommendEffects(spec))
        }
    }

    fun recommended(): EffectsLevel = limit().level

    /** The device's cap: the full check once read, the quick one before. */
    fun limit(): EffectsRecommendation = _check.value?.recommendation ?: profiler.quickRecommendation()

    fun choose(level: EffectsLevel) {
        viewModelScope.launch { preferences.setEffectsLevel(level) }
    }
}

/**
 * Low / Medium / High picker with the recommended one marked, then what this device
 * reported and why that level is recommended. Levels above [maxLevel] cannot run well on
 * this device: they are shown greyed out and cannot be picked, with a note saying so.
 */
@Composable
fun EffectsPanel(
    selected: EffectsLevel,
    onSelect: (EffectsLevel) -> Unit,
    check: DeviceCheck?,
    maxLevel: EffectsLevel,
    modifier: Modifier = Modifier,
) {
    val recommended = check?.recommendation?.level
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (maxLevel < EffectsLevel.HIGH) LimitNotice(maxLevel)
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(22.dp)
                .padding(6.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EffectsLevel.entries.forEach { level ->
                LevelOption(
                    level = level,
                    selected = level == selected,
                    recommended = level == recommended,
                    enabled = level <= maxLevel,
                    onClick = { onSelect(level) },
                )
            }
        }
        DeviceCard(check)
    }
}

/** Appearance section: reads and stores the level itself. */
@Composable
fun EffectsSettingsSection(viewModel: EffectsViewModel = hiltViewModel()) {
    val chosen by viewModel.chosen.collectAsStateWithLifecycle()
    val check by viewModel.check.collectAsStateWithLifecycle()
    val limit = check?.recommendation ?: viewModel.limit()
    EffectsPanel(
        // A stored level this device cannot run shows (and applies) as the highest it can.
        selected = limit.clamp(chosen),
        onSelect = viewModel::choose,
        check = check,
        maxLevel = limit.level,
    )
}

/** Says which levels are switched off on this device; the reasons are in the device card. */
@Composable
private fun LimitNotice(maxLevel: EffectsLevel) {
    val colors = LocalLifePlusColors.current
    LifeText(
        stringResource(
            if (maxLevel == EffectsLevel.LOW) R.string.effects_limit_medium_high else R.string.effects_limit_high,
        ),
        LifePlusType.caption,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.sun.copy(alpha = 0.12f))
            .border(1.dp, colors.sun.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun LevelOption(
    level: EffectsLevel,
    selected: Boolean,
    recommended: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .partTint(effectsTint(level), RoundedCornerShape(16.dp), selected = selected && enabled)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) effectsTint(level) else colors.muted.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(effectsTint(level)))
        }
        Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LifeText(stringResource(levelLabel(level)), LifePlusType.label)
                if (recommended) {
                    LifeText(
                        stringResource(R.string.effects_recommended_badge),
                        LifePlusType.caption,
                        color = Color.White,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF2FB67C))
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
            }
            LifeText(stringResource(levelBody(level)), LifePlusType.caption, muted = true)
            if (!enabled) {
                LifeText(stringResource(R.string.effects_unavailable_badge), LifePlusType.caption, color = colors.sun)
            }
        }
    }
}

@Composable
private fun DeviceCard(check: DeviceCheck?) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .partTint(PartTints.Device, RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LifeText(stringResource(R.string.effects_device_title), LifePlusType.section)
        if (check == null) {
            LifeText(stringResource(R.string.effects_checking), LifePlusType.caption, muted = true)
            return@Column
        }
        val spec = check.spec
        val unknown = stringResource(R.string.effects_value_unknown)
        SpecLine(stringResource(R.string.effects_spec_android), "${spec.androidRelease} (API ${spec.sdk})")
        SpecLine(
            stringResource(R.string.effects_spec_memory),
            spec.ramGb?.let { stringResource(R.string.effects_value_gb, gb(it)) } ?: unknown,
        )
        val cpuParts = listOfNotNull(
            spec.cpuName,
            stringResource(R.string.effects_value_cores, spec.cpuCores),
            spec.maxCpuMhz?.let { stringResource(R.string.effects_value_ghz, ghz(it)) },
        )
        SpecLine(stringResource(R.string.effects_spec_cpu), cpuParts.joinToString(" · "))
        SpecLine(
            stringResource(R.string.effects_spec_gpu),
            listOfNotNull(spec.gpuName, spec.glEsVersion?.let { "OpenGL ES $it" }).joinToString(" · ").ifEmpty { unknown },
        )
        LifeText(
            stringResource(R.string.effects_recommend_line, stringResource(levelLabel(check.recommendation.level))),
            LifePlusType.label,
            modifier = Modifier.padding(top = 6.dp),
        )
        check.recommendation.reasons.forEach { reason ->
            Row {
                LifeText("•", LifePlusType.caption, muted = true, modifier = Modifier.width(14.dp))
                LifeText(reasonText(reason, spec), LifePlusType.caption, muted = true)
            }
        }
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        LifeText(label, LifePlusType.caption, muted = true, modifier = Modifier.width(96.dp))
        LifeText(value, LifePlusType.caption, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun reasonText(reason: EffectsReason, spec: DeviceSpec): String = when (reason) {
    EffectsReason.LOW_RAM_DEVICE -> stringResource(R.string.effects_reason_low_ram_device)
    EffectsReason.OLD_ANDROID -> stringResource(R.string.effects_reason_old_android, spec.androidRelease)
    EffectsReason.RAM_LOW -> stringResource(R.string.effects_reason_ram_low, gb(spec.ramGb ?: 0.0))
    EffectsReason.RAM_MID -> stringResource(R.string.effects_reason_ram_mid, gb(spec.ramGb ?: 0.0))
    EffectsReason.CORES_LOW -> stringResource(R.string.effects_reason_cores_low, spec.cpuCores)
    EffectsReason.CORES_MID -> stringResource(R.string.effects_reason_cores_mid, spec.cpuCores)
    EffectsReason.CPU_SLOW -> stringResource(R.string.effects_reason_cpu_slow, ghz(spec.maxCpuMhz ?: 0))
    EffectsReason.CPU_MID -> stringResource(R.string.effects_reason_cpu_mid, ghz(spec.maxCpuMhz ?: 0))
    EffectsReason.GPU_SOFTWARE -> stringResource(R.string.effects_reason_gpu_software, spec.gpuName.orEmpty())
    EffectsReason.GPU_WEAK -> stringResource(R.string.effects_reason_gpu_weak, spec.gpuName.orEmpty())
    EffectsReason.GLES_OLD -> stringResource(R.string.effects_reason_gles_old, spec.glEsVersion.orEmpty())
    EffectsReason.STRONG -> stringResource(R.string.effects_reason_strong)
}

fun levelLabel(level: EffectsLevel): Int = when (level) {
    EffectsLevel.LOW -> R.string.effects_low
    EffectsLevel.MEDIUM -> R.string.effects_medium
    EffectsLevel.HIGH -> R.string.effects_high
}

private fun levelBody(level: EffectsLevel): Int = when (level) {
    EffectsLevel.LOW -> R.string.effects_low_body
    EffectsLevel.MEDIUM -> R.string.effects_medium_body
    EffectsLevel.HIGH -> R.string.effects_high_body
}

private fun gb(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

private fun ghz(mhz: Int): String = String.format(Locale.getDefault(), "%.1f", mhz / 1000.0)
