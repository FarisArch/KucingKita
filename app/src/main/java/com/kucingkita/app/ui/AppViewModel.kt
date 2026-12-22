package com.kucingkita.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.kucingkita.app.MainActivity
import com.kucingkita.app.backup.*
import com.kucingkita.app.data.*
import com.kucingkita.app.location.Fix
import com.kucingkita.app.location.Loc
import com.kucingkita.app.reminder.cancelFeed
import com.kucingkita.app.reminder.cancelSpotFeed
import com.kucingkita.app.reminder.scheduleFeed
import com.kucingkita.app.reminder.scheduleSpotFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

enum class Mode { OWNED, STRAY }

enum class BackupWork { EXPORT, CHECK, RESTORE }

sealed interface BackupState {
    data object Idle : BackupState
    data class Working(val work: BackupWork) : BackupState
    data class ConfirmRestore(val createdAtMillis: Long) : BackupState
    data class Message(val title: String, val body: String) : BackupState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppViewModel(private val app: Application, private val state: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = CatRepository(AppDb.get(app))
    private val prefs = app.getSharedPreferences("kucingkita", 0)

    /* ---------- mod ---------- */
    private val _mode = MutableStateFlow(if (prefs.getString("mode", "owned") == "stray") Mode.STRAY else Mode.OWNED)
    val mode: StateFlow<Mode> = _mode
    fun setMode(m: Mode) {
        _mode.value = m
        prefs.edit().putString("mode", if (m == Mode.STRAY) "stray" else "owned").apply()
    }

    /** Berapa hari tanpa sighting dianggap "tak nampak" (boleh ubah di Profil). */
    private val _notSeenDays = MutableStateFlow(prefs.getInt("not_seen_days", 14))
    val notSeenDays: StateFlow<Int> = _notSeenDays
    fun setNotSeenDays(days: Int) {
        _notSeenDays.value = days
        prefs.edit().putInt("not_seen_days", days).apply()
    }

    /** Berapa hari tanpa rekod air dianggap "air tak dicatat" untuk spot perlu perhatian. */
    private val _waterStaleDays = MutableStateFlow(
        prefs.getInt("water_stale_days", DEFAULT_WATER_STALE_DAYS)
            .takeIf { it in WATER_STALE_DAY_OPTIONS } ?: DEFAULT_WATER_STALE_DAYS
    )
    val waterStaleDays: StateFlow<Int> = _waterStaleDays
    fun setWaterStaleDays(days: Int) {
        if (days !in WATER_STALE_DAY_OPTIONS) return
        _waterStaleDays.value = days
        prefs.edit().putInt("water_stale_days", days).apply()
    }

    /* ---------- kucing sendiri ---------- */
    val cats = repo.cats
    val selectedId = state.getStateFlow<Long?>("ownedId", null)
    val selected: StateFlow<Cat?> = combine(cats, selectedId) { l, id -> if (id == null) l.firstOrNull() else l.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun select(id: Long) { state["ownedId"] = id }

    val selFeedings = selected.flatMapLatest { c -> c?.let { repo.feedings(it.id) } ?: flowOf(emptyList()) }
    val selSchedules = selected.flatMapLatest { c -> c?.let { repo.schedules(it.id) } ?: flowOf(emptyList()) }
    val selWeights = selected.flatMapLatest { c -> c?.let { repo.weights(it.id) } ?: flowOf(emptyList()) }
    val selVets = selected.flatMapLatest { c -> c?.let { repo.vets(it.id) } ?: flowOf(emptyList()) }

    fun add(c: Cat) = viewModelScope.launch { select(repo.add(c)) }
    fun update(c: Cat) = viewModelScope.launch { repo.update(c) }
    fun remove(c: Cat) = viewModelScope.launch { repo.remove(c) }
    fun add(f: FeedingLog) = viewModelScope.launch { repo.add(f) }
    fun remove(f: FeedingLog) = viewModelScope.launch { repo.remove(f) }
    fun add(w: WeightLog) = viewModelScope.launch { repo.add(w) }
    fun remove(w: WeightLog) = viewModelScope.launch { repo.remove(w) }
    fun add(v: VetRecord) = viewModelScope.launch { repo.add(v) }
    fun remove(v: VetRecord) = viewModelScope.launch { repo.remove(v) }
    fun setDone(v: VetRecord, done: Boolean) = viewModelScope.launch { repo.setDone(v, done) }
    fun add(s: FeedingSchedule) = viewModelScope.launch {
        val id = repo.add(s)
        if (s.enabled) scheduleFeed(app, s.copy(id = id))
    }
    fun toggle(s: FeedingSchedule, on: Boolean) = viewModelScope.launch {
        repo.update(s.copy(enabled = on))
        if (on) scheduleFeed(app, s) else cancelFeed(app, s.id)
    }
    fun remove(s: FeedingSchedule) = viewModelScope.launch { cancelFeed(app, s.id); repo.remove(s) }

    /* ---------- kucing jalanan ---------- */
    val strays = repo.strays
    val spots = repo.spots
    val catSpots = repo.catSpots
    val allSightings = repo.allSightings()
    val allHealth = repo.allHealthNotes()
    val allStrayVets = repo.allStrayVets()
    val allSpotLogs = repo.allSpotLogs()
    val allSpotSchedules = repo.allSpotSchedules()
    val feedEvents = repo.feedEvents()
    val allParticipants = repo.allParticipants()
    val feedSessions = repo.feedSessions()
    val anySchedule: StateFlow<Boolean> = combine(repo.allSchedules(), repo.allSpotSchedules()) { owned, spots ->
        owned.any { it.enabled } || spots.any { it.enabled }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val localDay = flow {
        while (true) {
            val day = localDayAt(System.currentTimeMillis())
            emit(day)
            delay(minOf(15_000, day.endExclusive - day.now))
        }
    }
    val feedingToday = combine(feedSessions, localDay) { sessions, day ->
        dailyFeeding(sessions, day)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), DailyFeeding())

    private val strayId = state.getStateFlow<Long?>("strayId", null)
    val stray: StateFlow<StrayCat?> = combine(strays, strayId) { l, id -> l.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun selectStray(id: Long) { state["strayId"] = id }

    val selSightings = stray.flatMapLatest { s -> s?.let { repo.sightings(it.id) } ?: flowOf(emptyList()) }
    val selHealth = stray.flatMapLatest { s -> s?.let { repo.healthNotes(it.id) } ?: flowOf(emptyList()) }
    val selStrayVets = stray.flatMapLatest { s -> s?.let { repo.strayVets(it.id) } ?: flowOf(emptyList()) }
    val selCatFeeds = stray.flatMapLatest { s -> s?.let { repo.feedEventsForCat(it.id) } ?: flowOf(emptyList()) }
    val selCatParticipants = stray.flatMapLatest { s -> s?.let { repo.participantsForCat(it.id) } ?: flowOf(emptyList()) }
    val members = stray.flatMapLatest { s -> s?.let { repo.careMembers(it.id) } ?: flowOf(emptyList()) }
    val selStraySpots = combine(spots, catSpots, stray) { sp, cs, s ->
        if (s == null) emptyList() else sp.filter { p -> cs.any { it.strayId == s.id && it.spotId == p.id } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val selSpotIds = catSpots.map { list -> list }
    private val spotId = state.getStateFlow<Long?>("spotId", null)
    val spot: StateFlow<Spot?> = combine(spots, spotId) { l, id -> l.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun selectSpot(id: Long) { state["spotId"] = id }
    val selSpotSchedules = spot.flatMapLatest { s -> s?.let { repo.spotSchedules(it.id) } ?: flowOf(emptyList()) }
    val selSpotLogs = spot.flatMapLatest { s -> s?.let { repo.spotLogs(it.id) } ?: flowOf(emptyList()) }
    val selSpotFeeds = spot.flatMapLatest { s -> s?.let { repo.feedEventsForSpot(it.id) } ?: flowOf(emptyList()) }
    val selSpotSightings = spot.flatMapLatest { s -> s?.let { repo.sightingsForSpot(it.id) } ?: flowOf(emptyList()) }

    fun addStray(s: StrayCat, spotIds: List<Long>) = viewModelScope.launch {
        selectStray(repo.saveStrayWithSpots(s, spotIds))
    }
    fun updateStray(s: StrayCat, spotIds: List<Long>) = viewModelScope.launch { repo.saveStrayWithSpots(s, spotIds) }
    fun removeStray(s: StrayCat) = viewModelScope.launch { repo.remove(s) }

    fun addSpot(p: Spot): kotlinx.coroutines.Job = viewModelScope.launch { selectSpot(repo.add(p)) }
    fun updateSpot(p: Spot) = viewModelScope.launch { repo.update(p) }
    fun archiveSpot(p: Spot, archived: Boolean) = viewModelScope.launch {
        repo.update(p.copy(archived = archived))
        repo.spotSchedules(p.id).first().filter { it.enabled }.forEach { schedule ->
            if (archived) cancelSpotFeed(app, schedule.id) else scheduleSpotFeed(app, schedule)
        }
    }
    fun removeSpot(p: Spot) = viewModelScope.launch { repo.remove(p) }
    fun linkCatToSpot(strayId: Long, spotId: Long) = viewModelScope.launch { repo.add(CatSpot(strayId, spotId)) }
    fun unlinkCatFromSpot(strayId: Long, spotId: Long) = viewModelScope.launch { repo.removeCatSpot(strayId, spotId) }

    fun addSighting(s: Sighting) = viewModelScope.launch { repo.add(s) }
    fun updateSighting(s: Sighting) = viewModelScope.launch { repo.update(s) }
    fun removeSighting(s: Sighting) = viewModelScope.launch { repo.remove(s) }
    fun addHealth(h: HealthNote) = viewModelScope.launch { repo.add(h) }
    fun removeHealth(h: HealthNote) = viewModelScope.launch { repo.remove(h) }
    fun addStrayVet(v: StrayVetRecord) = viewModelScope.launch { repo.addStrayVet(v) }
    fun removeStrayVet(v: StrayVetRecord) = viewModelScope.launch { repo.removeStrayVet(v) }
    fun setStrayVetDone(v: StrayVetRecord, done: Boolean) = viewModelScope.launch { repo.setStrayVetDone(v, done) }
    fun addMember(m: CareMember) = viewModelScope.launch { repo.add(m) }
    fun removeMember(m: CareMember) = viewModelScope.launch { repo.remove(m) }
    fun addSpotLog(l: SpotLog) = viewModelScope.launch { repo.add(l) }
    fun removeSpotLog(l: SpotLog) = viewModelScope.launch { repo.remove(l) }

    /** Satu log = satu feed_event + peserta. Takkan berganda dalam sejarah/statistik. */
    suspend fun addFeed(event: FeedEvent, participants: List<FeedParticipant>) = repo.addFeed(event, participants)
    fun removeFeed(e: FeedEvent) = viewModelScope.launch { repo.deleteFeed(e) }
    fun setSpotCatFedToday(spotId: Long, strayId: Long, fed: Boolean) = viewModelScope.launch {
        val day = localDayAt(System.currentTimeMillis())
        repo.setSpotCatFedToday(spotId, strayId, fed, day.start, day.endExclusive, day.now)
    }

    fun addSpotSchedule(s: SpotSchedule) = viewModelScope.launch {
        val id = repo.add(s)
        if (s.enabled && repo.spotOnce(s.spotId)?.archived == false) scheduleSpotFeed(app, s.copy(id = id))
    }
    fun toggleSpotSchedule(s: SpotSchedule, on: Boolean) = viewModelScope.launch {
        repo.update(s.copy(enabled = on))
        if (on && repo.spotOnce(s.spotId)?.archived == false) scheduleSpotFeed(app, s) else cancelSpotFeed(app, s.id)
    }
    fun removeSpotSchedule(s: SpotSchedule) = viewModelScope.launch { cancelSpotFeed(app, s.id); repo.remove(s) }

    /* ---------- lokasi ---------- */
    suspend fun currentFix(timeoutMs: Long = 15_000): Fix? = Loc.current(app, timeoutMs)

    suspend fun storePhoto(uri: Uri): String? = withContext(Dispatchers.IO) { savePhoto(app, uri) }

    /* ---------- backup & pulih ---------- */
    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState
    private var stagedBackup: StagedBackup? = null

    fun exportBackup(uri: Uri) {
        if (_backupState.value is BackupState.Working) return
        _backupState.value = BackupState.Working(BackupWork.EXPORT)
        viewModelScope.launch {
            val outcome = BackupManager.export(app, uri)
            _backupState.value = when (outcome) {
                is ExportOutcome.Success -> {
                    val body = buildString {
                        append("Fail backup dah disimpan (${outcome.photoCount} gambar).")
                        if (outcome.missingPhotos > 0) {
                            append(" Ada ${outcome.missingPhotos} gambar yang dah hilang dari phone, jadi tak dimasukkan.")
                        }
                    }
                    BackupState.Message("Backup siap", body)
                }
                is ExportOutcome.Failure ->
                    BackupState.Message("Tak berjaya simpan backup", "Ada masalah masa simpan fail backup. Cuba lagi.")
            }
        }
    }

    fun stageImport(uri: Uri) {
        if (_backupState.value is BackupState.Working) return
        _backupState.value = BackupState.Working(BackupWork.CHECK)
        viewModelScope.launch {
            _backupState.value = when (val outcome = BackupManager.stageImport(app, uri)) {
                is StageOutcome.Ready -> {
                    stagedBackup = outcome.staged
                    BackupState.ConfirmRestore(outcome.staged.manifest.createdAtMillis)
                }
                is StageOutcome.Rejected -> BackupState.Message(
                    "Tak boleh pulih backup",
                    rejectionMessage(outcome.reason),
                )
            }
        }
    }

    fun cancelImport() {
        val staged = stagedBackup
        stagedBackup = null
        _backupState.value = BackupState.Idle
        if (staged != null) viewModelScope.launch { BackupManager.discard(staged) }
    }

    fun confirmRestore() {
        val staged = stagedBackup ?: run {
            _backupState.value = BackupState.Idle
            return
        }
        stagedBackup = null
        _backupState.value = BackupState.Working(BackupWork.RESTORE)
        viewModelScope.launch {
            when (BackupManager.restore(app, staged)) {
                RestoreOutcome.Restored ->
                    relaunchAfterRestore("Backup dipulihkan", "Semua rekod dan gambar dari backup dah dipulihkan.")
                RestoreOutcome.FailedBeforeChange -> _backupState.value = BackupState.Message(
                    "Tak berjaya pulih backup",
                    "Ada masalah masa baca fail backup. Data asal kau tak terusik.",
                )
                RestoreOutcome.FailedRolledBack ->
                    relaunchAfterRestore(
                        "Tak berjaya pulih backup",
                        "Ada masalah masa pulihkan backup. Data asal kau dah dikembalikan macam sediakala.",
                    )
                RestoreOutcome.FailedRollbackBroken ->
                    relaunchAfterRestore(
                        "Tak berjaya pulih backup",
                        "Ada masalah masa pulihkan backup, dan data asal pun tak dapat dikembalikan sepenuhnya. Cuba buka semula app atau guna fail backup lain.",
                    )
            }
        }
    }

    fun clearBackupMessage() {
        if (_backupState.value is BackupState.Message) _backupState.value = BackupState.Idle
    }

    /** Room dah ditutup dan dibuka semula selepas restore; mula semula skrin supaya ViewModel guna DB baharu. */
    private fun relaunchAfterRestore(title: String, message: String) {
        _backupState.value = BackupState.Idle
        val intent = Intent(app, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(MainActivity.EXTRA_BACKUP_TITLE, title)
            putExtra(MainActivity.EXTRA_BACKUP_MESSAGE, message)
        }
        app.startActivity(intent)
    }

    private fun rejectionMessage(reason: BackupRejection): String = when (reason) {
        BackupRejection.BAD_ZIP -> "Fail ni bukan fail .zip yang boleh dibaca."
        BackupRejection.MISSING_MANIFEST, BackupRejection.BAD_MANIFEST ->
            "Fail ni bukan backup KucingKita yang sah. Maklumat backup tiada atau rosak."
        BackupRejection.WRONG_APP -> "Fail ni bukan backup KucingKita."
        BackupRejection.UNSUPPORTED_FORMAT ->
            "Versi backup ni tak disokong oleh app ni. Cuba guna KucingKita yang lebih baru."
        BackupRejection.UNSUPPORTED_DB_VERSION ->
            "Backup ni guna versi pangkalan data lain. App ni cuma boleh pulihkan backup versi $SUPPORTED_DB_VERSION."
        BackupRejection.MISSING_DATABASE -> "Fail backup ni tak lengkap. Pangkalan data tiada dalam zip."
        BackupRejection.INVALID_DATABASE -> "Pangkalan data dalam backup ni rosak atau tak sepadan dengan app ni."
        BackupRejection.BAD_ENTRY -> "Ada fail gambar dalam backup ni yang tak sah."
        BackupRejection.IO_ERROR -> "Tak dapat baca fail backup. Cuba pilih fail tu sekali lagi."
    }
}

fun todayStart(): Long = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
