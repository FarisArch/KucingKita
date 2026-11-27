package com.kucingkita.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kucingkita.app.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CatRepository(AppDb.get(app).dao())
    val cats = repo.cats
    private val selectedId = MutableStateFlow<Long?>(null)
    /** The selected cat, or the first cat if none chosen / chosen one was deleted. */
    val selected: StateFlow<Cat?> = combine(cats, selectedId) { l, id -> l.firstOrNull { it.id == id } ?: l.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun select(id: Long) { selectedId.value = id }

    val selFeedings = selected.flatMapLatest { c -> c?.let { repo.feedings(it.id) } ?: flowOf(emptyList()) }
    val selWeights = selected.flatMapLatest { c -> c?.let { repo.weights(it.id) } ?: flowOf(emptyList()) }
    val selVets = selected.flatMapLatest { c -> c?.let { repo.vets(it.id) } ?: flowOf(emptyList()) }

    fun add(c: Cat) = viewModelScope.launch { selectedId.value = repo.add(c) }
    fun remove(c: Cat) = viewModelScope.launch { repo.remove(c) }
    fun add(f: FeedingLog) = viewModelScope.launch { repo.add(f) }
    fun remove(f: FeedingLog) = viewModelScope.launch { repo.remove(f) }
    fun add(w: WeightLog) = viewModelScope.launch { repo.add(w) }
    fun remove(w: WeightLog) = viewModelScope.launch { repo.remove(w) }
    fun add(v: VetRecord) = viewModelScope.launch { repo.add(v) }
    fun remove(v: VetRecord) = viewModelScope.launch { repo.remove(v) }
    fun setDone(v: VetRecord, done: Boolean) = viewModelScope.launch { repo.setDone(v, done) }
}
