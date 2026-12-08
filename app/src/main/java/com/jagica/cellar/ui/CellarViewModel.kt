package com.jagica.cellar.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagica.cellar.CellarApp
import com.jagica.cellar.backup.Backup
import com.jagica.cellar.data.Rack
import com.jagica.cellar.data.Wine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CellarViewModel(app: Application) : AndroidViewModel(app) {
    val repo = (app as CellarApp).repo
    private val dao = repo.dao

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val wines = dao.winesWithCount().state(emptyList())
    val racks = dao.racks().state(emptyList())
    val drinks = dao.drinks().state(emptyList())
    val unplaced = dao.unplacedBottles().state(emptyList())
    val bottleTotal = dao.bottleCount().state(0)

    fun wine(id: Long) = dao.wineFlow(id)
    fun bottlesForWine(id: Long) = dao.bottlesForWine(id)
    fun drinksForWine(id: Long) = dao.drinksForWine(id)
    fun rack(id: Long) = dao.rackFlow(id)
    fun bottlesInRack(id: Long) = dao.bottlesInRack(id)

    /** Result of the last label scan, picked up once by the edit screen. */
    private var scanDraft: Wine? = null
    fun setScanDraft(w: Wine) { scanDraft = w }
    fun takeScanDraft(): Wine? = scanDraft.also { scanDraft = null }

    private fun toast(msg: String) =
        Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show()

    fun saveWine(wine: Wine, newBottles: Int, onDone: (Long) -> Unit) = viewModelScope.launch {
        val id = repo.saveWine(wine)
        repo.addBottles(id, newBottles)
        onDone(id)
    }

    fun deleteWine(wine: Wine, onDone: () -> Unit) = viewModelScope.launch {
        repo.deleteWine(wine); onDone()
    }

    fun addBottles(wineId: Long, n: Int) = viewModelScope.launch { repo.addBottles(wineId, n) }

    fun place(bottleId: Long, rackId: Long, row: Int, col: Int, onDone: () -> Unit = {}) =
        viewModelScope.launch {
            if (repo.place(bottleId, rackId, row, col)) onDone() else toast("That slot is already taken.")
        }

    fun unplace(bottleId: Long) = viewModelScope.launch { repo.unplace(bottleId) }

    fun drink(bottleId: Long, rating: Int, note: String) = viewModelScope.launch {
        repo.drink(bottleId, rating, note); toast("Cheers! Added to history.")
    }

    fun removeBottle(bottleId: Long) = viewModelScope.launch { repo.removeBottle(bottleId) }

    fun createRack(name: String, rows: Int, cols: Int) =
        viewModelScope.launch { repo.createRack(name, rows, cols) }

    fun updateRack(rack: Rack) = viewModelScope.launch {
        if (!repo.updateRack(rack)) toast("Some bottles would fall outside the new size. Move them first.")
    }

    fun deleteRack(id: Long, onDone: () -> Unit) = viewModelScope.launch { repo.deleteRack(id); onDone() }

    fun deleteDrink(id: Long) = viewModelScope.launch { repo.dao.deleteDrink(id) }

    fun exportBackup(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(runCatching { Backup.export(getApplication(), repo, uri) }
            .getOrElse { "Backup failed: ${it.message}" })
    }

    fun importBackup(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(runCatching { Backup.import(getApplication(), repo, uri) }
            .getOrElse { "Restore failed: ${it.message}" })
    }
}
