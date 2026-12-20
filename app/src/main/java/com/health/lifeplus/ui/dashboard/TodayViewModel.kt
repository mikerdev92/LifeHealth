package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.PhoneActivitySyncRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.SessionsRepository
import com.health.lifeplus.data.StepSyncRepository
import com.health.lifeplus.data.RecordWrite
import com.health.lifeplus.data.WriteUndo
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.Labels
import com.health.lifeplus.domain.PresentedEntry
import com.health.lifeplus.domain.PresentedFeature
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.domain.TrackingCategoryOrder
import com.health.lifeplus.domain.formatPlain
import com.health.lifeplus.domain.model.UndoKind
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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
    private var undoJob: Job? = null

    /**
     * Home's one in-memory copy of habits + the day's records. Every read and write of it
     * happens on a worker thread under [storeLock]; +/- patch it instead of reloading.
     */
    private val store = HomeStore(repository::dashRecord, repository::dashNote)
    private val storeLock = Mutex()
    private val home = MutableStateFlow<HomeData?>(null)

    init {
        viewModelScope.launch(Dispatchers.Default) { loadAndWatch() }
        refreshDeviceMetrics()
    }

    private val sessionsFlow = profilesRepository.activeProfileId.flatMapLatest { sessionsRepository.observeActive(it) }
    private val pendingFlow = profilesRepository.activeProfileId.flatMapLatest {
        sessionsRepository.observeNeedsConfirmation(it)
    }
    private val categoryOrderFlow = profilesRepository.activeProfileId.flatMapLatest {
        preferences.observeHabitCategoryOrder(it)
    }

    val uiState: StateFlow<TodayUiState> = combine(
        home.filterNotNull(),
        sessionsFlow,
        pendingFlow,
        chrome,
        categoryOrderFlow,
    ) { data, sessions, pending, overlay, categoryOrder ->
        val activeIds = sessions.map { it.itemId }.toSet()
        toUi(data, overlay, activeIds, pending, categoryOrder)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    /**
     * Loads habits once per profile and records once per day, then only listens:
     * habits/note rows change rarely; for records just a fingerprint is watched, and the day is
     * re-read only when it no longer matches the copy (a widget tap, a sync, a timer).
     */
    private suspend fun loadAndWatch() {
        profilesRepository.activeProfileId.collectLatest { profileId ->
            storeLock.withLock {
                store.reset(profileId)
                home.value = null
            }
            coroutineScope {
                launch {
                    repository.observeStatsItems(profileId).collect { items ->
                        storeLock.withLock {
                            store.setItems(items, Locale.getDefault())
                            publish()
                        }
                    }
                }
                day.collectLatest { date -> watchDay(profileId, date) }
            }
        }
    }

    private suspend fun watchDay(profileId: Long, date: LocalDate) {
        storeLock.withLock {
            store.setDay(date, repository.dayRecords(profileId, date), repository.dayNote(profileId, date))
            publish()
        }
        coroutineScope {
            launch {
                repository.observeDayNote(profileId, date).collect { note ->
                    storeLock.withLock { if (store.setNote(note)) publish() }
                }
            }
            repository.observeDaySignature(profileId, date).collect { signature ->
                storeLock.withLock {
                    if (!store.matches(signature)) {
                        store.replaceRecords(repository.dayRecords(profileId, date))
                        publish()
                    }
                }
            }
        }
    }

    /** Call with [storeLock] held. */
    private fun publish() {
        home.value = store.snapshot()
    }

    private var shellOpenedBefore = false

    /** This model outlives the lock screen: after unlocking, start on today with sheets closed. */
    fun onShellOpened() {
        if (shellOpenedBefore) onEvent(TodayEvent.JumpToToday)
        shellOpenedBefore = true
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
                refreshDeviceMetrics()
            }
            is TodayEvent.Increase -> {
                if (isAutoTracked(event.id)) return
                write(UndoKind.ENTRY) { profileId, date ->
                    val item = store.item(event.id) ?: return@write null
                    repository.applyStep(profileId, item, date, store.recordsFor(item.id), 1)
                }
            }
            is TodayEvent.Decrease -> {
                if (isAutoTracked(event.id)) return
                write(UndoKind.ENTRY) { profileId, date ->
                    val item = store.item(event.id) ?: return@write null
                    repository.applyStep(profileId, item, date, store.recordsFor(item.id), -1)
                }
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
                write(UndoKind.ENTRY) { profileId, date ->
                    val item = store.item(event.itemId) ?: return@write null
                    repository.logAmount(profileId, item, date, store.recordsFor(item.id), event.amount)
                }
            }
            is TodayEvent.OpenEditor -> chrome.update { it.copy(editorId = event.recordId, quickAddOpen = false) }
            TodayEvent.CloseEditor -> chrome.update { it.copy(editorId = null) }
            is TodayEvent.SaveEditor -> {
                val recordId = chrome.value.editorId ?: return
                write(UndoKind.EDIT) { _, _ ->
                    val record = store.record(recordId) ?: return@write null
                    val item = store.item(record.itemId) ?: return@write null
                    repository.updateRecord(record, item, store.recordsFor(item.id), event.value)
                }
                chrome.update { it.copy(editorId = null) }
            }
            is TodayEvent.DeleteRecord -> {
                chrome.update { it.copy(editorId = null) }
                write(UndoKind.DELETE) { _, _ ->
                    val record = store.record(event.recordId) ?: return@write null
                    val item = store.item(record.itemId) ?: return@write null
                    repository.deleteRecord(record, item, store.recordsFor(item.id))
                }
            }
            is TodayEvent.SaveNote -> {
                val date = day.value
                viewModelScope.launch {
                    val undo = withContext(Dispatchers.Default) {
                        runCatching {
                            val profileId = profilesRepository.ensureActiveProfile()
                            repository.saveNote(profileId, date, event.text)
                        }.getOrNull()
                    }
                    if (undo != null) offerUndo(undo, UndoKind.NOTE)
                }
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
        // Call log, usage stats and the step sensor are read on a worker thread.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                profilesRepository.ensureCatalogItems()
                stepSyncRepository.syncTodayIfPossible()
                phoneActivitySyncRepository.syncTodayIfPossible()
            }
        }
    }

    private fun isAutoTracked(itemId: Long): Boolean =
        uiState.value.items.any { it.id == itemId && it.autoTracked }

    /**
     * Runs one record write on a worker thread against the in-memory day: the database is
     * written, then only the changed habit is re-presented (no reload).
     */
    private fun write(kind: UndoKind, block: suspend (profileId: Long, date: LocalDate) -> RecordWrite?) {
        viewModelScope.launch {
            val undo = withContext(Dispatchers.Default) {
                storeLock.withLock {
                    val date = store.date ?: return@withLock null
                    val result = runCatching { block(store.profileId, date) }
                        .onFailure { resyncLocked() }
                        .getOrNull() ?: return@withLock null
                    store.apply(result.change)
                    publish()
                    result.undo
                }
            }
            if (undo != null) offerUndo(undo, kind)
        }
    }

    private fun undo() {
        val action = chrome.value.undo ?: return
        undoJob?.cancel()
        chrome.update { it.copy(undo = null, undoKind = null) }
        viewModelScope.launch(Dispatchers.Default) {
            storeLock.withLock {
                runCatching { repository.undo(action) }
                    .onSuccess { change ->
                        if (change != null) {
                            store.apply(change)
                            publish()
                        }
                    }
                    .onFailure { resyncLocked() }
            }
        }
    }

    /** After a failed write, take the database's rows again. Call with [storeLock] held. */
    private suspend fun resyncLocked() {
        val date = store.date ?: return
        runCatching { store.replaceRecords(repository.dayRecords(store.profileId, date)) }
        publish()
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
        data: HomeData,
        overlay: Chrome,
        activeSessionItemIds: Set<Long>,
        pendingSessions: List<com.health.lifeplus.data.local.SessionEntity>,
        categoryOrder: List<String>,
    ): TodayUiState {
        val locale = Locale.getDefault()
        val today = clock.today()
        val editorRecord = overlay.editorId?.let { id -> data.records[id] }
        val editorItem = editorRecord?.let { record -> data.dashItems[record.itemId] }
        return TodayUiState(
            loading = false,
            selectedDate = data.date,
            isToday = data.date == today,
            isYesterday = data.date == today.minusDays(1),
            items = if (activeSessionItemIds.isEmpty()) {
                data.items
            } else {
                data.items.map { item ->
                    if (item.id in activeSessionItemIds) item.copy(sessionActive = true) else item
                }
            },
            water = data.water,
            coffee = data.coffee,
            steps = data.steps,
            sleep = data.sleep,
            timeline = data.timeline,
            noteText = data.noteText,
            noteStamp = data.noteStamp,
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
                val title = data.dashItems[session.itemId]?.title ?: Labels.text("session", "Session")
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
