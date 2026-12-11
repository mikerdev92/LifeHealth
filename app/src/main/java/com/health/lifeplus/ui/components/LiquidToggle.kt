package com.health.lifeplus.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors

/**
 * Switch built from the liquid glass button lens: a glass capsule track (accent-tinted
 * when on) with a white thumb that springs across. [onCheckedChange] null means the
 * surrounding row handles the tap and the switch only shows the state.
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalLifePlusColors.current
    val motion = rememberMotionEnabled()
    val travel by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (motion) spring(dampingRatio = 0.62f, stiffness = 520f) else spring(stiffness = 100_000f),
        label = "liquidToggle",
    )
    val trackWidth = 48.dp
    val thumb = 22.dp
    val inset = 3.dp
    Box(
        modifier
            .size(width = trackWidth, height = 28.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .liquidButton(RoundedCornerShape(14.dp), accent = if (checked) colors.sun else null)
            .then(
                if (onCheckedChange != null) {
                    Modifier.clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
                } else {
                    Modifier
                },
            )
            .semantics { stateDescription = if (checked) com.health.lifeplus.domain.Labels.text("on", "On") else com.health.lifeplus.domain.Labels.text("off", "Off") }
            .padding(inset),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = (trackWidth - thumb - inset * 2) * travel)
                .size(thumb)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.94f)),
        )
    }
}
