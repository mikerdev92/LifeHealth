package com.health.lifeplus.ui.onboarding

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

val ProfileFormInk = Color(0xFF2C241C)
val ProfileFormMuted = Color(0xFF8A7B70)
val ProfileFormSun = Color(0xFFF2B35A)
val ProfileFormField = Color(0xFFF4F1EE)
val ProfileFormTrack = Color(0xFFE7E1DB)
private val PickerItemHeight = 44.dp
private val DarkFormField = Color(0xFF2A2440)
private val DarkFormBand = Color(0xFF3A3454)

/** When true, profile fields follow the dark theme. Onboarding leaves this false. */
val LocalProfileFormOnDark = staticCompositionLocalOf { false }

@Composable
private fun formInk(): Color =
    if (LocalProfileFormOnDark.current) LocalLifePlusColors.current.ink else ProfileFormInk

@Composable
private fun formMuted(): Color =
    if (LocalProfileFormOnDark.current) LocalLifePlusColors.current.muted else ProfileFormMuted

@Composable
private fun formField(): Color =
    if (LocalProfileFormOnDark.current) DarkFormField else ProfileFormField

@Composable
private fun formBand(): Color =
    if (LocalProfileFormOnDark.current) DarkFormBand else Color.White.copy(alpha = 0.7f)

@Composable
fun ProfileNameStep(name: String, onName: (String) -> Unit) {
    val ink = formInk()
    LifeText(
        stringResource(R.string.profile_create_name_title),
        LifePlusType.title,
        color = ink,
        modifier = Modifier.semantics { heading() },
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(formField())
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
        BasicTextField(
            value = name,
            onValueChange = onName,
            textStyle = LifePlusType.title.copy(color = ink),
            cursorBrush = SolidColor(ink),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box {
                    if (name.isEmpty()) {
                        LifeText(stringResource(R.string.profile_edit_name), LifePlusType.title, color = formMuted())
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
fun ProfileBirthdayStep(
    year: Int,
    month: Int,
    day: Int,
    onYear: (Int) -> Unit,
    onMonth: (Int) -> Unit,
    onDay: (Int) -> Unit,
) {
    val locale = Locale.getDefault()
    val years = remember {
        (OnboardingViewModel.BIRTH_YEAR_MIN..OnboardingViewModel.BIRTH_YEAR_MAX).toList()
    }
    val months = remember { (1..12).toList() }
    val days = remember { (1..31).toList() }
    val ink = formInk()
    val muted = formMuted()
    val band = formBand()
    LifeText(
        stringResource(R.string.profile_create_birthday_title),
        LifePlusType.title,
        color = ink,
        modifier = Modifier.semantics { heading() },
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(formField())
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberWheelPicker(
            values = years,
            selected = year,
            onSelected = onYear,
            labelOf = { it.toString() },
            caption = stringResource(R.string.profile_create_year),
            modifier = Modifier.weight(1f),
            valueColor = ink,
            bandColor = band,
            captionColor = muted,
        )
        NumberWheelPicker(
            values = months,
            selected = month,
            onSelected = onMonth,
            labelOf = { Month.of(it).getDisplayName(TextStyle.SHORT, locale) },
            caption = stringResource(R.string.profile_create_month),
            modifier = Modifier.weight(1f),
            valueColor = ink,
            bandColor = band,
            captionColor = muted,
        )
        NumberWheelPicker(
            values = days,
            selected = day,
            onSelected = onDay,
            labelOf = { it.toString() },
            caption = stringResource(R.string.profile_create_day),
            modifier = Modifier.weight(1f),
            valueColor = ink,
            bandColor = band,
            captionColor = muted,
        )
    }
}

@Composable
fun ProfileGenderStep(selected: String?, onSelect: (String) -> Unit) {
    val ink = formInk()
    LifeText(
        stringResource(R.string.profile_create_gender_title),
        LifePlusType.title,
        color = ink,
        modifier = Modifier.semantics { heading() },
    )
    listOf(
        Triple("female", R.string.profile_gender_female, R.drawable.gender_female),
        Triple("male", R.string.profile_gender_male, R.drawable.gender_male),
        Triple("other", R.string.profile_gender_other, R.drawable.gender_other),
    ).forEach { (key, labelRes, imageRes) ->
        val chosen = selected == key
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(if (chosen) ProfileFormSun.copy(alpha = 0.28f) else formField())
                .then(
                    if (chosen) Modifier.border(2.dp, ProfileFormSun, RoundedCornerShape(18.dp))
                    else Modifier,
                )
                .clickable { onSelect(key) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = stringResource(labelRes),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
            )
            LifeText(stringResource(labelRes), LifePlusType.label, color = ink)
        }
    }
}

@Composable
fun ProfileMeasureStep(
    title: String,
    unit: String,
    values: List<Int>,
    selected: Int,
    onSelected: (Int) -> Unit,
) {
    val ink = formInk()
    val muted = formMuted()
    LifeText(title, LifePlusType.title, color = ink, modifier = Modifier.semantics { heading() })
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(formField())
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberWheelPicker(
                values = values,
                selected = selected,
                onSelected = onSelected,
                modifier = Modifier.width(120.dp),
                valueColor = ink,
                bandColor = formBand(),
                captionColor = muted,
            )
            LifeText(unit, LifePlusType.section, color = muted, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
fun ProfileBloodStep(selected: String?, onSelect: (String) -> Unit) {
    LifeText(
        stringResource(R.string.profile_create_blood_title),
        LifePlusType.title,
        color = formInk(),
        modifier = Modifier.semantics { heading() },
    )
    val types = listOf("A", "B", "AB", "O")
    val ink = formInk()
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        types.forEach { type ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected == type) ProfileFormSun else formField())
                    .clickable { onSelect(type) }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                LifeText(type, LifePlusType.label, color = if (selected == type) ProfileFormInk else ink)
            }
        }
    }
}

@Composable
fun ProfileUnitsStep(metric: Boolean, onMetric: (Boolean) -> Unit) {
    LifeText(
        stringResource(R.string.profile_edit_units),
        LifePlusType.title,
        color = formInk(),
        modifier = Modifier.semantics { heading() },
    )
    val ink = formInk()
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(true to R.string.units_metric, false to R.string.units_imperial).forEach { (value, labelRes) ->
            val chosen = metric == value
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (chosen) ProfileFormSun else formField())
                    .clickable { onMetric(value) }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                LifeText(
                    stringResource(labelRes),
                    LifePlusType.label,
                    color = if (chosen) ProfileFormInk else ink,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberWheelPicker(
    values: List<Int>,
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelOf: (Int) -> String = { it.toString() },
    caption: String? = null,
    visibleCount: Int = 5,
    itemHeight: androidx.compose.ui.unit.Dp = PickerItemHeight,
    valueColor: Color = ProfileFormInk,
    bandColor: Color = Color.White.copy(alpha = 0.7f),
    captionColor: Color = ProfileFormMuted,
) {
    val rows = visibleCount.coerceAtLeast(3).let { if (it % 2 == 0) it + 1 else it }
    val itemHeightPx = with(LocalDensity.current) { itemHeight.toPx() }
    val listHeight = itemHeight * rows
    val selectedIndex = values.indexOf(selected).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(selected, values) {
        val index = values.indexOf(selected).coerceAtLeast(0)
        if (listState.firstVisibleItemIndex != index || listState.firstVisibleItemScrollOffset != 0) {
            listState.scrollToItem(index)
        }
    }
    LaunchedEffect(listState, values) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val center = listState.firstVisibleItemIndex +
                    if (listState.firstVisibleItemScrollOffset > itemHeightPx / 2f) 1 else 0
                val index = center.coerceIn(0, values.lastIndex)
                val value = values[index]
                if (value != selected) onSelected(value)
            }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        caption?.let {
            LifeText(it, LifePlusType.caption, color = captionColor, modifier = Modifier.padding(bottom = 4.dp))
        }
        Box(
            Modifier
                .height(listHeight)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bandColor),
            )
            LazyColumn(
                state = listState,
                flingBehavior = fling,
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    vertical = itemHeight * ((rows - 1) / 2),
                ),
            ) {
                itemsIndexed(values, key = { _, value -> value }) { index, value ->
                    val distance = abs(
                        (listState.firstVisibleItemIndex - index) +
                            listState.firstVisibleItemScrollOffset / itemHeightPx,
                    )
                    val alpha = (1f - distance * 0.28f).coerceIn(0.28f, 1f)
                    val scale = (1f - distance * 0.08f).coerceIn(0.86f, 1f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = scale
                                scaleY = scale
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LifeText(labelOf(value), LifePlusType.label, color = valueColor)
                    }
                }
            }
        }
    }
}
