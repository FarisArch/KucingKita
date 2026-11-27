package com.kucingkita.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kucingkita.app.data.*
import com.kucingkita.app.reminder.cancelFeed
import com.kucingkita.app.reminder.scheduleFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = CatRepository(AppDb.get(app).dao())
    val cats = repo.cats
    private val selectedId = MutableStateFlow<Long?>(null)
    /** Kucing terpilih, atau kucing pertama kalau belum pilih / yang dipilih dah dipadam. */
    val selected: StateFlow<Cat?> = combine(cats, selectedId) { l, id -> l.firstOrNull { it.id == id } ?: l.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun select(id: Long) { selectedId.value = id }

    val selFeedings = selected.flatMapLatest { c -> c?.let { repo.feedings(it.id) } ?: flowOf(emptyList()) }
    val selSchedules = selected.flatMapLatest { c -> c?.let { repo.schedules(it.id) } ?: flowOf(emptyList()) }
    val selWeights = selected.flatMapLatest { c -> c?.let { repo.weights(it.id) } ?: flowOf(emptyList()) }
    val selVets = selected.flatMapLatest { c -> c?.let { repo.vets(it.id) } ?: flowOf(emptyList()) }

    fun add(c: Cat) = viewModelScope.launch { selectedId.value = repo.add(c) }
    fun update(c: Cat) = viewModelScope.launch { repo.update(c) }
    fun remove(c: Cat) = viewModelScope.launch {
        repo.remove(c)
        // alarm yang tinggal akan diabaikan oleh receiver bila kucing dah tiada
    }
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
    fun remove(s: FeedingSchedule) = viewModelScope.launch {
        cancelFeed(app, s.id); repo.remove(s)
    }

    suspend fun storePhoto(uri: Uri): String? = withContext(Dispatchers.IO) { savePhoto(app, uri) }
}
