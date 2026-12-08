package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.WriteUndo
import com.health.lifeplus.domain.PresentedEntry
import com.health.lifeplus.domain.PresentedFeature
import com.health.lifeplus.domain.PresentedItem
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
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
)

sealed interface TodayEvent {
    data object PreviousDay : TodayEvent
    data object NextDay : TodayEvent
    data object JumpToToday : TodayEvent
    data class Increase(val id: Long) : TodayEvent
    data class Decrease(val id: Long) : TodayEvent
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
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val profileId = MutableStateFlow<Long?>(null)
    private val day = MutableStateFlow(clock.today())
    private val chrome = MutableStateFlow(Chrome())
    private val writeLock = Mutex()
    private var undoJob: Job? = null

    val uiState: StateFlow<TodayUiState> = combine(
        profileId.filterNotNull().flatMapLatest { id ->
            day.flatMapLatest { date ->
                repository.observe(id, date).map { snapshot -> snapshot }
            }
        },
        chrome,
    ) { snapshot, overlay ->
        toUi(snapshot, overlay)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    init {
        viewModelScope.launch {
            profileId.value = repository.ensureSeeded()
        }
    }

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
            }
            is TodayEvent.Increase -> {
                val date = day.value
                write(UndoKind.ENTRY) { id -> repository.applyStep(id, event.id, date, 1) }
            }
            is TodayEvent.Decrease -> {
                val date = day.value
                write(UndoKind.ENTRY) { id -> repository.applyStep(id, event.id, date, -1) }
            }
            is TodayEvent.OpenQuickAdd -> chrome.update {
                it.copy(quickAddOpen = true, quickAddItemId = event.itemId ?: it.quickAddItemId, editorId = null)
            }
            TodayEvent.CloseQuickAdd -> chrome.update { it.copy(quickAddOpen = false) }
            is TodayEvent.SelectQuickItem -> chrome.update { it.copy(quickAddItemId = event.itemId) }
            is TodayEvent.LogAmount -> {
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
        }
    }

    private fun write(kind: UndoKind, block: suspend (Long) -> WriteUndo?) {
        viewModelScope.launch {
            writeLock.withLock {
                val id = profileId.value ?: return@withLock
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
        chrome.update { it.copy(quickAddOpen = false, editorId = null) }
    }

    private fun toUi(snapshot: com.health.lifeplus.domain.DashboardSnapshot, overlay: Chrome): TodayUiState {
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
            items = presentation.items,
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
        )
    }

    private data class Chrome(
        val quickAddOpen: Boolean = false,
        val quickAddItemId: Long? = null,
        val editorId: Long? = null,
        val undo: WriteUndo? = null,
        val undoKind: UndoKind? = null,
    )

    private companion object {
        const val UNDO_VISIBLE_MS = 6_000L
    }
}
