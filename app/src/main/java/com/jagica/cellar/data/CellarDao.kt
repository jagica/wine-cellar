package com.jagica.cellar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CellarDao {
    // --- wines ---
    @Query(
        """SELECT w.*, (SELECT COUNT(*) FROM bottles b WHERE b.wineId = w.id) AS bottleCount
           FROM wines w ORDER BY w.producer COLLATE NOCASE, w.name COLLATE NOCASE, w.vintage"""
    )
    fun winesWithCount(): Flow<List<WineWithCount>>

    @Query("SELECT * FROM wines WHERE id = :id")
    fun wineFlow(id: Long): Flow<Wine?>

    @Query("SELECT * FROM wines WHERE id = :id")
    suspend fun wine(id: Long): Wine?

    @Insert
    suspend fun insertWine(wine: Wine): Long

    @Update
    suspend fun updateWine(wine: Wine)

    @Delete
    suspend fun deleteWine(wine: Wine)

    // --- racks ---
    @Query("SELECT * FROM racks ORDER BY name COLLATE NOCASE")
    fun racks(): Flow<List<Rack>>

    @Query("SELECT * FROM racks WHERE id = :id")
    fun rackFlow(id: Long): Flow<Rack?>

    @Insert
    suspend fun insertRack(rack: Rack): Long

    @Update
    suspend fun updateRack(rack: Rack)

    @Query("DELETE FROM racks WHERE id = :id")
    suspend fun deleteRack(id: Long)

    // --- bottles ---
    @Query("SELECT * FROM bottles WHERE wineId = :wineId ORDER BY rackId IS NULL, rackId, slotRow, slotCol")
    fun bottlesForWine(wineId: Long): Flow<List<Bottle>>

    @Transaction
    @Query("SELECT * FROM bottles WHERE rackId = :rackId")
    fun bottlesInRack(rackId: Long): Flow<List<BottleWithWine>>

    @Transaction
    @Query("SELECT * FROM bottles WHERE rackId IS NULL ORDER BY addedAt DESC")
    fun unplacedBottles(): Flow<List<BottleWithWine>>

    @Query("SELECT COUNT(*) FROM bottles")
    fun bottleCount(): Flow<Int>

    @Query("SELECT * FROM bottles WHERE id = :id")
    suspend fun bottle(id: Long): Bottle?

    @Query("SELECT COUNT(*) FROM bottles WHERE rackId = :rackId AND slotRow = :row AND slotCol = :col")
    suspend fun slotUsed(rackId: Long, row: Int, col: Int): Int

    @Query("SELECT COUNT(*) FROM bottles WHERE rackId = :rackId AND (slotRow >= :rows OR slotCol >= :cols)")
    suspend fun bottlesOutside(rackId: Long, rows: Int, cols: Int): Int

    @Insert
    suspend fun insertBottles(bottles: List<Bottle>)

    @Query("UPDATE bottles SET rackId = :rackId, slotRow = :row, slotCol = :col WHERE id = :id")
    suspend fun moveBottle(id: Long, rackId: Long?, row: Int?, col: Int?)

    @Query("UPDATE bottles SET rackId = NULL, slotRow = NULL, slotCol = NULL WHERE rackId = :rackId")
    suspend fun unplaceRack(rackId: Long)

    @Query("DELETE FROM bottles WHERE id = :id")
    suspend fun deleteBottle(id: Long)

    // --- drinks ---
    @Query("SELECT * FROM drinks ORDER BY date DESC")
    fun drinks(): Flow<List<Drink>>

    @Query("SELECT * FROM drinks WHERE wineId = :wineId ORDER BY date DESC")
    fun drinksForWine(wineId: Long): Flow<List<Drink>>

    @Insert
    suspend fun insertDrink(drink: Drink): Long

    @Query("DELETE FROM drinks WHERE id = :id")
    suspend fun deleteDrink(id: Long)

    // --- backup ---
    @Query("SELECT * FROM wines") suspend fun allWines(): List<Wine>
    @Query("SELECT * FROM racks") suspend fun allRacks(): List<Rack>
    @Query("SELECT * FROM bottles") suspend fun allBottles(): List<Bottle>
    @Query("SELECT * FROM drinks") suspend fun allDrinks(): List<Drink>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWines(items: List<Wine>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRacks(items: List<Rack>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBottles(items: List<Bottle>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putDrinks(items: List<Drink>)

    @Query("DELETE FROM bottles") suspend fun clearBottles()
    @Query("DELETE FROM drinks") suspend fun clearDrinks()
    @Query("DELETE FROM racks") suspend fun clearRacks()
    @Query("DELETE FROM wines") suspend fun clearWines()
}
