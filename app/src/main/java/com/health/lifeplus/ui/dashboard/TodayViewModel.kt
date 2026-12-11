package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.PhoneActivitySyncRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.SessionsRepository
import com.health.lifeplus.data.StepSyncRepository
import com.health.lifeplus.data.WriteUndo
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.PresentedEntry
import com.health.lifeplus.domain.PresentedFeature
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.domain.TrackingCategoryOrder
import com.health.lifeplus.domain.formatPlain
import com.health.lifeplus.domain.model.UndoKind
import com.health.lifeplus.domain.presentToday
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditorUi(
    val recordId: Long,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val initialValue: String,
    val decimals: Int,
)

data class SessionConfirmUi(
    val sessionId: Long,
    val itemTitle: String,
)

data class TodayUiState(
    val loading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(),
    val isToday: Boolean = true,
    val isYesterday: Boolean = false,
    val items: List<PresentedItem> = emptyList(),
    val water: PresentedFeature? = null,
    val coffee: PresentedFeature? = null,
    val steps: PresentedFeature? = null,
    val sleep: PresentedFeature? = null,
    val timeline: List<PresentedEntry> = emptyList(),
    val noteText: String? = null,
    val noteStamp: String? = null,
    val quickAddOpen: Boolean = false,
    val quickAddItemId: Long? = null,
    val editor: EditorUi? = null,
    val undoKind: UndoKind? = null,
    val sessionConfirms: List<SessionConfirmUi> = emptyList(),
    val sessionMessage: String? = null,
    val categoryOrder: List<String> = TrackingCategoryOrder,
)

sealed interface TodayEvent {
    data object PreviousDay : TodayEvent
    data object NextDay : TodayEvent
    data object JumpToToday : TodayEvent
    data class Increase(val id: Long) : TodayEvent
    data class Decrease(val id: Long) : TodayEvent
    data class ToggleSession(val id: Long) : TodayEvent
    data class OpenQuickAdd(val itemId: Long?) : TodayEvent
    data object CloseQuickAdd : TodayEvent
    data class SelectQuickItem(val itemId: Long) : TodayEvent
    data class LogAmount(val itemId: Long, val amount: Double) : TodayEvent
    data class OpenEditor(val recordId: Long) : TodayEvent
    data object CloseEditor : TodayEvent
    data class SaveEditor(val value: Double) : TodayEvent
    data class DeleteRecord(val recordId: Long) : TodayEvent
    data class SaveNote(val text: String) : TodayEvent
    data object Undo : TodayEvent
    data object DismissUndo : TodayEvent
    data object DismissTransient : TodayEvent
    data class ConfirmSession(val sessionId: Long, val accept: Boolean) : TodayEvent
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val sessionsRepository: SessionsRepository,
    private val phoneActivitySyncRepository: PhoneActivitySyncRepository,
    private val stepSyncRepository: StepSyncRepository,
    private val preferences: PreferencesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val day = MutableStateFlow(clock.today())
    private val chrome = MutableStateFlow(Chrome())
    private val writeLock = Mutex()
    private var undoJob: Job? = null

    init {
        refreshDeviceMetrics()
    }

    val uiState: StateFlow<TodayUiState> = profilesRepository.activeProfileId.flatMapLatest { profileId ->
        combine(
            day.flatMapLatest { date -> repository.observe(profileId, date) },
            sessionsRepository.observeActive(profileId),
            sessionsRepository.observeNeedsConfirmation(profileId),
            chrome,
            preferences.observeHabitCategoryOrder(profileId),
        ) { snapshot, sessions, pending, overlay, categoryOrder ->
            val activeIds = sessions.map { it.itemId }.toSet()
            toUi(snapshot, overlay, activeIds, pending, categoryOrder)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun onEvent(event: TodayEvent) {
        when (event) {
            TodayEvent.PreviousDay -> {
                closeTransient()
                day.update { it.minusDays(1) }
            }
            TodayEvent.NextDay -> {
                val today = clock.today()
                if (day.value < today) {
                    closeTransient()
                    day.update { it.plusDays(1) }
                }
            }
            TodayEvent.JumpToToday -> {
                closeTransient()
                day.value = clock.today()
                refreshDeviceMetrics()
            }
            is TodayEvent.Increase -> {
                if (isAutoTracked(event.id)) return
                val date = day.value
                write(UndoKind.ENTRY) { id -> repository.applyStep(id, event.id, date, 1) }
            }
            is TodayEvent.Decrease -> {
                if (isAutoTracked(event.id)) return
                val date = day.value
                write(UndoKind.ENTRY) { id -> repository.applyStep(id, event.id, date, -1) }
            }
            is TodayEvent.ToggleSession -> {
                if (isAutoTracked(event.id)) return
                viewModelScope.launch {
                    val profileId = profilesRepository.ensureActiveProfile()
                    val active = sessionsRepository.activeSession(profileId, event.id)
                    val result = if (active != null) {
                        sessionsRepository.stopSession(profileId, event.id)
                    } else {
                        sessionsRepository.startSession(profileId, event.id)
                    }
                    if (result.isFailure) {
                        chrome.update { it.copy(sessionMessage = SESSION_OVERLAP_MESSAGE) }
                    }
                }
            }
            is TodayEvent.OpenQuickAdd -> {
                val requested = event.itemId
                if (requested != null && isAutoTracked(requested)) return
                chrome.update {
                    it.copy(quickAddOpen = true, quickAddItemId = requested ?: it.quickAddItemId, editorId = null)
                }
            }
            TodayEvent.CloseQuickAdd -> chrome.update { it.copy(quickAddOpen = false) }
            is TodayEvent.SelectQuickItem -> {
                if (isAutoTracked(event.itemId)) return
                chrome.update { it.copy(quickAddItemId = event.itemId) }
            }
            is TodayEvent.LogAmount -> {
                if (isAutoTracked(event.itemId)) return
                val date = day.value
                write(UndoKind.ENTRY) { id -> repository.logAmount(id, event.itemId, date, event.amount) }
            }
            is TodayEvent.OpenEditor -> chrome.update { it.copy(editorId = event.recordId, quickAddOpen = false) }
            TodayEvent.CloseEditor -> chrome.update { it.copy(editorId = null) }
            is TodayEvent.SaveEditor -> {
                val recordId = chrome.value.editorId ?: return
                write(UndoKind.EDIT) { repository.updateRecord(recordId, event.value) }
                chrome.update { it.copy(editorId = null) }
            }
            is TodayEvent.DeleteRecord -> {
                chrome.update { it.copy(editorId = null) }
                write(UndoKind.DELETE) { repository.deleteRecord(event.recordId) }
            }
            is TodayEvent.SaveNote -> {
                val date = day.value
                write(UndoKind.NOTE) { id -> repository.saveNote(id, date, event.text) }
            }
            TodayEvent.Undo -> undo()
            TodayEvent.DismissUndo -> {
                undoJob?.cancel()
                chrome.update { it.copy(undo = null, undoKind = null) }
            }
            TodayEvent.DismissTransient -> closeTransient()
            is TodayEvent.ConfirmSession -> {
                viewModelScope.launch {
                    sessionsRepository.confirmSession(event.sessionId, event.accept)
                }
            }
        }
    }

    fun refreshDeviceMetrics() {
        viewModelScope.launch {
            runCatching {
                profilesRepository.ensureCatalogItems()
                stepSyncRepository.syncTodayIfPossible()
                phoneActivitySyncRepository.syncTodayIfPossible()
            }
        }
    }

    private fun isAutoTracked(itemId: Long): Boolean =
        uiState.value.items.any { it.id == itemId && it.autoTracked }

    private fun write(kind: UndoKind, block: suspend (Long) -> WriteUndo?) {
        viewModelScope.launch {
            writeLock.withLock {
                val id = profilesRepository.ensureActiveProfile()
                val undo = block(id) ?: return@withLock
                offerUndo(undo, kind)
            }
        }
    }

    private fun undo() {
        val action = chrome.value.undo ?: return
        undoJob?.cancel()
        chrome.update { it.copy(undo = null, undoKind = null) }
        viewModelScope.launch {
            writeLock.withLock { repository.undo(action) }
        }
    }

    private fun offerUndo(undo: WriteUndo, kind: UndoKind) {
        undoJob?.cancel()
        chrome.update { it.copy(undo = undo, undoKind = kind) }
        undoJob = viewModelScope.launch {
            delay(UNDO_VISIBLE_MS)
            chrome.update { current ->
                if (current.undo == undo) current.copy(undo = null, undoKind = null) else current
            }
        }
    }

    private fun closeTransient() {
        chrome.update { it.copy(quickAddOpen = false, editorId = null, sessionMessage = null) }
    }

    private fun toUi(
        snapshot: com.health.lifeplus.domain.DashboardSnapshot,
        overlay: Chrome,
        activeSessionItemIds: Set<Long>,
        pendingSessions: List<com.health.lifeplus.data.local.SessionEntity>,
        categoryOrder: List<String>,
    ): TodayUiState {
        val locale = Locale.getDefault()
        val presentation = presentToday(snapshot, locale)
        val today = clock.today()
        val editorRecord = overlay.editorId?.let { id -> snapshot.records.find { it.id == id } }
        val editorItem = editorRecord?.let { record -> snapshot.items.find { it.id == record.itemId } }
        return TodayUiState(
            loading = false,
            selectedDate = snapshot.date,
            isToday = snapshot.date == today,
            isYesterday = snapshot.date == today.minusDays(1),
            items = presentation.items.map { item ->
                item.copy(sessionActive = item.id in activeSessionItemIds)
            },
            water = presentation.water,
            coffee = presentation.coffee,
            steps = presentation.steps,
            sleep = presentation.sleep,
            timeline = presentation.timeline,
            noteText = presentation.noteText,
            noteStamp = presentation.noteStamp,
            quickAddOpen = overlay.quickAddOpen,
            quickAddItemId = overlay.quickAddItemId,
            editor = if (editorRecord != null && editorItem != null) {
                EditorUi(
                    recordId = editorRecord.id,
                    title = editorItem.title,
                    iconKey = editorItem.iconKey,
                    colorKey = editorItem.colorKey,
                    initialValue = formatPlain(editorRecord.value, editorItem.decimals, locale),
                    decimals = editorItem.decimals,
                )
            } else {
                null
            },
            undoKind = overlay.undoKind,
            sessionConfirms = pendingSessions.map { session ->
                val title = snapshot.items.find { it.id == session.itemId }?.title ?: com.health.lifeplus.domain.Labels.text("session", "Session")
                SessionConfirmUi(sessionId = session.id, itemTitle = title)
            },
            sessionMessage = overlay.sessionMessage,
            categoryOrder = categoryOrder,
        )
    }

    private data class Chrome(
        val quickAddOpen: Boolean = false,
        val quickAddItemId: Long? = null,
        val editorId: Long? = null,
        val undo: WriteUndo? = null,
        val undoKind: UndoKind? = null,
        val sessionMessage: String? = null,
    )

    private companion object {
        const val UNDO_VISIBLE_MS = 6_000L
        const val SESSION_OVERLAP_MESSAGE = "overlap"
    }
}
