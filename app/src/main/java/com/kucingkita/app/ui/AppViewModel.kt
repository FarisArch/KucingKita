package com.kucingkita.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CatRepository(AppDb.get(app).dao())
    val cats = repo.cats
    fun cat(id: Long) = repo.cat(id)
    fun feedings(id: Long) = repo.feedings(id)
    fun weights(id: Long) = repo.weights(id)
    fun vets(id: Long) = repo.vets(id)

    fun add(c: Cat) = viewModelScope.launch { repo.add(c) }
    fun remove(c: Cat) = viewModelScope.launch { repo.remove(c) }
    fun add(f: FeedingLog) = viewModelScope.launch { repo.add(f) }
    fun remove(f: FeedingLog) = viewModelScope.launch { repo.remove(f) }
    fun add(w: WeightLog) = viewModelScope.launch { repo.add(w) }
    fun remove(w: WeightLog) = viewModelScope.launch { repo.remove(w) }
    fun add(v: VetRecord) = viewModelScope.launch { repo.add(v) }
    fun remove(v: VetRecord) = viewModelScope.launch { repo.remove(v) }
}
