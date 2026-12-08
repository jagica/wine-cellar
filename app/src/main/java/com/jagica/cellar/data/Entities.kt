package com.jagica.cellar.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Wine colours / styles shown as filter chips. */
val COLOURS = listOf("Red", "White", "Rosé", "Sparkling", "Sweet", "Fortified")

@Entity(tableName = "wines")
data class Wine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val producer: String = "",
    val name: String = "",
    val vintage: Int? = null,
    val colour: String = "Red",
    val appellation: String = "",
    val region: String = "",
    val country: String = "",
    val grapes: String = "",
    val drinkFrom: Int? = null,
    val drinkUntil: Int? = null,
    val price: Double? = null,
    val notes: String = "",
    /** File name inside filesDir/labels, or null. */
    val photo: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Short label used in lists, history and cellar cells. */
    fun title(): String = listOf(producer, name).filter { it.isNotBlank() }
        .joinToString(" – ").ifBlank { "(no name)" } + (vintage?.let { " $it" } ?: "")
}

@Entity(tableName = "racks")
data class Rack(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rowCount: Int,
    val colCount: Int,
)

/** One physical bottle. rackId/slotRow/slotCol are null when the bottle is not placed. */
@Entity(
    tableName = "bottles",
    foreignKeys = [ForeignKey(
        entity = Wine::class, parentColumns = ["id"], childColumns = ["wineId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("wineId"), Index(value = ["rackId", "slotRow", "slotCol"], unique = true)],
)
data class Bottle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wineId: Long,
    val rackId: Long? = null,
    val slotRow: Int? = null,
    val slotCol: Int? = null,
    val addedAt: Long = System.currentTimeMillis(),
)

/** A bottle that was drunk. Keeps a text copy of the wine so history survives deletion. */
@Entity(tableName = "drinks", indices = [Index("wineId")])
data class Drink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wineId: Long?,
    val wineTitle: String,
    val date: Long = System.currentTimeMillis(),
    /** 0 = not rated, 1..5 stars. */
    val rating: Int = 0,
    val note: String = "",
)

data class WineWithCount(
    @Embedded val wine: Wine,
    val bottleCount: Int,
)

data class BottleWithWine(
    @Embedded val bottle: Bottle,
    @Relation(parentColumn = "wineId", entityColumn = "id") val wine: Wine,
)
