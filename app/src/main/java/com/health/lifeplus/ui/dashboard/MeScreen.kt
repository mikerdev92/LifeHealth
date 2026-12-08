package com.health.lifeplus.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.me.AppearanceScreen
import com.health.lifeplus.ui.me.BackupScreen
import com.health.lifeplus.ui.me.ProfilesScreen
import com.health.lifeplus.ui.me.RemindersScreen
import com.health.lifeplus.ui.me.SecurityScreen
import com.health.lifeplus.ui.me.WidgetDesignerMeScreen
import com.health.lifeplus.ui.item.EditItemScreen
import com.health.lifeplus.ui.profile.ProfileEditScreen
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

private enum class MeDestination {
    Root,
    Habits,
    Appearance,
    Reminders,
    Profiles,
    Backup,
    Security,
    WidgetDesigner,
    ProfileEdit,
    EditItem,
}

@Composable
fun MeScreen() {
    var destName by rememberSaveable { mutableStateOf(MeDestination.Root.name) }
    var editItemId by rememberSaveable { mutableStateOf(0L) }
    val dest = MeDestination.valueOf(destName)
    when (dest) {
        MeDestination.Habits -> {
            Box(Modifier.fillMaxSize()) {
                HabitsScreen(onEditItem = { id ->
                    editItemId = id
                    destName = MeDestination.EditItem.name
                })
                NoteActionChip(
                    label = stringResource(R.string.back),
                    onClick = { destName = MeDestination.Root.name },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 16.dp, top = 8.dp),
                )
            }
        }
        MeDestination.Appearance -> AppearanceScreen(onBack = { destName = MeDestination.Root.name })
        MeDestination.Reminders -> RemindersScreen(onBack = { destName = MeDestination.Root.name })
        MeDestination.Profiles -> ProfilesScreen(
            onBack = { destName = MeDestination.Root.name },
            onEditActive = { destName = MeDestination.ProfileEdit.name },
        )
        MeDestination.ProfileEdit -> ProfileEditScreen(onBack = { destName = MeDestination.Profiles.name })
        MeDestination.WidgetDesigner -> WidgetDesignerMeScreen(onBack = { destName = MeDestination.Root.name })
        MeDestination.EditItem -> EditItemScreen(
            itemId = editItemId,
            onBack = { destName = MeDestination.Habits.name },
        )
        MeDestination.Backup -> BackupScreen(onBack = { destName = MeDestination.Root.name })
        MeDestination.Security -> SecurityScreen(onBack = { destName = MeDestination.Root.name })
        MeDestination.Root -> MeRoot(onNavigate = { destName = it.name })
    }
}

@Composable
private fun MeRoot(onNavigate: (MeDestination) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = DashboardBarClearance),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(
                stringResource(R.string.me_title),
                LifePlusType.title,
                modifier = Modifier.semantics { heading() },
            )
            LifeText(stringResource(R.string.me_intro), LifePlusType.body, muted = true)
            MeRow(
                icon = "person",
                title = stringResource(R.string.me_profile),
                body = stringResource(R.string.me_profile_body),
                index = 0,
                onClick = { onNavigate(MeDestination.Profiles) },
            )
            MeRow(
                icon = "spark",
                title = stringResource(R.string.add_habits),
                body = stringResource(R.string.habits_manage_body),
                index = 1,
                onClick = { onNavigate(MeDestination.Habits) },
            )
            MeRow(
                icon = "settings",
                title = stringResource(R.string.me_appearance),
                body = stringResource(R.string.me_appearance_body),
                index = 2,
                onClick = { onNavigate(MeDestination.Appearance) },
            )
            MeRow(
                icon = "clock",
                title = stringResource(R.string.me_reminders),
                body = stringResource(R.string.me_reminders_body),
                index = 3,
                onClick = { onNavigate(MeDestination.Reminders) },
            )
            MeRow(
                icon = "leaf",
                title = stringResource(R.string.me_widgets),
                body = stringResource(R.string.me_widgets_body),
                index = 4,
                onClick = { onNavigate(MeDestination.WidgetDesigner) },
            )
            MeRow(
                icon = "check",
                title = stringResource(R.string.me_privacy),
                body = stringResource(R.string.me_privacy_body),
                index = 5,
                onClick = { onNavigate(MeDestination.Security) },
            )
            MeRow(
                icon = "settings",
                title = stringResource(R.string.backup_title),
                body = stringResource(R.string.backup_body),
                index = 6,
                onClick = { onNavigate(MeDestination.Backup) },
            )
            Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp).riseIn(6)) {
                LifeText(stringResource(R.string.me_privacy_notice_title), LifePlusType.section)
                LifeText(
                    stringResource(R.string.me_privacy_notice_body),
                    LifePlusType.body,
                    muted = true,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun MeRow(
    icon: String,
    title: String,
    body: String,
    index: Int,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp)
            .riseIn(index),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandIcon(icon, Modifier.size(28.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(title, LifePlusType.section)
            LifeText(body, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 4.dp))
        }
        if (onClick != null) {
            LifeText("›", LifePlusType.section, color = colors.sun)
        }
    }
}

@Composable
private fun NoteActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompactChip(label = label, filled = false, onClick = onClick, modifier = modifier)
}