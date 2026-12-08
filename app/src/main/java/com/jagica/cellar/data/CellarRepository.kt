package com.jagica.cellar.data

import androidx.room.withTransaction
import java.io.File

class CellarRepository(private val db: CellarDatabase, val labelsDir: File) {
    val dao = db.dao()

    fun photoFile(name: String?): File? = name?.let { File(labelsDir, it) }?.takeIf { it.exists() }

    suspend fun saveWine(wine: Wine): Long =
        if (wine.id == 0L) dao.insertWine(wine) else { dao.updateWine(wine); wine.id }

    suspend fun deleteWine(wine: Wine) {
        photoFile(wine.photo)?.delete()
        dao.deleteWine(wine) // bottles cascade; drinks keep their text copy
    }

    suspend fun addBottles(wineId: Long, count: Int) {
        if (count > 0) dao.insertBottles(List(count) { Bottle(wineId = wineId) })
    }

    /** Returns false if the slot is already taken. */
    suspend fun place(bottleId: Long, rackId: Long, row: Int, col: Int): Boolean =
        db.withTransaction {
            if (dao.slotUsed(rackId, row, col) > 0) return@withTransaction false
            dao.moveBottle(bottleId, rackId, row, col)
            true
        }

    suspend fun unplace(bottleId: Long) = dao.moveBottle(bottleId, null, null, null)

    /** Removes the bottle from stock and records it in the history. */
    suspend fun drink(bottleId: Long, rating: Int, note: String) = db.withTransaction {
        val bottle = dao.bottle(bottleId) ?: return@withTransaction
        val wine = dao.wine(bottle.wineId)
        dao.insertDrink(
            Drink(wineId = bottle.wineId, wineTitle = wine?.title() ?: "?", rating = rating, note = note)
        )
        dao.deleteBottle(bottleId)
    }

    /** Removes a bottle without a history entry (broken, given away, mistake). */
    suspend fun removeBottle(bottleId: Long) = dao.deleteBottle(bottleId)

    suspend fun createRack(name: String, rows: Int, cols: Int) =
        dao.insertRack(Rack(name = name, rowCount = rows, colCount = cols))

    /** Returns false if bottles would fall outside the new size. */
    suspend fun updateRack(rack: Rack): Boolean {
        if (dao.bottlesOutside(rack.id, rack.rowCount, rack.colCount) > 0) return false
        dao.updateRack(rack)
        return true
    }

    suspend fun deleteRack(rackId: Long) = db.withTransaction {
        dao.unplaceRack(rackId)
        dao.deleteRack(rackId)
    }

    suspend fun replaceAll(wines: List<Wine>, racks: List<Rack>, bottles: List<Bottle>, drinks: List<Drink>) =
        db.withTransaction {
            dao.clearBottles(); dao.clearDrinks(); dao.clearRacks(); dao.clearWines()
            dao.putWines(wines); dao.putRacks(racks); dao.putBottles(bottles); dao.putDrinks(drinks)
        }
}
